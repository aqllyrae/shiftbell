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

# ---------- 2. 取得仓库地址 ----------
if (-not $RepoUrl) {
    Write-Host ""
    Write-Host "  接下来会打开浏览器，请新建一个仓库：" -ForegroundColor Yellow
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
$null = Invoke-Native "git" @("remote", "remove", "origin")
$add = Invoke-Native "git" @("remote", "add", "origin", $RepoUrl)
if ($add.Code -ne 0) {
    Write-Bad ("设置 remote 失败：" + $add.Output)
}
Write-Host "  remote 已设置" -ForegroundColor Green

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
    Write-Host ""
    Write-Host "  常见原因与处理：" -ForegroundColor Yellow
    Write-Host "   1) 仓库不是空的（勾了 README/.gitignore/license）" -ForegroundColor Yellow
    Write-Host "      处理：删掉重建空仓库，或执行：git push -u origin main --force"
    Write-Host "   2) 登录未完成 —— 重新运行，在弹窗里完成授权"
    Write-Host "   3) 用户名或仓库名写错 —— 到仓库页面重新复制地址"
    Write-Host ""
    exit 1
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
