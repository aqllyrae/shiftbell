# ============================================================
#  排班铃声 ShiftBell -- 一键构建 APK
#
#  用法（二选一）：
#    1. 右键本文件 ->「使用 PowerShell 运行」
#    2. 打开 PowerShell，cd 到本目录，执行：
#         powershell -ExecutionPolicy Bypass -File .\build-apk.ps1
#
#  首次运行会自动下载便携版工具链到 .toolchain 目录（约 900MB），
#  不会往系统里装任何东西，删除 .toolchain 即可完全清除。
#  之后再运行会跳过下载，直接编译。
# ============================================================

$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"

$Root       = if ($PSScriptRoot) { $PSScriptRoot } else { (Get-Location).Path }
$Tools      = Join-Path $Root ".toolchain"
$Sdk        = Join-Path $Tools "android-sdk"
$JdkHome    = Join-Path $Tools "jdk17"
$GradleHome = Join-Path $Tools "gradle-8.9"
$Downloads  = Join-Path $Tools "downloads"

function Write-Step([string]$msg) {
    Write-Host ""
    Write-Host "==> $msg" -ForegroundColor Cyan
}

function Write-Ok([string]$msg) {
    Write-Host ("    OK  " + $msg) -ForegroundColor Green
}

function Write-Warn2([string]$msg) {
    Write-Host ("    !!  " + $msg) -ForegroundColor Yellow
}

function Get-File([string]$url, [string]$dest) {
    if (Test-Path $dest) {
        Write-Ok ("already downloaded: " + (Split-Path $dest -Leaf))
        return
    }
    $leaf = Split-Path $dest -Leaf
    Write-Host ("    downloading " + $leaf + " ...")
    # curl 的进度与错误都走 stderr，在 Stop 策略下会被当成致命错误中断脚本，
    # 因此这里临时降级，只以退出码判断成败
    $old = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & curl.exe -L -sS --fail --retry 3 --retry-delay 2 -o $dest $url
    $curlCode = $LASTEXITCODE
    $ErrorActionPreference = $old
    if ($curlCode -ne 0 -or -not (Test-Path $dest)) {
        throw ("Download failed: " + $url + "`n" +
               "If you are behind a proxy, set it first, for example:`n" +
               "  `$env:HTTPS_PROXY = 'http://127.0.0.1:7890'`n" +
               "then run this script again. Already-downloaded files are skipped.")
    }
    $mb = [math]::Round((Get-Item $dest).Length / 1MB, 1)
    Write-Ok ($leaf + "  " + $mb + " MB")
}

New-Item -ItemType Directory -Force -Path $Tools, $Downloads | Out-Null

# ------------------------------------------------------------
Write-Step "1/7 check environment"
# ------------------------------------------------------------
if (-not (Get-Command curl.exe -ErrorAction SilentlyContinue)) {
    throw "curl.exe not found. Windows 10 1803+ ships it. Upgrade or use Android Studio instead."
}

# 非 ASCII 路径会让 Gradle 读 local.properties 出问题，提前告警
if ($Root -match '[^\x00-\x7F]') {
    Write-Warn2 "Project path contains non-ASCII characters. If the build fails on sdk.dir,"
    Write-Warn2 "move the folder to something like D:\ShiftBell and run again."
    Write-Warn2 ("current: " + $Root)
}

$driveLetter = $Root.Substring(0, 1)
try {
    $d = Get-PSDrive -Name $driveLetter -ErrorAction Stop
    if ($null -ne $d.Free) {
        $freeGB = [math]::Round($d.Free / 1GB, 1)
        Write-Ok ("free space on " + $driveLetter + ": " + $freeGB + " GB")
        if ($freeGB -lt 3) {
            Write-Warn2 "Less than 3 GB free, build may fail. Consider cleaning up first."
        }
    }
} catch {
    Write-Warn2 "Could not read free disk space, continuing anyway"
}

# ------------------------------------------------------------
Write-Step "2/7 JDK 17 (portable, does not touch system Java)"
# ------------------------------------------------------------
if (-not (Test-Path (Join-Path $JdkHome "bin\java.exe"))) {
    $jdkZip = Join-Path $Downloads "jdk17.zip"
    Get-File "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse" $jdkZip

    Write-Host "    extracting JDK ..."
    $tmp = Join-Path $Downloads "jdk-tmp"
    if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
    Expand-Archive -Path $jdkZip -DestinationPath $tmp -Force
    $inner = Get-ChildItem $tmp -Directory | Select-Object -First 1
    if (-not $inner) { throw "Unexpected JDK archive layout" }
    if (Test-Path $JdkHome) { Remove-Item $JdkHome -Recurse -Force }
    Move-Item $inner.FullName $JdkHome
    Remove-Item $tmp -Recurse -Force
}
$env:JAVA_HOME = $JdkHome
Write-Ok ("JAVA_HOME = " + $JdkHome)

