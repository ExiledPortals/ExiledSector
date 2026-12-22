param(
    [ValidateSet("hegemony", "tritachyon", "luddic_church", "sindrian_diktat", "persean", "independent", "pirates")]
    [string[]]$Faction = @("hegemony", "tritachyon", "luddic_church", "sindrian_diktat", "persean", "independent", "pirates"),
    [ValidateSet("low", "faction", "uncapped", "elite")][string]$Quality = "faction",
    [int]$Level = 0,
    [int]$TimeoutSeconds = 600,
    [string]$GameDir = "E:\Dev\Starsector Installs\Starsector"
)

$ErrorActionPreference = "Stop"
if ($Quality -eq "elite") { $Quality = "uncapped" }
$runHarness = Join-Path $PSScriptRoot "run-harness.ps1"
$scenarioDir = Join-Path ([System.IO.Path]::GetTempPath()) "exiledsector-npc-fleet-saves"
New-Item -ItemType Directory -Force -Path $scenarioDir | Out-Null
$failed = @()
$made = @()
foreach ($factionId in $Faction) {
    $scenarioFile = Join-Path $PSScriptRoot "examples\npc-fleet-save-$factionId.json"
    $scenario = [System.IO.File]::ReadAllText($scenarioFile) | ConvertFrom-Json
    $fleetStep = $scenario.steps | Where-Object { $_.step -eq "pipelineFleet" } | Select-Object -First 1
    $fleetStep.quality = $Quality
    if ($Level -gt 0) { $fleetStep.level = $Level }
    $saveName = "npc_fleet_$factionId"
    if ($Quality -ne "faction") { $saveName += "_$Quality" }
    if ($Level -gt 0) { $saveName += "_level$Level" }
    $scenario.writeFixture = $saveName
    $runScenario = Join-Path $scenarioDir "$saveName.json"
    [System.IO.File]::WriteAllText($runScenario, ($scenario | ConvertTo-Json -Depth 10))
    Write-Host "Making saves\$saveName"
    & $runHarness -Scenario $runScenario -TimeoutSeconds $TimeoutSeconds -GameDir $GameDir
    if ($LASTEXITCODE -ne 0) { $failed += "$saveName (exit code $LASTEXITCODE)" } else { $made += $saveName }
}
if ($failed.Count -gt 0) {
    Write-Host ("Failed: " + ($failed -join ", "))
    exit 1
}
Write-Host ("Made " + ($made -join ", "))
exit 0
