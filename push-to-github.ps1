# ============================================================
#  排班铃声 ShiftBell -- 推送到 GitHub 并触发云端编译
#
#  用法：
#    右键本文件 ->「使用 PowerShell 运行」
#    或在 PowerShell 里执行：
#      powershell -ExecutionPolicy Bypass -File .\push-to-github.ps1
#
#  这个脚本会：
#    1. 打开 GitHub 新建仓库页面
#    2. 让你粘贴仓库地址
#    3. 把已经提交好的代码推上去
#    4. 推送完成后，云端会自动开始编译 APK
#
#  你只需要做两件事：建一个空仓库、登录一次 GitHub。
# ============================================================

param(
    [string]$RepoUrl = ""
)

$ErrorActionPreference = "Stop"
$Root = if ($PSScriptRoot) { $PSScriptRoot } else { (Get-Location).Path }
Set-Location $Root

function Fail([string]$msg) {
    Write-Host ""
    Write-Host "  [失败] $msg" -ForegroundColor Red
    Write-Host ""
    exit 1
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  ShiftBell -> GitHub 云端编译" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan

# ---------- 1. 环境检查 ----------
if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    Fail "没有找到 git，请先安装 Git for Windows (https://git-scm.com/download/win)"
}

if (-not (Test-Path (Join-Path $Root ".git"))) {
    Fail "当前目录不是 git 仓库。请确认本脚本放在 ShiftBell 文件夹里。"
}

$null = git rev-parse --verify HEAD 2>$null
if ($LASTEXITCODE -ne 0) {
    Fail "仓库里还没有提交记录。"
}

# 确保构建配置在工作区里
$wf = Join-Path $Root ".github\workflows\build.yml"
if (-not (Test-Path $wf)) {
    Fail "缺少 .github\workflows\build.yml，云端无法自动编译。"
}

$commitCount = (git rev-list --count HEAD)
Write-Host ("  本地提交数: " + $commitCount) -ForegroundColor Green
Write-Host ("  分支: " + (git branch --show-current)) -ForegroundColor Green

# ---------- 2. 取得仓库地址 ----------
if (-not $RepoUrl) {
    Write-Host ""
    Write-Host "  接下来会打开浏览器，请新建一个仓库：" -ForegroundColor Yellow
    Write-Host "    - 名字随意，例如 shiftbell"
    Write-Host "    - 可见性选 Public 或 Private 都可以"
    Write-Host "    - 千万不要勾选 Add a README / .gitignore / license" -ForegroundColor Yellow
    Write-Host "      （仓库必须是完全空的，否则推送会冲突）" -ForegroundColor Yellow
    Write-Host ""
    Read-Host "  按回车打开 GitHub 新建仓库页面"
    Start-Process "https://github.com/new"
    Write-Host ""
    Write-Host "  建好后复制仓库地址，它长这样：" -ForegroundColor Yellow
    Write-Host "    https://github.com/你的用户名/shiftbell.git"
    Write-Host ""
    $RepoUrl = Read-Host "  粘贴仓库地址后按回车"
}

$RepoUrl = $RepoUrl.Trim().Trim('"').Trim("'")
if ($RepoUrl -eq "") { Fail "没有提供仓库地址。" }

# 允许只填 https://github.com/user/repo，自动补 .git（已带后缀则不重复添加）
if ($RepoUrl -match '^https://github\.com/[^/\s]+/[^/\s]+$' -and -not $RepoUrl.EndsWith(".git")) {
    $RepoUrl = $RepoUrl + ".git"
}

if ($RepoUrl -notmatch '^(https://github\.com/[^/\s]+/[^/\s]+\.git|git@github\.com:[^/\s]+/[^/\s]+\.git)$') {
    Fail ("地址格式不对: " + $RepoUrl + "`n        正确示例: https://github.com/yourname/shiftbell.git")
}

Write-Host ""
Write-Host ("  目标仓库: " + $RepoUrl) -ForegroundColor Green

# ---------- 3. 配置 remote ----------
git remote remove origin 2>$null | Out-Null
git remote add origin $RepoUrl
Write-Host "  remote 已设置" -ForegroundColor Green

# ---------- 4. 推送 ----------
Write-Host ""
Write-Host "  正在推送 ..." -ForegroundColor Cyan
Write-Host "  如果弹出 GitHub 登录窗口，请选择浏览器登录并授权" -ForegroundColor Yellow
Write-Host ""

$branch = git branch --show-current
if ($branch -ne "main") {
    git branch -M main
    $branch = "main"
}

git push -u origin $branch
$pushCode = $LASTEXITCODE

if ($pushCode -ne 0) {
    Write-Host ""
    Write-Host "  推送失败（退出码 $pushCode）。常见原因：" -ForegroundColor Red
    Write-Host "   1. 仓库不是空的 —— 当初勾选了 README 或 .gitignore" -ForegroundColor Yellow
    Write-Host "      解决：删掉那个仓库重建一个空的，或者执行下面这条强制覆盖："
    Write-Host "        git push -u origin main --force" -ForegroundColor Gray
    Write-Host "   2. 登录没完成 —— 重新运行本脚本，在弹窗里完成授权" -ForegroundColor Yellow
    Write-Host "   3. 仓库名或用户名写错 —— 到 GitHub 页面复制准确的地址" -ForegroundColor Yellow
    Write-Host ""
    exit 1
}

# ---------- 5. 完成 ----------
Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " 推送成功" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
Write-Host ""
Write-Host " 云端已经自动开始编译（因为这次推送触发了 workflow）。"
Write-Host ""
Write-Host " 接下来："
Write-Host "   1. 打开你的仓库页面，点顶部的 Actions 标签"
Write-Host "   2. 看到名为 Build Debug APK 的运行记录，等它变成绿色对勾"
Write-Host "      （约 5 分钟，首次会下载依赖稍慢）"
Write-Host "   3. 点进这次运行，拉到页面最下方 Artifacts 区域"
Write-Host "   4. 下载 shiftbell-debug-apk.zip，解压得到 app-debug.apk"
Write-Host "   5. 把 apk 发到手机安装"
Write-Host ""

$webUrl = $RepoUrl -replace '\.git$', '' -replace '^git@github\.com:', 'https://github.com/'
Write-Host (" 仓库地址: " + $webUrl) -ForegroundColor Gray
Write-Host (" Actions : " + $webUrl + "/actions") -ForegroundColor Gray
Write-Host ""
Write-Host " 按回车打开 Actions 页面"
Read-Host | Out-Null
Start-Process ($webUrl + "/actions")
