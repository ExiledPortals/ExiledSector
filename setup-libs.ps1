$ErrorActionPreference = "Stop"

$gameDir = & "$PSScriptRoot\tools\game-dir.ps1"
$starsectorCore = Join-Path $gameDir "starsector-core"
$sourceMods = Join-Path $gameDir "mods"
$libs = Join-Path $PSScriptRoot "libs"

New-Item -ItemType Directory -Force -Path $libs | Out-Null

$coreJars = @(
    "starfarer.api.jar",
    "starfarer_obf.jar",
    "fs.common_obf.jar",
    "fs.sound_obf.jar",
    "lwjgl.jar",
    "lwjgl_util.jar",
    "json.jar",
    "xstream-1.4.10.jar",
    "log4j-1.2.9.jar"
)

foreach ($jar in $coreJars) {
    $coreJar = Join-Path $starsectorCore $jar
    if (-not (Test-Path -LiteralPath $coreJar -PathType Leaf)) {
        throw "Missing $coreJar. Set STARSECTOR_HOME to your Starsector 0.98.5a-RC10 installation and run setup-libs.ps1 again."
    }
    Copy-Item -LiteralPath $coreJar -Destination $libs -Force
}

$libJars = @{
    "LazyLib"          = @("LazyLib.jar", "LazyLib-Kotlin.jar", "internal\Kotlin-Runtime.jar")
    "MagicLib"         = @("MagicLib.jar", "MagicLib-Kotlin.jar")
    "LunaLib"          = @("LunaLib.jar", "libs\fuzzywuzzy-1.3.0.jar")
    "Console Commands" = @("lw_Console.jar")
    "GraphicsLib"      = @("Graphics.jar")
}

foreach ($modName in $libJars.Keys) {
    $srcJarsDir = Join-Path $sourceMods "$modName\jars"
    foreach ($jar in $libJars[$modName]) {
        $modJar = Join-Path $srcJarsDir $jar
        if (-not (Test-Path -LiteralPath $modJar -PathType Leaf)) {
            throw "Missing $modJar. Exiled Sector compiles against $modName, so install $modName into $sourceMods and run setup-libs.ps1 again."
        }
        Copy-Item -LiteralPath $modJar -Destination (Join-Path $libs (Split-Path $jar -Leaf)) -Force
    }
}

Write-Host "Copied compile-time jars into $libs"
Write-Host "Done."