# ------------------------------------------------------------
Write-Step "3/7 Android SDK command line tools"
# ------------------------------------------------------------
$sdkManager = Join-Path $Sdk "cmdline-tools\latest\bin\sdkmanager.bat"
if (-not (Test-Path $sdkManager)) {
    $cmdlineZip = Join-Path $Downloads "cmdline-tools.zip"
    Get-File "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip" $cmdlineZip

    Write-Host "    extracting SDK tools ..."
    $tmp = Join-Path $Downloads "cmdline-tmp"
    if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
    Expand-Archive -Path $cmdlineZip -DestinationPath $tmp -Force

    $latestDir = Join-Path $Sdk "cmdline-tools\latest"
    New-Item -ItemType Directory -Force -Path (Split-Path $latestDir) | Out-Null
    if (Test-Path $latestDir) { Remove-Item $latestDir -Recurse -Force }
    Move-Item (Join-Path $tmp "cmdline-tools") $latestDir
    Remove-Item $tmp -Recurse -Force
}
Write-Ok "sdkmanager ready"

# 预置 license 同意，避免 sdkmanager 卡在交互提问
$licenseDir = Join-Path $Sdk "licenses"
New-Item -ItemType Directory -Force -Path $licenseDir | Out-Null
@(
    "24333f8a63b6825ea9c5514f83c2829b004d1fee",
    "d56f5187479451eabf01fb78af6dfcb131a6481e"
) | Set-Content -Path (Join-Path $licenseDir "android-sdk-license") -Encoding ASCII

# ------------------------------------------------------------
Write-Step "4/7 install SDK components (platform 35 / build-tools)"
# ------------------------------------------------------------
$platformDir = Join-Path $Sdk "platforms\android-35"
if (-not (Test-Path $platformDir)) {
    Write-Host "    installing, this takes a while ..."
    # 参数用数组逐个传递，避免路径含空格时被拼错
    $sdkArgs = @(
        ("--sdk_root=" + $Sdk),
        "platform-tools",
        "platforms;android-35",
        "build-tools;35.0.0"
    )
    $oldEap = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & $sdkManager $sdkArgs
    $sdkCode = $LASTEXITCODE
    $ErrorActionPreference = $oldEap
    if ($sdkCode -ne 0) {
        throw "SDK component install failed (exit $sdkCode)"
    }
}
$env:ANDROID_HOME = $Sdk
$env:ANDROID_SDK_ROOT = $Sdk
Write-Ok ("ANDROID_HOME = " + $Sdk)

# ------------------------------------------------------------
Write-Step "5/7 Gradle 8.9"
# ------------------------------------------------------------
if (-not (Test-Path (Join-Path $GradleHome "bin\gradle.bat"))) {
    $gradleZip = Join-Path $Downloads "gradle-8.9-bin.zip"
    Get-File "https://services.gradle.org/distributions/gradle-8.9-bin.zip" $gradleZip

    Write-Host "    extracting Gradle ..."
    Expand-Archive -Path $gradleZip -DestinationPath $Tools -Force
}
Write-Ok "Gradle ready"

# ------------------------------------------------------------
Write-Step "6/7 write local.properties"
# ------------------------------------------------------------
$sdkEscaped = $Sdk -replace '\\', '\\'
Set-Content -Path (Join-Path $Root "local.properties") -Value ("sdk.dir=" + $sdkEscaped) -Encoding ASCII
Set-Content -Path (Join-Path $Root "app\local.properties") -Value ("sdk.dir=" + $sdkEscaped) -Encoding ASCII
Write-Ok ("sdk.dir=" + $sdkEscaped)

# ------------------------------------------------------------
Write-Step "7/7 build debug APK"
# ------------------------------------------------------------
Push-Location $Root
try {
    $oldEap = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & (Join-Path $GradleHome "bin\gradle.bat") --no-daemon --console=plain assembleDebug
    $gradleCode = $LASTEXITCODE
    $ErrorActionPreference = $oldEap
    if ($gradleCode -ne 0) {
        throw "Build failed (exit $gradleCode). Send me the full log above."
    }
} finally {
    Pop-Location
}

$apk = Join-Path $Root "app\build\outputs\apk\debug\app-debug.apk"
$gradleFile = Join-Path $Root "app\build.gradle.kts"
$version = "unknown"
if (Test-Path $gradleFile) {
    $versionMatch = Select-String -Path $gradleFile -Pattern 'versionName\s*=\s*"([^"]+)"' | Select-Object -First 1
    if ($versionMatch -and $versionMatch.Matches.Count -gt 0) {
        $version = $versionMatch.Matches[0].Groups[1].Value
    }
}
$versionedApk = Join-Path (Split-Path $apk -Parent) "shiftbell-v$version-debug.apk"
if (Test-Path $apk) {
    Copy-Item -LiteralPath $apk -Destination $versionedApk -Force
    $apk = $versionedApk
}
Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
if (Test-Path $apk) {
    $apkMB = [math]::Round((Get-Item $apk).Length / 1MB, 2)
    Write-Host " BUILD OK" -ForegroundColor Green
    Write-Host (" APK: " + $apk)
    Write-Host (" size: " + $apkMB + " MB")
    Write-Host ""
    Write-Host " install to phone:"
    Write-Host "   1) send this apk to your phone (WeChat / QQ / USB) and tap install"
    Write-Host "   2) or with USB debugging on: adb install -r `"$apk`""
    Write-Host ""
    Write-Host " HONOR: allow 'install unknown apps' when prompted"
} else {
    Write-Host " Build finished but APK not found. Check the log above." -ForegroundColor Yellow
}
Write-Host "============================================================" -ForegroundColor Green
