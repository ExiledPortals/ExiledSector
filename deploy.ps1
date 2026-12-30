$ErrorActionPreference = "Stop"

$projectRoot = $PSScriptRoot
$approvedCheckout = $env:EXILEDSECTOR_DEPLOY_CHECKOUT
$resolvedRoot = [IO.Path]::GetFullPath($projectRoot).TrimEnd('\')
if (-not $approvedCheckout -or $approvedCheckout -notmatch '^(?:[a-z]:[\\/]|[\\/]{2}[^\\/]+[\\/][^\\/]+)' -or
    [IO.Path]::GetFullPath($approvedCheckout).TrimEnd('\') -ne $resolvedRoot) {
    throw "Deployment requires EXILEDSECTOR_DEPLOY_CHECKOUT to name the single approved checkout by absolute path. This checkout is $resolvedRoot."
}

$gameDir = & "$projectRoot\tools\game-dir.ps1"
$modsFolder = Join-Path $gameDir "mods"
if (-not (Test-Path -LiteralPath $modsFolder -PathType Container)) {
    throw "Missing $modsFolder. Set STARSECTOR_HOME to your current test installation."
}

# Mirroring removes extra files. Accept a new folder, an empty folder or an existing installation of this mod.
$modTarget = Join-Path $modsFolder "ExiledSector"
if ($resolvedRoot -eq $modTarget -or $resolvedRoot.StartsWith("$modTarget\", [StringComparison]::OrdinalIgnoreCase) -or
    $modTarget.StartsWith("$resolvedRoot\", [StringComparison]::OrdinalIgnoreCase)) {
    throw "The installation target and source checkout must be separate directories."
}
if (Test-Path -LiteralPath $modTarget) {
    $target = Get-Item -LiteralPath $modTarget -Force
    if (-not $target.PSIsContainer -or (Test-Path -LiteralPath (Join-Path $modTarget ".git"))) {
        throw "Refusing to mirror into a file or checkout at $modTarget."
    }
    if (($target.Attributes -band [IO.FileAttributes]::ReparsePoint) -or
        (Get-ChildItem -LiteralPath $modTarget -Force -Recurse -Attributes ReparsePoint | Select-Object -First 1)) {
        throw "Refusing to mirror into or through a link at $modTarget."
    }
    if (Get-ChildItem -LiteralPath $modTarget -Force | Select-Object -First 1) {
        $metadata = Join-Path $modTarget "mod_info.json"
        if (-not (Test-Path -LiteralPath $metadata -PathType Leaf) -or (Get-Content -LiteralPath $metadata -Raw | ConvertFrom-Json).id -cne "exiledSector") {
            throw "Refusing to replace an unrecognised folder at $modTarget."
        }
    }
}

. (Join-Path $projectRoot "build-common.ps1")

Invoke-ModBuild -ProjectRoot $projectRoot

$stageDir = Join-Path ([System.IO.Path]::GetTempPath()) ("ExiledSector-deploy-" + [Guid]::NewGuid().ToString("N"))
try {
    Copy-ModFiles -ProjectRoot $projectRoot -Destination (Join-Path $stageDir "ExiledSector")
    Sync-FolderMirror -Source (Join-Path $stageDir "ExiledSector") -Destination $modTarget
    Write-Host "Deployed ExiledSector to $modTarget"
} finally {
    if (Test-Path -LiteralPath $stageDir) {
        [System.IO.Directory]::Delete($stageDir, $true)
    }
}
