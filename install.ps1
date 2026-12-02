#Requires -Version 5.1
<#
    install.ps1 — установка свежего APK «Важные даты» на подключённый телефон.

    Что делает:
      1. ждёт, пока появится телефон с включённой отладкой по USB;
      2. ставит самый новый APK из .\out (обновление поверх, данные сохраняются);
      3. запускает приложение и показывает, какая версия реально установлена;
      4. снимает скриншот экрана в .\out\screenshots.

    Запуск (проще всего двойным кликом по «УСТАНОВИТЬ.cmd»):
      powershell -ExecutionPolicy Bypass -File .\install.ps1

    Параметры:
      -TimeoutSec 300    сколько секунд ждать телефон (по умолчанию 180)
      -NoScreenshots     не снимать скриншот
#>
param(
    [int]$TimeoutSec = 180,
    [switch]$NoScreenshots
)

# adb пишет служебные строки в stderr — при "Stop" это ложно валит скрипт,
# поэтому ошибки проверяем явно по результату команд.
$ErrorActionPreference = "Continue"
$root = $PSScriptRoot
if (-not $root) { $root = Split-Path -Parent $MyInvocation.MyCommand.Path }

function Find-Adb {
    $candidates = @()
    if ($env:LOCALAPPDATA) { $candidates += (Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe") }
    if ($env:ANDROID_HOME) { $candidates += (Join-Path $env:ANDROID_HOME "platform-tools\adb.exe") }
    if ($env:ANDROID_SDK_ROOT) { $candidates += (Join-Path $env:ANDROID_SDK_ROOT "platform-tools\adb.exe") }
    $candidates += "C:\Android\platform-tools\adb.exe"
    foreach ($path in $candidates) {
        if ($path -and (Test-Path $path)) { return $path }
    }
    $onPath = Get-Command adb -ErrorAction SilentlyContinue
    if ($onPath) { return $onPath.Source }
    throw "Не найден adb. Установите Android SDK Platform-Tools или укажите ANDROID_HOME."
}

$adb = Find-Adb

$apk = Get-ChildItem (Join-Path $root "out") -Filter "VazhnyeDaty-*-debug.apk" -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1
if (-not $apk) { throw "В папке .\out нет APK. Сначала запустите .\build.ps1" }

Write-Host "APK: $($apk.Name)  ($([math]::Round($apk.Length / 1MB, 1)) МБ, $($apk.LastWriteTime.ToString('dd.MM.yyyy HH:mm')))" -ForegroundColor Cyan
Write-Host "Жду телефон с отладкой по USB — до $TimeoutSec сек..." -ForegroundColor Cyan

$serial = $null
$deadline = (Get-Date).AddSeconds($TimeoutSec)
while ((Get-Date) -lt $deadline) {
    $lines = & $adb devices 2>$null
    $ready = $lines | Where-Object { $_ -match '^(\S+)\s+device$' }
    if ($ready) {
        $serial = ($ready | Select-Object -First 1) -replace '\s+device$', ''
        break
    }
    Start-Sleep -Seconds 3
}

if (-not $serial) {
    $unauthorized = (& $adb devices 2>$null) | Where-Object { $_ -match 'unauthorized' }
    if ($unauthorized) {
        throw "Телефон подключён, но не разрешён. Посмотрите на экран телефона и нажмите «Разрешить отладку по USB», затем запустите снова."
    }
    throw "Телефон не найден за $TimeoutSec сек. Проверьте кабель, включите «Отладка по USB» (Настройки → Для разработчиков) и запустите снова."
}

Write-Host "Устройство: $serial" -ForegroundColor Green
Write-Host "Ставлю APK..." -ForegroundColor Cyan
$install = & $adb -s $serial install -r $apk.FullName 2>&1
$install | ForEach-Object { Write-Host "  $_" }

if (($install | Out-String) -notmatch "Success") {
    $text = $install | Out-String
    if ($text -match "INSTALL_FAILED_UPDATE_INCOMPATIBLE") {
        throw "На телефоне стоит сборка с другой подписью. Сначала экспортируйте данные (меню → Экспорт JSON), затем удалите старое приложение и запустите установку снова."
    }
    if ($text -match "INSTALL_FAILED_OLDER_GRADLE|INSTALL_FAILED_VERSION_DOWNGRADE") {
        throw "На телефоне уже стоит версия не ниже этой. Проверьте № версии в приложении: полоса «История версий» внизу экрана."
    }
    throw "Установка не удалась: $text"
}

Write-Host "Установлено. Запускаю приложение..." -ForegroundColor Cyan
& $adb -s $serial shell am start -n "com.vazhniedaty.app/.MainActivity" 2>$null | Out-Null
Start-Sleep -Seconds 4

$pkgInfo = & $adb -s $serial shell dumpsys package com.vazhniedaty.app 2>$null
$versionName = ($pkgInfo | Select-String "versionName=(\S+)").Matches.Groups[1].Value
$versionCode = ($pkgInfo | Select-String "versionCode=(\d+)").Matches.Groups[1].Value
if (-not $versionName) { $versionName = "?" }
if (-not $versionCode) { $versionCode = "?" }
Write-Host "На телефоне сейчас: версия $versionName (code $versionCode)" -ForegroundColor Green

if (-not $NoScreenshots) {
    $shots = Join-Path $root "out\screenshots"
    New-Item -ItemType Directory -Force -Path $shots | Out-Null
    $remote = "/sdcard/vd-shot.png"
    $local = Join-Path $shots ("screen-" + (Get-Date -Format "yyyy-MM-dd_HHmmss") + ".png")
    & $adb -s $serial shell screencap -p $remote 2>$null | Out-Null
    & $adb -s $serial pull $remote $local 2>$null | Out-Null
    & $adb -s $serial shell rm -f $remote 2>$null | Out-Null
    if (Test-Path $local) { Write-Host "Скриншот: $local" -ForegroundColor Green }
}

Write-Host ""
Write-Host "Готово." -ForegroundColor Green
