# ============================================================
#  ShiftBell -> GitHub cloud build
#
#  请通过同目录的「1-推送到GitHub.bat」启动，不要直接右键运行本文件。
#  系统执行策略为 Restricted，直接运行会被拒绝并闪退。
# ============================================================

param(
    [string]$RepoUrl = "",
    [switch]$NoBrowser
)

$ErrorActionPreference = "Stop"
$Root = if ($PSScriptRoot) { $PSScriptRoot } else { (Get-Location).Path }
Set-Location $Root

# 原生命令（git 等）写入 stderr 时，在 Stop 策略下会被当成致命错误中断脚本。
# 统一走这个包装：临时降级错误策略，只以退出码为准。
function Invoke-Native {
    param(
        [string]$Exe,
        [string[]]$ArgList
    )
    $old = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        $raw = & $Exe @ArgList 2>&1
        # 只取纯文本，剥掉 PowerShell 附带的调用栈格式，避免干扰判断
        $lines = foreach ($item in $raw) {
            if ($item -is [System.Management.Automation.ErrorRecord]) {
                $item.Exception.Message
            } else {
                [string]$item
            }
        }
        return [pscustomobject]@{
            Code   = $LASTEXITCODE
            Output = ($lines -join "`n").Trim()
        }
    } finally {
        $ErrorActionPreference = $old
    }
}

function Write-Bad([string]$msg) {
    Write-Host ""
    Write-Host ("  [失败] " + $msg) -ForegroundColor Red
    Write-Host ""
    exit 1
}

