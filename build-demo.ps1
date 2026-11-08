param(
    [switch]$SkipTests,
    [switch]$NoInstall,
    [string]$OutDir = "$env:USERPROFILE\Desktop"
)

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
Set-Location $root

# Gradle butuh JDK dari Android Studio.
$jbr = "C:\Program Files\Android\Android Studio\jbr"
if (Test-Path $jbr) { $env:JAVA_HOME = $jbr }

# 1. Build (dan test kecuali -SkipTests).
$tasks = @("assembleDebug")
if (-not $SkipTests) { $tasks = @("testDebugUnitTest") + $tasks }

Write-Host "Menjalankan: gradlew $($tasks -join ' ')" -ForegroundColor Cyan
& .\gradlew.bat @tasks
if ($LASTEXITCODE -ne 0) { throw "Build gagal (exit code $LASTEXITCODE)." }

$apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"
if (-not (Test-Path $apk)) { throw "APK tidak ditemukan: $apk" }

# 2. Salin ke Desktop: nama stabil untuk dibagikan + arsip bertanggal.
if (-not (Test-Path $OutDir)) { New-Item -ItemType Directory -Path $OutDir | Out-Null }
$archiveDir = Join-Path $OutDir "GearWorks-builds"
if (-not (Test-Path $archiveDir)) { New-Item -ItemType Directory -Path $archiveDir | Out-Null }

$stamp = Get-Date -Format "yyyyMMdd-HHmm"
$archive = Join-Path $archiveDir "GearWorks-demo-$stamp.apk"
$stable = Join-Path $OutDir "GearWorks-demo.apk"

Copy-Item $apk $archive -Force
Copy-Item $apk $stable -Force

# 3. Install ke emulator/device yang terhubung (opsional).
if (-not $NoInstall) {
    $adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
    if (Test-Path $adb) {
        $online = @(& $adb devices | Where-Object { $_ -match "\sdevice$" })
        if ($online.Count -gt 0) {
            Write-Host "Install ke device..." -ForegroundColor Cyan
            & $adb install -r $apk
        } else {
            Write-Host "Tidak ada device/emulator terhubung, install dilewati." -ForegroundColor Yellow
        }
    } else {
        Write-Host "adb tidak ditemukan, install dilewati." -ForegroundColor Yellow
    }
}

Write-Host ""
Write-Host "Selesai. File untuk dibagikan:" -ForegroundColor Green
Get-Item $stable, $archive | Select-Object FullName, @{N = "MB"; E = { [math]::Round($_.Length / 1MB, 2) } }, LastWriteTime | Format-Table -AutoSize
