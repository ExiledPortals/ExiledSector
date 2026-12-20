param(
    [Parameter(Mandatory = $true)][string]$Results,
    [int]$Weapons = 3
)

$ErrorActionPreference = "Stop"

if (Test-Path $Results -PathType Container) {
    $Results = Join-Path $Results "results.json"
}
$run = Get-Content $Results -Raw | ConvertFrom-Json
$battlesByCase = @{}
foreach ($property in $run.data.PSObject.Properties) {
    if ($property.Name -match '^(.+)_seed(\d+)_([xs])(\d+)$') {
        $caseKey = "$($Matches[1]) seed $($Matches[2])"
        if (-not $battlesByCase.ContainsKey($caseKey)) {
            $battlesByCase[$caseKey] = @{}
        }
        $battlesByCase[$caseKey]["$($Matches[3])$($Matches[4])"] = $property.Value
    }
}
if ($battlesByCase.Count -eq 0) {
    Write-Host "No <faction>_seed<n>_x<speed> or _s<steps> battle records in $Results"
    exit 1
}

function Get-WeaponRates($battle) {
    $rates = @{}
    foreach ($side in @($battle.playerSide, $battle.enemySide)) {
        foreach ($weapon in $side.weapons.PSObject.Properties) {
            if ($weapon.Value.mounts -le 0) {
                continue
            }
            if (-not $rates.ContainsKey($weapon.Name)) {
                $rates[$weapon.Name] = @{ shots = 0; mounts = 0 }
            }
            $rates[$weapon.Name].shots += $weapon.Value.shots
            $rates[$weapon.Name].mounts += $weapon.Value.mounts
        }
    }
    $perMountPerSecond = @{}
    foreach ($weaponId in $rates.Keys) {
        $perMountPerSecond[$weaponId] = if ($battle.combatSeconds -gt 0) { $rates[$weaponId].shots / ($rates[$weaponId].mounts * $battle.combatSeconds) } else { 0 }
    }
    return $perMountPerSecond
}

function Get-Winner($battle) {
    switch ($battle.winner) {
        "playerSide" { "pipeline" }
        "enemySide" { "vanilla" }
        default { $battle.winner }
    }
}

foreach ($caseKey in ($battlesByCase.Keys | Sort-Object)) {
    $battlesBySpeed = $battlesByCase[$caseKey]
    Write-Host ""
    Write-Host "== $caseKey =="
    if (-not $battlesBySpeed.ContainsKey("x1")) {
        Write-Host "no x1 battle to compare against"
        continue
    }
    $baseRates = Get-WeaponRates $battlesBySpeed["x1"]
    $fastestWeapons = @($baseRates.GetEnumerator() | Sort-Object Value -Descending | Select-Object -First $Weapons | ForEach-Object { $_.Key })
    $rows = foreach ($speed in ($battlesBySpeed.Keys | Sort-Object { $_.Substring(0, 1) -eq "s" }, { [int]$_.Substring(1) })) {
        $battle = $battlesBySpeed[$speed]
        $dealtByPipeline = $battle.enemySide.took.total
        $dealtByVanilla = $battle.playerSide.took.total
        $row = [ordered]@{
            speed = if ($speed.StartsWith("s")) { "x$($speed.Substring(1)) steps" } else { $speed }
            winner = Get-Winner $battle
            "pipeline DP lost" = [math]::Round($battle.playerSide.deploymentPointsLost, 1)
            "vanilla DP lost" = [math]::Round($battle.enemySide.deploymentPointsLost, 1)
            "damage ratio" = if ($dealtByVanilla -gt 0) { [math]::Round($dealtByPipeline / $dealtByVanilla, 2) } else { "-" }
            "time to finish" = if ($null -eq $battle.secondsToFinish) { "cap $([math]::Round($battle.combatSeconds))" } else { [math]::Round($battle.secondsToFinish) }
        }
        $rates = Get-WeaponRates $battle
        foreach ($weaponId in $fastestWeapons) {
            $row["$weaponId shots vs x1"] = if ($baseRates[$weaponId] -gt 0 -and $rates.ContainsKey($weaponId)) { [math]::Round($rates[$weaponId] / $baseRates[$weaponId], 2) } else { "-" }
        }
        [pscustomobject]$row
    }
    Write-Host (($rows | Format-Table -AutoSize | Out-String -Width 400).TrimEnd())
    $baseLine = ($fastestWeapons | ForEach-Object { "$_ $([math]::Round($baseRates[$_], 2))/s" }) -join ", "
    Write-Host "x1 shots per mount per combat second: $baseLine"
}