# git 不会读取 Windows 的系统代理设置，浏览器能上网不代表 git 能。
# 这里从注册表取出系统代理，供推送失败时自动启用。
function Get-SystemProxy {
    $reg = "HKCU:\Software\Microsoft\Windows\CurrentVersion\Internet Settings"
    try {
        $enable = (Get-ItemProperty $reg -Name ProxyEnable -ErrorAction Stop).ProxyEnable
        $server = (Get-ItemProperty $reg -Name ProxyServer -ErrorAction SilentlyContinue).ProxyServer
    } catch {
        return $null
    }
    if (-not $enable -or -not $server) { return $null }

    $candidate = $server
    $scheme = "http"
    # 可能是 "http=host:port;https=host:port" 这种分协议写法，取出 http 那一项
    if ($server -match '=') {
        $parts = $server -split ';'
        $httpPart = $parts | Where-Object { $_ -match '^https?=' } | Select-Object -First 1
        if ($httpPart) {
            $candidate = ($httpPart -split '=', 2)[1]
        } else {
            $first = $parts[0]
            $key = ($first -split '=', 2)[0]
            if ($key -match '(?i)socks') { $scheme = "socks5" }
            $candidate = ($first -split '=', 2)[1]
        }
    }
    $candidate = $candidate.Trim()

    # 注册表里的值可能自带协议前缀，例如 "http://127.0.0.1:12450"
    if ($candidate -match '^(?i)socks') { $scheme = "socks5" }
    $candidate = $candidate -replace '^[A-Za-z0-9]+://', ''

    if ($candidate -notmatch '^[^:/\s]+:\d+$') { return $null }
    return ($scheme + "://" + $candidate)
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  ShiftBell  ->  GitHub 云端编译" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host ""

# ---------- 1. 环境检查 ----------
$gitCheck = Invoke-Native "git" @("--version")
if ($gitCheck.Code -ne 0) {
    Write-Bad "没有找到 git，请先安装 Git for Windows：https://git-scm.com/download/win"
}
Write-Host ("  " + $gitCheck.Output) -ForegroundColor Green

if (-not (Test-Path (Join-Path $Root ".git"))) {
    Write-Bad ("当前目录不是 git 仓库：" + $Root + "`n         请确认本脚本放在 ShiftBell 文件夹里。")
}

$head = Invoke-Native "git" @("rev-parse", "--verify", "HEAD")
if ($head.Code -ne 0) {
    Write-Bad "仓库里还没有提交记录。"
}

$wf = Join-Path $Root ".github\workflows\build.yml"
if (-not (Test-Path $wf)) {
    Write-Bad "缺少 .github\workflows\build.yml，云端无法自动编译。"
}

$countRes = Invoke-Native "git" @("rev-list", "--count", "HEAD")
$branchRes = Invoke-Native "git" @("branch", "--show-current")
Write-Host ("  提交数: " + $countRes.Output + "   分支: " + $branchRes.Output) -ForegroundColor Green

# ---------- 2. 确定目标仓库 ----------
# 已经配置过 origin 就直接沿用，不再重复询问建库，日常更新只应该是"一条推送"
$existingRes = Invoke-Native "git" @("remote", "get-url", "origin")
$existingUrl = if ($existingRes.Code -eq 0) { $existingRes.Output.Trim() } else { "" }

if (-not $RepoUrl) {
    if ($existingUrl) {
        Write-Host ""
        Write-Host ("  已配置仓库: " + $existingUrl) -ForegroundColor Green
        Write-Host ""
        $typed = Read-Host "  直接回车沿用它；或粘贴另一个仓库地址后回车"
        if ($null -eq $typed) { $typed = "" }
        $typed = $typed.Trim().Trim('"').Trim("'")
        if ($typed -ne "") {
            $RepoUrl = $typed
            Write-Host ("  改用新地址: " + $RepoUrl) -ForegroundColor Cyan
        } else {
            $RepoUrl = $existingUrl
            Write-Host "  沿用已配置地址" -ForegroundColor DarkGray
        }
    } else {
        Write-Host ""
        Write-Host "  尚未配置仓库。接下来会打开浏览器，请新建一个仓库：" -ForegroundColor Yellow
        Write-Host "    - 名字随意，例如 shiftbell"
        Write-Host "    - Public / Private 都可以"
        Write-Host "    - 关键：不要勾选 Add a README / .gitignore / license" -ForegroundColor Yellow
        Write-Host "      仓库必须是完全空的，否则推送会冲突" -ForegroundColor Yellow
        Write-Host ""
        Read-Host "  按回车打开 GitHub 新建仓库页面"
        if (-not $NoBrowser) {
            try { Start-Process "https://github.com/new" } catch { }
        }
        Write-Host ""
        Write-Host "  建好后复制仓库地址，长这样：" -ForegroundColor Yellow
        Write-Host "    https://github.com/你的用户名/shiftbell.git"
        Write-Host ""
        $RepoUrl = Read-Host "  粘贴仓库地址后按回车"
    }
}

$RepoUrl = $RepoUrl.Trim().Trim('"').Trim("'")
if ($RepoUrl -eq "") {
    Write-Bad "没有提供仓库地址。"
}

# 允许只填 https://github.com/user/repo，自动补 .git（已带后缀则不重复添加）
if ($RepoUrl -match '^https://github\.com/[^/\s]+/[^/\s]+$' -and -not $RepoUrl.EndsWith(".git")) {
    $RepoUrl = $RepoUrl + ".git"
}

if ($RepoUrl -notmatch '^(https://github\.com/[^/\s]+/[^/\s]+\.git|git@github\.com:[^/\s]+/[^/\s]+\.git)$') {
    Write-Bad ("地址格式不对: " + $RepoUrl + "`n         正确示例: https://github.com/yourname/shiftbell.git")
}

Write-Host ""
Write-Host ("  目标仓库: " + $RepoUrl) -ForegroundColor Green

# ---------- 3. 配置 remote ----------
if ($existingUrl -ne $RepoUrl -or $existingUrl -eq "") {
    $null = Invoke-Native "git" @("remote", "remove", "origin")
    $add = Invoke-Native "git" @("remote", "add", "origin", $RepoUrl)
    if ($add.Code -ne 0) {
        Write-Bad ("设置 remote 失败：" + $add.Output)
    }
    Write-Host "  remote 已设置" -ForegroundColor Green
} else {
    Write-Host "  remote 未变动" -ForegroundColor DarkGray
}

# ---------- 4. 推送 ----------
if ($branchRes.Output -ne "main") {
    $null = Invoke-Native "git" @("branch", "-M", "main")
}

Write-Host ""
Write-Host "  正在推送 ..." -ForegroundColor Cyan
Write-Host "  若弹出 GitHub 登录窗口，请选择用浏览器登录并授权" -ForegroundColor Yellow
Write-Host ""

$push = Invoke-Native "git" @("push", "-u", "origin", "main")

if ($push.Code -ne 0) {
    Write-Host ""
    Write-Host "  推送失败（退出码 $($push.Code)）。原始信息：" -ForegroundColor Red
    Write-Host ("  " + $push.Output) -ForegroundColor DarkGray

    # 先判断是不是网络层被重置，这类问题配代理就能解决
    $looksLikeNetwork = $push.Output -match 'Connection was reset|unable to access|Could not resolve|Failed to connect|timed out|SSL|TLS|Connection refused'
    if ($looksLikeNetwork) {
        Write-Host ""
        Write-Host "  这是网络层问题：git 连不上 GitHub（浏览器能上网不代表 git 能，" -ForegroundColor Yellow
        Write-Host "  git 不会自动使用系统代理）。" -ForegroundColor Yellow
        $sysProxy = Get-SystemProxy
        if ($sysProxy) {
            Write-Host ""
            Write-Host ("  检测到系统代理: " + $sysProxy) -ForegroundColor Cyan
            $ans = Read-Host "  让 git 走这个代理重试吗？(直接回车=是)"
            if ($ans -notmatch '^[nN]') {
                $null = Invoke-Native "git" @("config", "http.proxy", $sysProxy)
                $null = Invoke-Native "git" @("config", "https.proxy", $sysProxy)
                Write-Host ("  已为当前仓库配置代理，重试推送 ...") -ForegroundColor Cyan
                $push = Invoke-Native "git" @("push", "-u", "origin", "main")
            }
        } else {
            Write-Host ""
            Write-Host "  没有从系统里读到代理。请手动指定端口后重试，例如：" -ForegroundColor Yellow
            Write-Host "    git config http.proxy http://127.0.0.1:7890"
            Write-Host "    git config https.proxy http://127.0.0.1:7890"
            Write-Host "  （端口换成你代理软件里显示的 HTTP 端口）"
        }
    }

    if ($push.Code -ne 0) {
        Write-Host ""
        Write-Host "  仍然推送失败。原始信息：" -ForegroundColor Red
        Write-Host ("  " + $push.Output) -ForegroundColor DarkGray
        Write-Host ""
        Write-Host "  常见原因与处理：" -ForegroundColor Yellow
        Write-Host "   1) 仓库不是空的（勾了 README/.gitignore/license）" -ForegroundColor Yellow
        Write-Host "      处理：双击 3-强制覆盖远端.bat，或执行 git push -u origin main --force"
        Write-Host "   2) 登录未完成 —— 重新运行，在弹窗里完成授权"
        Write-Host "   3) 代理端口不对 —— 到代理软件里确认 HTTP 端口，然后："
        Write-Host "        git config http.proxy http://127.0.0.1:你的端口"
        Write-Host "        git config https.proxy http://127.0.0.1:你的端口"
        Write-Host "   4) 用户名或仓库名写错 —— 到仓库页面重新复制地址"
        Write-Host ""
        exit 1
    }
}

# ---------- 5. 完成 ----------
$webUrl = $RepoUrl -replace '\.git$', '' -replace '^git@github\.com:', 'https://github.com/'
$actionsUrl = $webUrl + "/actions"
$a = $actionsUrl -replace '^https://github\.com/', ''

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " 推送成功" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
Write-Host ""
Write-Host " 云端已自动开始编译（本次推送触发了 workflow）。"
Write-Host ""
Write-Host " 接下来："
Write-Host "   1. 打开仓库的 Actions 标签"
Write-Host "   2. 等 Build Debug APK 变成绿色对勾（约 5 分钟）"
Write-Host "   3. 点进这次运行，拉到底部 Artifacts"
Write-Host "   4. 下载 shiftbell-debug-apk.zip，解压得到 app-debug.apk"
Write-Host "   5. 发到手机安装"
Write-Host ""
Write-Host (" 仓库   : " + $webUrl) -ForegroundColor Gray
Write-Host (" Actions: " + $actionsUrl) -ForegroundColor Gray
Write-Host ""
if (-not $NoBrowser) {
    Read-Host " 按回车打开 Actions 页面"
    try { Start-Process $actionsUrl } catch { }
}
