param([string]$GameDir = $env:STARSECTOR_HOME)

# Require a full drive path or UNC share on Windows, including Windows PowerShell 5.1.
if (-not [IO.Path]::IsPathRooted($GameDir) -or
    ([IO.Path]::DirectorySeparatorChar -eq '\' -and $GameDir -notmatch '^(?:[a-z]:[\\/]|[\\/]{2}[^\\/]+[\\/][^\\/]+)')) {
    throw "Set STARSECTOR_HOME to the absolute path of your Starsector 0.98.5a-RC10 installation."
}
$gameRoot = [IO.Path]::GetFullPath($GameDir)
if (-not [IO.File]::Exists([IO.Path]::Combine($gameRoot, 'starsector-core', 'starfarer.api.jar'))) {
    throw "Missing starsector-core/starfarer.api.jar in $gameRoot. Check STARSECTOR_HOME or the supplied game directory."
}
return $gameRoot
