#Requires -Version 5.1
<#
    run-tests.ps1 — прогон unit-тестов «Важных дат» без Gradle-воркера.

    Зачем свой запуск: Gradle Test Executor передаёт тестовому JVM список
    библиотек через @-файл во временной папке Gradle, а кэш зависимостей лежит
    по пути с кириллицей («Мои приложения»). Java читает этот @-файл в системной
    кодировке, classpath ломается, и тесты падают с
    «ClassNotFoundException: worker…GradleWorkerMain» — хотя код тут ни при чём.

    Поэтому: компилируем тесты Gradle-ом (это работает), а запускаем JUnit
    напрямую через java с нормальным classpath.

    Использование:
      .\tools\run-tests.ps1
#>
param(
    [string]$BuildRoot = "$env:LOCALAPPDATA\Temp\vd-build\VazhnyeDaty"
)

$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent

$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:GRADLE_USER_HOME = Join-Path (Split-Path $root -Parent) ".gradle-home"

if (-not (Test-Path $env:JAVA_HOME)) { throw "Не найден JDK: $env:JAVA_HOME" }

Write-Host "Синхронизация и компиляция..." -ForegroundColor Cyan
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root "build.ps1") -BuildRoot $BuildRoot | Out-Null

Push-Location $BuildRoot
try {
    & .\gradlew.bat ":app:compileDebugUnitTestKotlin" --offline --console=plain | Out-Host
    if ($LASTEXITCODE -ne 0) { throw "Компиляция тестов не удалась ($LASTEXITCODE)" }
} finally {
    Pop-Location
}

$kotlinOut = Join-Path $BuildRoot "app\build\intermediates\built_in_kotlinc"
$testClasses = Join-Path $kotlinOut "debugUnitTest\compileDebugUnitTestKotlin\classes"
$mainClasses = Join-Path $kotlinOut "debug\compileDebugKotlin\classes"
if (-not (Test-Path $testClasses)) { throw "Нет собранных тестов: $testClasses" }

$cache = Join-Path $env:GRADLE_USER_HOME "caches\modules-2\files-2.1"
$jar = {
    param($pattern, $dir)
    $found = Get-ChildItem $dir -Recurse -Filter $pattern -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notmatch 'sources|javadoc' } |
        Sort-Object Name -Descending |
        Select-Object -First 1
    if (-not $found) { throw "В кэше Gradle не найдено: $pattern" }
    $found.FullName
}

$junit = & $jar "junit-4.13.2.jar" (Join-Path $cache "junit\junit\4.13.2")
$hamcrest = & $jar "hamcrest-core-1.3.jar" (Join-Path $cache "org.hamcrest\hamcrest-core\1.3")
$stdlib = & $jar "kotlin-stdlib-2*.jar" (Join-Path $cache "org.jetbrains.kotlin\kotlin-stdlib")

# Имена тестов берём из файлов, пакет — из первой строки `package ...`
$testSources = Get-ChildItem (Join-Path $root "app\src\test\java") -Recurse -Filter "*.kt"
$classes = foreach ($file in $testSources) {
    $package = (Select-String -Path $file.FullName -Pattern '^package\s+([\w.]+)' | Select-Object -First 1).Matches
    if ($package.Success) { "$($package.Groups[1].Value).$($file.BaseName)" }
}

$classpath = @($testClasses, $mainClasses, $junit, $hamcrest, $stdlib) -join ";"
$java = Join-Path $env:JAVA_HOME "bin\java.exe"

Write-Host ""
Write-Host "JUnit: $($classes -join ', ')" -ForegroundColor Cyan
& $java -cp $classpath org.junit.runner.JUnitCore @classes
exit $LASTEXITCODE
