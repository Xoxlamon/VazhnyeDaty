#Requires -Version 5.1
<#
    build.ps1 — сборка APK «Важные даты».

    Почему через промежуточную папку: Android Gradle Plugin не умеет собирать
    проект, путь которого содержит кириллицу (у нас — «Мои приложения»).
    Поэтому исходники синхронизируются в ASCII-путь во временной папке,
    сборка идёт там, готовый APK копируется обратно в .\out.

    Использование:
      .\build.ps1                 # debug-сборка
      .\build.ps1 -Task assembleRelease
#>
param(
    [string]$Task = "assembleDebug",
    [string]$BuildRoot = "$env:LOCALAPPDATA\Temp\vd-build\VazhnyeDaty"
)

$ErrorActionPreference = "Stop"

$src = $PSScriptRoot
$gradleHome = Join-Path (Split-Path $src -Parent) ".gradle-home"

$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:GRADLE_USER_HOME = $gradleHome

if (-not (Test-Path $env:JAVA_HOME)) { throw "Не найден JDK: $env:JAVA_HOME" }
if (-not (Test-Path $env:ANDROID_HOME)) { throw "Не найден Android SDK: $env:ANDROID_HOME" }

Write-Host "Синхронизация исходников -> $BuildRoot" -ForegroundColor Cyan
New-Item -ItemType Directory -Force -Path $BuildRoot | Out-Null
# /MIR, а не /E: иначе удалённые из проекта файлы (например, старые иконки)
# навсегда остаются в промежуточной папке и попадают в APK.
robocopy $src $BuildRoot /MIR /XD "$src\build" "$src\app\build" "$src\.gradle" "$src\.idea" "$src\out" /NFL /NDL /NJH /NJS /NP | Out-Null
if ($LASTEXITCODE -ge 8) { throw "robocopy завершился с ошибкой ($LASTEXITCODE)" }

Push-Location $BuildRoot
try {
    Write-Host "Gradle: :app:$Task" -ForegroundColor Cyan
    & .\gradlew.bat ":app:$Task" --offline --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Сборка завершилась с ошибкой ($LASTEXITCODE)" }
} finally {
    Pop-Location
}

$variant = if ($Task -match "Release") { "release" } else { "debug" }
$apk = Join-Path $BuildRoot "app\build\outputs\apk\$variant\app-$variant.apk"
if (-not (Test-Path $apk)) { throw "APK не найден: $apk" }

$outDir = Join-Path $src "out"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

$version = (Select-String -Path (Join-Path $src "app\build.gradle.kts") -Pattern 'versionName\s*=\s*"([^"]+)"').Matches[0].Groups[1].Value
$dst = Join-Path $outDir "VazhnyeDaty-$version-$variant.apk"
Copy-Item $apk $dst -Force

Write-Host ""
Write-Host "Готово: $dst" -ForegroundColor Green
Get-Item $dst | Select-Object Name, Length, LastWriteTime | Format-List
