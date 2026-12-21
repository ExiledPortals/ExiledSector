# Game harness

Launches the test install (`E:\Dev\Starsector Installs\Starsector`), loads a copy of a save, runs a scenario of steps against Exiled Sector screens, writes results and screenshots, and quits. The harness code in `exiledsector.harness` stays dormant unless the game starts with `-Dexiledsector.harness.save` or `-Dexiledsector.harness.newGame`, which only `run-harness.ps1` passes. Every run turns the campaign help popups off, so a tip can't pause the game mid-scenario.

```powershell
.\tools\harness\run-harness.ps1 -Scenario tools\harness\examples\open-screens.json
```

`-Save` picks a save folder name under `E:\Dev\Starsector Installs\Starsector\saves` (or an absolute path); without it the scenario's `"save"` field is used, then the fixture save `harness_fixture`. The run works on copies in `E:\Dev\Starsector Installs\Starsector\harness-runs\<timestamp>\`, so real saves are never touched. That folder ends up holding `results.json`, `starsector.log`, the JVM's `console.log`, `scenario.json` and `screenshots\*.png`. The script prints one PASS or FAIL line per step and exits 0 when every step passed, 1 when a step failed, 2 when no results were written (the game crashed or never loaded the save) and 3 when it timed out (`-TimeoutSeconds`, default 600).

The game always runs windowed, never full screen, because the engine's screenshots break in full screen. `-Resolution` defaults to 1920x1080, the most common player resolution, and the script refuses anything above it.

The save must load with the current build: saves made before Exiled Sector 0.10.0 don't, and the script warns about them. `-GameDir C:\Games\Starsector-0.98.5a-RC9` runs the playthrough install instead, with its own mods and saves (still on copies). An install with `starsector-core\fr.vmparams` is launched like `fr.bat`, from those JVM options, so Fast Rendering works; otherwise the script uses `vmparams`.

The game runs whatever is deployed to `E:\Dev\Starsector Installs\Starsector\mods\ExiledSector`, so deploy first; the script prints the deployed jar time.

## Fixture save

`fixture.json` starts a new game from the title screen, adds a ship of each hull size, saves, and the script copies that save to `saves\harness_fixture`. A run that uses the fixture builds it first when it's missing or older than `fixture.json`, and rebuilds it once and runs again when it no longer loads with the current build. `-RebuildFixture` forces a rebuild.

A scenario with a `"newGame"` object starts a new game instead of loading a save. `choices` lists the new game dialog options to pick in order after the character screen; an option the dialog only shows in dev mode can still be picked. It defaults to `["ngcDevStart"]`, the vanilla quick start, and `fixture.json` uses `nex_NGCDevStart` because the test install runs Nexerelin. `characterName` defaults to `Harness`. `"writeFixture": "name"` copies the save the run made to `saves\<name>` once every step passed.

`showcase-fixture.json` builds `saves\showcase_fixture` for recordings: a fleet rebuilt from an older playthrough, with its loadouts, levels and skill tree builds redone on the current tree, a ready fleet and no other fleets nearby. It isn't rebuilt automatically, so run it again after tree changes:

```powershell
.\tools\harness\run-harness.ps1 -Scenario tools\harness\showcase-fixture.json
```

## NPC fleet saves and battles

`examples\npc-fleet-save-<faction>.json` starts a new game, turns a 150 FP faction-quality `pipelineFleet` (level 25, pirates 15), fitted and levelled by the campaign (`byCampaign`), into the player fleet, readies it and saves it as `saves\npc_fleet_<faction>`, so each ship's refit screen and skill tree can be opened. `npc-fleet-saves.ps1` makes all seven (Hegemony, Tri-Tachyon, Luddic Church, Sindrian Diktat, Persean League, independents and pirates); `-Faction` picks some, `-Quality low` or `elite` and `-Level` make variants named after them, such as `npc_fleet_pirates_elite`.

```powershell
.\tools\harness\npc-fleet-saves.ps1 -Faction hegemony,pirates -Quality elite
```

`examples\npc-fleet-battles.json` is a suite with one case per faction: a pipeline fleet fights a vanilla-autofit fleet of the same faction, size and seed in the simulator at x4, with the player ship sidelined and a `watchBattle` camera you can take over, until one side has no ships left. It records the battle under `data.<faction>_battle`, takes two screenshots and cuts one clip per case with `-Record`. Each battle can take several minutes, so raise `-TimeoutSeconds`:

```powershell
.\tools\harness\run-harness.ps1 -Scenario tools\harness\examples\npc-fleet-battles.json -TimeoutSeconds 5400 -Record
```

`examples\npc-fleet-battles-wide.json` films the Hegemony and Tri-Tachyon battles of that suite with `watchBattle` set to `manual: false`, so the zoomed-out camera keeps every ship of both sides in frame and ignores input. It records the battle under `data.<faction>_battle` and cuts one clip per case with `-Record`:

```powershell
.\tools\harness\run-harness.ps1 -Scenario tools\harness\examples\npc-fleet-battles-wide.json -TimeoutSeconds 1800 -Record
```

`examples\npc-fleet-real-battles.json` fights the same matchups as real campaign battles instead of in the simulator: the same factions, seeds and levels, each on map seeds 1001, 1002 and 1003 (cases such as `hegemony_2`), once with the pipeline fleet as the player's ally (group `npc_real_battles_pipeline_ally`) and once as the enemy (`npc_real_battles_pipeline_enemy`), with the vanilla twin on the other side. Vanilla's battle creation builds the map, objectives, deployment from the map edges and both admirals, and each side deploys within the battle size as in play. The player fleet is reduced to its smallest ship, which stays in reserve, and both commanders get the starting command points with no skill or doctrine bonus, so either orientation is fought on equal terms. Each case records under `data.<faction>_pipeline_<side>_<run>_battle`, without screenshots or clips; `-Tag hegemony` runs one faction's six battles:

```powershell
.\tools\harness\run-harness.ps1 -Scenario tools\harness\examples\npc-fleet-real-battles.json -TimeoutSeconds 28800
```

`examples\npc-fleet-speed-check.json` measures what speeding up the battles costs: Hegemony and Tri-Tachyon at seeds 1 and 2, each at x1, x2, x4 and x8 through the time multiplier and at x4 through engine steps per frame, as its own case (such as `hegemony_seed1_x4` and `hegemony_seed1_s4`), so the cases differ only in speed. Each records its battle under `data.<case id>` until one side is gone or 900 combat seconds pass, without screenshots or clips. `compare-speeds.ps1` then prints a table per faction and seed with the winner, deployment points lost per side, the damage ratio, the time to finish and, for the weapons that fired fastest at x1, the shots per mount per combat second as a ratio to x1. `-Results` takes a run folder or its `results.json`, and `-Weapons` (3) sets how many weapons it compares:

```powershell
.\tools\harness\run-harness.ps1 -Scenario tools\harness\examples\npc-fleet-speed-check.json -TimeoutSeconds 28800
.\tools\harness\compare-speeds.ps1 -Results "E:\Dev\Starsector Installs\Starsector\harness-runs\<timestamp>"
```

## Scenario

```json
{
  "save": "save_UcheNiazi_1228493034787100064",
  "quitWhenDone": true,
  "steps": [
    {"step": "wait", "seconds": 3},
    {"step": "ignoreErrorsSoFar"},
    {"step": "openAtlas"},
    {"step": "wait", "frames": 30},
    {"step": "screenshot", "name": "atlas"},
    {"step": "expectNoErrors"}
  ]
}
```

| step | fields | passes when |
|---|---|---|
| `wait` | `frames`, `seconds` | both have passed |
| `mark` | `text` | always; logs `[ExiledSector] [harness] mark: text` |
| `startClip` | `name` | always; a recorded run cuts a clip from here (ending any open clip) |
| `endClip` | | a clip was open; the run ending also ends an open clip |
| `showcase` | `hideUI` (false), `paused` (false) | always; hides the version and FPS readout and, in the campaign, clears the message log, unpauses unless `paused` is set, and hides the campaign UI when `hideUI` is set |
| `openAtlas`, `openAtlasTree` | | the screen opened over the campaign |
| `openSkillTree` | `ship`: `flagship` (default), a fleet index, a hull id or a ship name | the refit screen opened on that ship and its skill tree is showing |
| `openRefit` | `ship`, as for `openSkillTree` | the refit screen opened on that ship, without opening its skill tree |
| `closeScreen` | | the top Exiled Sector screen closed |
| `moveMouse` | `to`: `centre`, `skillTreeButton`, `node:<node id or type>` (an allocated node of that type first), `item:<item definition id>` (its cell in an open Hull Items panel), `anchorFan:<wormhole anchor definition id>` (its slot in an open anchor fan), `button:<text>` (the first shown button whose text or custom data starts with it, ignoring case; dialog options match with or without their number, as in `button:5. View the Outer Reach Atlas` or `button:View the Outer Reach Atlas`), `panel:<plugin class>[#n]` (the nth shown custom panel whose plugin has that simple class name, the first by default), `atlasSystem:<n>` (the nth reachable, unfinished atlas system nearest the screen centre, with the atlas open), `atlasTerritory:<n>` (the nth shown, unfinished atlas system in an officer territory nearest the screen centre), `officer:<n>` (the nth active, identified face on the open Officers board, in reading order), `battleMark:<n>` (the nth skirmish mark on the open Officers board, in reading order), `atlasNode:<n>` (the nth allocatable atlas tree node nearest the screen centre, with the atlas tree open), `volume:<volume>` (that volume's star on the skill tree's hyperspace map, once the map is open), `tutorial:next`, `tutorial:skip` or `tutorial:replay` (the running tutorial box's Next or Finish and Skip Tutorial buttons, or the skill tree's ? button), a campaign target (see `moveFleet`, at its place on screen) or a screen point `"x,y"` (UI coordinates from the bottom left); `seconds` (0) | the real cursor glided there over that time, easing in and out, and stopped on it; the first move calibrates the cursor against the game window by moving it twice |
| `click` | `button` (`left` or `right`, default `left`), `ctrl` (false), `shift` (false), `seconds` (0) | the button was pressed where the cursor is, held for at least that time, and released, with Ctrl and Shift held around the click when `ctrl` and `shift` are true (Ctrl+Shift on a skill tree node allocates the path to it) |
| `key` | `key`: `F1` to `F12`, a letter, a digit, `Escape`, `Space`, `Enter` or `Tab` | the key was pressed and released, as `F1` toggling the expanded tooltips |
| `drag` | `to`: any `moveMouse` target; `seconds` (0), `button` (`left` or `right`, default `left`) | that button was pressed where the cursor is, held while the cursor glided to that target, and released there; Vaults of Knowledge's research tree pans with a right drag |
| `scroll` | `direction`: `out` (default) or `in`, `notches` (1), `seconds` (0) | that many wheel notches were sent, spread over that time |
| `focusAtlasSystem` | `system` (0), `anomalies`, `catalysts` | the nth unfinished system nearest the atlas origin (no specials) was reached, the anomalies were inserted into it regardless of its star, the player got one of each catalyst adding a `catalysts` anomaly and switched it on, and the atlas opened focused on it; the cell and each insertion's verdict go under `data.focusedSystem` |
| `zoom` | `to` | the top screen's camera jumped to that zoom, keeping its centre |
| `dumpUi` | | always; lists the shown buttons and custom panels of the core tab and dialog, with their text or custom data, centre and size, to find `moveMouse` targets |
| `screenshot` | `name` | the frame was saved as `screenshots\<name>.png` |
| `expectScreen` | `name`: `atlas`, `atlasTree`, `skillTree`, `craftingBench`, a screen class name or `none` | the top Exiled Sector screen matches |
| `expectNoErrors` | | no ERROR log line since the last error check; other mods' known noise listed in `HarnessLog.TOLERATED_ERRORS` (by logger and exact message) isn't counted and shows as `errorsTolerated` in `results.json` |
| `ignoreErrorsSoFar` | | always; later error checks skip earlier errors |
| `expectLog` | `contains`, `withinSeconds` (10) | a log line since the suite case started (since launch outside a suite) contains the text |
| `simulate` | `ship`, as for `openSkillTree` | the refit screen ran the combat simulator on that ship and its opponent picker is closed |
| `spawn` | `variant`, `side`: `enemy` (default) or `ally`, `count` (1), `distance` (2500) | the ships spawned, enemies in a row ahead of the player ship, allies beside it |
| `autopilot` | `on` (true) | the player ship's autopilot is in that state |
| `expectPhased` | `ship` (`player`, `enemy`, a hull id, a variant id or a ship name), `phased` (true), `seconds` of real time (2) | the ship was in that phase state on every unpaused frame sampled over that time |
| `speed` | `mult`, `mode`: `time` (default) or `steps` | with `time`, combat time runs at that multiple, each frame one engine step that many times longer; with `steps`, the engine runs that many normal-length steps each frame (a whole `mult` of at least 1), as vanilla's dev-mode fast-forward does, so weapons, hits and AI timers behave as at x1 at that many times the processing per frame; `1` resets either, and `endSimulation` and suite teardowns reset both |
| `followShip` | `ship`, as for `expectPhased` (`player` by default), or `ally` (the first fighting ship on the player's side other than the player ship); `zoom` (the current zoom) | the combat camera locks onto that ship at that zoom, ignoring the mouse; when it dies the camera moves to the next ship the selector matches, and lets go when none is left or the combat ends |
| `watchBattle` | `minZoom` and `maxZoom` (the game's `minCombatZoom` and `maxCombatZoom` settings, 0.5 and 2 in vanilla), `margin` in world units kept free around the ships (600), `easeSeconds` (1), `manual` (true) | some ship is fighting; from then on the combat camera keeps every live ship of both sides in frame (fighters and a sidelined player ship aside), centred on them and zoomed to fit within the zoom range, easing toward each new framing, and lets go when the combat ends or no ship is left; with `manual`, a left or right mouse drag, WASD or the arrow keys pan the view and the wheel zooms it within the zoom range, which holds the view where you leave it until `Home` hands it back to the framing, and those inputs no longer reach the game |
| `recordStats` | `ship`: `player` (default), `enemy`, a hull id, a variant id or a ship name; `name` | the ship's modified stats, dynamic stats included as `dynamic:<key>`, with each mod by source, its affinity totals, variant tags and whether a module finds its parent, are in `results.json` under `data.<name>` |
| `expectStatMod` | `ship`, as for `recordStats`; `source` (the start of a modifier source id, such as `exiledSector_officerSkill_`), `stat` (one stat name as `recordStats` writes it, any by default), `present` (true) | the ship has (or, with `present` false, has no) modifier whose source starts with `source`, on that stat when `stat` is set |
| `recordDamage` | `name` (`damage`), `seconds` of combat time (20), `untilNoEnemies`, `untilOneSideLeft`, `minEnemyDamage` (0) | the time is up, no enemy is left (with either flag) or no ship on the player's side is left besides a sidelined player ship (with `untilOneSideLeft`), and the enemy side took at least `minEnemyDamage`; hull, armor, shield and EMP damage per side and per ship of each side (same-named ships get a ` #2` suffix, a sidelined player ship counts nowhere) go under `data.<name>` |
| `recordBattle` | `name` (`battle`), `seconds` of combat time (900) | one side has no ships left or the time is up (in a campaign battle, once a side has deployed, it is out when it has no ships left on the field or in reserve, or when its whole fleet is retreating; a side that never deployed is never out, and when the game ends the combat first the record keeps what it saw); the time mult, whether the time limit was hit or the game ended the combat, whether it was a campaign battle, the combat seconds until the first damage, the battle size, the objectives on the map with how many each side held at the end, the objective-seconds each side and neither held and each side's share of all objective time, with `campaignBattle` the battle's setup, the winner (`playerSide`, `enemySide`, `draw` or `none`), the seconds until one side was gone, and per side the ships deployed, destroyed and retreated, the deployment points deployed, lost and retreated, the hull fraction left, the ships and deployment points still in reserve (the player fleet's own ships aside), in a campaign battle its maximum deployment points and whether it was in full retreat, the damage it took, each ship (keyed as in `recordDamage`) with its outcome, deployment points, hull fraction and damage taken, and per projectile or missile weapon its mounts, shots, shots per second and shots per mount per second (beams and decorative weapons aside, fighter weapons without mounts) go under `data.<name>`; a sidelined player ship and the command shuttle count nowhere, and ships still retreating at the end count as retreated |
| `recordHelixBeams` | `ship`, as for `expectPhased` (`player` by default); `name` (`helixBeams`), `seconds` of combat time (20), `minSweepDegrees` (0.5), `minArmorCells` (0), `splitDrones` (no check), `splitDroneBeams` (no check) | the time is up or the ship left the battle, a beam weapon on it fired a Split Optics helix, both strands of every helix weapon dealt damage, one of its strands hit at least `minArmorCells` distinct armor cells, the widest swing of its beams reached `minSweepDegrees`, with `splitDrones` the most Lion's Gaze drones out at once was exactly that many and they dealt damage, and with `splitDroneBeams` the most beams one of them fired at once was exactly that many; per weapon its beam count, swing per beam and per-strand hits, damage, shield damage and armor cells go under `data.<name>` |
| `recordPhaseReactions` | `ship` (the phase ship, as for `expectPhased`), `name` (`phaseReactions`), `seconds` of combat time (30), `beams`: `split` (default, beams fired by Lion's Gaze drones) or `direct` (any other beam), `minHits` (1), `minReactionShare` (0), `reactionSeconds` (1) | the time is up or the phase ship or the player ship left the battle, beams of that kind started hitting the ship while it was unphased with its cloak ready at least `minHits` times, and its cloak came on within `reactionSeconds` of at least `minReactionShare` of those hits; every hit of either kind, with its flux, hard flux, cloak readiness and how long the ship took to phase, goes under `data.<name>` |
| `npcFleet` | `variant`, `count` (1), `faction` (`remnant`), `nodes` (40), `seed` (the case seed), `trees` (NPC tree tags, used in turn instead of generating), `nodeLimit` (-1, every node), `dropNodes` (node ids), `withTrees` (true) | a passive fleet of those ships, far from the player (or outside any location without trees), got NPC trees generated from `seed` plus the member's index (or the given tags), cut to the root and the first `nodeLimit` nodes and without `dropNodes` and the nodes only they reached; each member's seed and tree go under `data.npcFleet` |
| `pipelineFleet` | `faction`, `fleetPoints` (150), `fleetType` (`patrolLarge`), `quality` (`low`, `faction` or `elite`; rolled as in game when left out), `level` (the game's own rule), `seed` (the case seed), `vanilla` (false), `asPlayerFleet` (false), `hostile` (false), `byCampaign` (false) | the game's fleet factory made the fleet from `seed` and the step fitted, levelled and audited it in place next to the player fleet the way the campaign's sweep does, with the campaign kept paused; with `byCampaign` the unpaused campaign did it instead (or the step levelled it at once after 20 s), which also lets the campaign spawn unrelated fleets and intel, so only the `npc-fleet-save-<faction>.json` scenarios use it; with every ship's level forced to `level` when set; with `vanilla` the same fleet was fitted by vanilla autofit with no trees and its ship names start with `V-`; without `asPlayerFleet` it stays beside the player, passive unless `hostile`; with it, the ships replaced the player fleet with their exact fits, trees as allocated nodes at their level, the NPC officers joined the player's officers and the commander's ship became the flagship at full CR, and the detail lists what a player ship can't show; per member its hull, variant, job, quality, theme, fit, tree, grants and officer go under `data.pipelineFleet` (`data.vanillaFleet` with `vanilla`) |
| `spawnFleet` | `side`: `enemy` (default) or `ally`, `distance` (2500), `fleet`: `npc` (default), `pipeline` or `vanilla`, `sidelinePlayer` (false) | in the simulator, every ship of the last `npcFleet`, `pipelineFleet` or `pipelineFleet` with `vanilla` spawned on that side with its tree; with `sidelinePlayer` the player ship was moved to a corner, phased and made immune, and both sides line up `distance` apart across the middle of the map |
| `endSimulation` | | the simulator closed and the campaign is back |
| `campaignBattle` | `pipeline`: `ally` (default) or `enemy`, `mapSeed` (the case seed), `forceObjectives` (false), `aiRetreat` (true), `seconds` to load (60) | from the campaign, the last `pipelineFleet` and `pipelineFleet` with `vanilla` met the player fleet in a real battle through an encounter dialog, the pipeline fleet on the given side and its twin on the other; the player fleet was cut to its smallest ship, the rest mothballed until the battle ends; both commanders' command points were set to the game's starting command points; the map was seeded with `mapSeed`; the deployment dialog was dismissed without deploying, and if the player's ship deploys anyway it is sidelined as with `spawnFleet`; `forceObjectives` puts objectives on any map and `aiRetreat` false keeps the AI from retreating |
| `endBattle` | | a `campaignBattle` ended: the combat was ended, the battle dialog finished the battle (no loot, experience or reputation) and closed, and the player's mothballed ships were restored; fails, after finishing the battle and closing the dialog itself, if the dialog didn't |
| `addShip` | `variant`, `count` (1), `name`, `strip` (false), `weapons` (slot id to weapon id), `wings`, `hullMods`, `vents`, `capacitors`, `flagship` (false), `captain` (an important person id such as `sotf_sierra`), `officer` (Exiled Sector officer skill id to level, such as `{"exiledSector_component_tuning": 2}`), `replaceFleet` (false) | the ships joined the player fleet at full CR and the fleet's skill trees synced; `strip` first removes the variant's weapons, wings, hull mods, vents and capacitors like the refit screen's Strip, then the given weapons, wings, hull mods, vents and capacitors are fitted (given weapons replace all of the variant's, unknown ones are skipped and listed); the ship became the flagship when set, that important person captains it when `captain` is set, a new sleeper officer with exactly those officer skills captains it when `officer` is set, and every ship the fleet had before was removed when `replaceFleet` is set |
| `levelShip` | `ship`, as for `openSkillTree`; `level` | the ship reached that level, or the level cap |
| `buildTree` | `root` (a root node type such as `root_high_tech`), `goals` (node type ids or node ids), `nodes` (0, no limit), `fill` (true) | with the skill tree open, the root was chosen if the ship had none, and paths were allocated as a player would to the nearest node of each goal type in turn, cycling through the goals until the points ran out, the tree reached `nodes` allocated nodes or a pass allocated nothing, and, unless `fill` is false, any points left went to small nodes next to the build, goal types first; goal types with no node allocated are listed as out of reach |
| `grantNodes` | `ship`, as for `openSkillTree`; `nodes` (node ids such as `lions_gaze_1`) | the nodes were added to that ship's tree as fleet grants, wherever they sit, and were still allocated after the tree synced; nodes it already had are listed |
| `clearFleets` | `radius` (0, the whole location) | every other fleet in the player's location within the radius, stations aside, was despawned; fails while a `campaignBattle` is still open |
| `readyFleet` | `suppliesShare` (0.6), `clearCargo` (false) | with `clearCargo`, all cargo was thrown out first; every ship was repaired to full CR, crew was set to the fleet's minimum plus a tenth, fuel filled, and supplies set to that share of the free cargo space |
| `saveGame` | | the campaign saved |
| `addItem` | `item` (an item definition id such as `wormhole_anchor_hegemony`), `count` (1), `seed` (1), `modifiers` (rolled by the item when left out) | that many copies of the item, rolled from the seed with that many modifiers, were added to the player fleet's cargo |
| `installHullItem` | `ship`, as for `openSkillTree`; `item` (a hull item definition id such as `unique_anger`), `seed` (1), `module` (a module slot id such as `WS0007`, on a module with its own skill tree) | the item, rolled from the seed, went into storage and was socketed into the first empty allocated Modular Hull Socket it fits on that ship, or on the module in that slot |
| `addUnlockedWeapon` | `weapon` (a base weapon id such as `tachyonlance`), `rarity` (`common` or `rare`, default `rare`), `modifiers` (weapon modifier ids such as `UNLOCKED_WEAPON_RANGE_PERCENT`, rolled from the seed; four random ones when left out), `seed` (1), `ship`, as for `openSkillTree` (left out: storage only), `slot` (a slot id; the first slot of the weapon's size it fits when left out) | the DRM-unlocked weapon was made and went into storage, or was mounted in that slot on that ship |
| `addUnlockedLpc` | `wing` (a base wing id such as `longbow_wing`), `rarity` (`common` or `rare`, default `rare`), `modifiers` (LPC modifier ids such as `UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT`, rolled from the seed; four random ones when left out), `seed` (1), `ship`, as for `openSkillTree` (left out: storage only), `bay` (a fighter bay index; the first bay when left out) | the DRM-unlocked LPC was made and went into storage, or was fitted in that bay on that ship |
| `openCraftingBench` | `weapon` (a base weapon id) | the crafting bench opened over the campaign, with the first unmounted DRM-unlocked weapon of that base weapon loaded when `weapon` is set |
| `setSetting` | `setting` (an Exiled Sector LunaLib field id such as `exiledSector_moduleTreesAdvanced`), `value` (a number, `true`, `false` or text) | the setting reads back as that value for the rest of the run; the settings file is not changed. Close the refit screen first and follow with `levelShip` so the fleet syncs to the new value |
| `addSpecial` | `item` (a special item id such as `exiledSector_reforge_cipher`), `data`, `count` (1) | that many of the special item were added to the player fleet's cargo |
| `addCargo` | `commodity`, `amount` | the commodity was added to the player fleet's cargo |
| `growAtlas` | `systems` (0), `tier` (1), `identifyOfficers` (false) | that many reachable atlas systems nearest the origin were completed at that tier, granting their atlas skill points, and with `identifyOfficers` every atlas officer was identified |
| `foundColony` | `size` (4), `industries`, `supply` (commodity id to amount), `nearHypershunt` (false) | a player colony was founded on the nearest uncolonised planet (to the player, or within range of the nearest coronal hypershunt, which is made usable), with those industries and extra supply, the player faction counts as named, and the player fleet moved beside it; details go under `data.colony` |
| `visitColony` | | the interaction dialog with the colony `foundColony` made earlier in the run opened |
| `visitNearest` | `type` or `target` | the interaction dialog opened with the nearest custom entity of that type, such as `equipment_cache`, or with the campaign target (see `moveFleet`), in the player fleet's location |
| `openRuleDialog` | `trigger` | a rules.csv dialog opened on the player fleet and fired that trigger, such as `SierraConvOpen` for Sierra's conversation |
| `setMemory` | `key` (`$global.<name>`), `value` (a number, `true`, `false` or text) | the sector memory key was set to that value, numbers as decimals, as in `$global.sotf_timeWithSierra` |
| `moveFleet` | `to`: `entity:<custom entity type, tag or id>` (the nearest such entity in the player fleet's location), `fleet:<name>` (the nearest fleet with that name, ignoring case), `boltHole` (the nearest standing excavation site planet of the live run), `picketGap` (the middle of the widest gap in the depot pickets' ring) or `picketGap:outside` (that gap pushed 400 further out from the post); `teleport` (false), `distance` (150), `slow` (false), `seconds` (60), `arrive` (true) | with `teleport`, the player fleet was placed that far east of the target's edge; otherwise it flew there, moving slowly with `slow`, and came within `distance` before `seconds` ran out, or with `arrive` false simply flew toward it for `seconds` |
| `transponder` | `on` (true) | the player fleet's transponder was turned on or off |
| `destroyFleet` | `target`: `fleet:<name>` | that fleet was despawned as if destroyed in battle, so its despawn listeners drop their loot |
| `surveyPlanets` | | every planet in the player fleet's location was fully surveyed |
| `closeDialog` | | the open interaction dialog, with any loot screen in it, was dismissed |
| `campaignZoom` | `to`: a zoom factor (the farthest when left out) | the campaign map zoom was set to that factor, clamped to the game's zoom range |
| `openCoreTab` | `tab`: a core UI tab id such as `outposts` (the Command tab), `intel` or `cargo` | that tab of the core UI opened, closing any other first |
| `console` | `command` | that Console Commands command line, such as `ExiledSectorShowcaseLoot spawn`, ran on the campaign map and reported success |
| `aimAtlas` | | the open atlas centred on the unfinished systems of the opening-sized view that shows the most of them, counting those in officer territory extra and finished ones against it; the atlas reopens there after closing, and the cell goes under `data.aimedAtlas` |
| `officerTurns` | `turns` (1), `moves` (0), `skirmish` (false) | the atlas officers took that many turns; with `moves`, before the last turn enough subordinates were given more renown than their superiors that the last turn swapped at least that many officers to another rank, so Replay shuffles them; with `skirmish`, when the last turn declared no challenge between officers, a free superior and subordinate pair declared one, so the Officers board shows a skirmish mark |
| `dressOfficers` | `scars`, `rewards` (a count or a range like `[3, 5]`), `seed` (7) | every identified atlas officer got that many distinct scars that act on its flagship and as many reward rows from its rank's starting item rolls, replacing what it had |
| `openChart` | `seed` (1, or the case seed in a suite), `tier` (1), `anomalies`, `region`, `layout`, `anomalyData` (anomaly id to data), `atlasNodes` | a Star Chart run opened beside the player fleet with one entry and the fleet jumped inside, and every forced anomaly is in the run (conflicting or mod-gated ones are dropped silently, so this fails); the atlas nodes add their chart lines as if allocated, without touching the atlas; details go under `data.chartRun` |
| `lockPhasePlanet` | `type` (a planet type id such as `terran`) | the first planet in the run that can be locked, one of that type first, was surveyed and locked for the Phase Displacement Gate; with `type` and no such planet, the first lockable one was changed to that type first; the lock goes under `data.phaseLock` |
| `defeatChartBoss` | | the run's boss fleet was destroyed outside battle and the run's objective counts as complete |
| `leaveChart` | | the player fleet jumped back out of the run and the run closed |
| `passDays` | `days`, `speed` (50) | that many campaign days passed, with the engine stepped `speed` times a frame in 0.1 s steps, like fast-forward, and the player fleet left alone by other fleets |
| `expectPhasePull` | `name` (`phasePull`) | the gate has a pull job that isn't paused; its days, pause and whether its phase gate is in orbit go under `data.<name>` |
| `advancePhasePull` | `days` (the rest of the pull) | the pull advanced that many days at once, unless paused; when that ends it with the player fleet in the phase gate's system, the planet phased in and the gate faded out |
| `expectPhasedPlanet` | | the pull finished, its phase gate is gone, and the locked planet orbits in the gate's system with its type, kept conditions and traits; details go under `data.phasedPlanet` |

`examples/phase-pull.json` drags a Star Chart planet into a new colony's system: it founds the colony with a Phase Displacement Gate, locks a planet in a run, clears the run, and passes the 120-day pull.

Combat steps run between `simulate` and `endSimulation`; `examples/simulate-combat.json` runs a short fight. `examples/check-phase-vs-split-beam.json` checks whether a Harbinger phases away from a High Intensity Laser: first fired straight at it, then split onto it by Lion's Gaze off a Dominator in front of it. `examples/check-officer-skills.json` revives a Sleeper Habitat officer and checks the sleeper officer skills on a carrier, on a ship with modules and on its modules in each module mode. Combat screenshots are taken below the combat HUD.

Each step times out after 30 seconds unless it waits longer by design. A failing step doesn't stop the run. Screen opens record the `[perf]` timing line in the step detail.

## Suites

A scenario with `"groups"` instead of `"steps"` is a suite: many cases that run one after another in one game session. A group is usually one anomaly; its `setup` steps run at the start of each of its cases, and `requiresMods` lists mod ids it needs, so its cases are skipped when one is missing. Each case has an `id`, optional `tags` and `seed`, and its `steps`. A case's full id is `group/case`, and its seed defaults to a hash of that id; `openChart` without a `seed` uses it.

```json
{
  "groups": [
    {"id": "excavation_sites", "tags": ["dense_nebula"], "setup": [{"step": "wait", "frames": 5}], "cases": [
      {"id": "open_shaft", "steps": [{"step": "openChart"}, {"step": "leaveChart"}]}
    ]}
  ]
}
```

Before the first case the harness records a baseline: the player fleet's location, members, CR, hull and cargo, the transponder, the atlas and item state, and a census of Star Chart content. Every case starts with `ignoreErrorsSoFar`, ends with `expectNoErrors`, and then tears down: it ends any combat, finishes any open campaign battle, closes any dialog, restores the baseline, closes any open run, and fails when the run stays open or Star Chart content is left behind. A failing step skips the rest of its case and goes straight to the teardown. A failing teardown stops the session, because the cases after it would start from a dirty game; the script then relaunches the game for the remaining cases, at most `-MaxRelaunches` (10) times.

`-Group excavation_sites`, `-Case excavation_sites/open_shaft` and `-Tag dense_nebula` run only the matching cases, and `-StartAfter` skips every case up to and including the named one. The script prints a CASE PASS, FAIL, SKIP or NOT RUN line per case and a total per group, and `results.json` lists them under `cases`, `skippedCases`, `notRunCases` and `abortedAfterCase`.

## Recording

`-Record` films the game window for showcase videos. Once the window appears the script centres it on the primary monitor, keeps it on top, and records its 1920x1080 client area with ffmpeg's Desktop Duplication grab (`ddagrab`) at `-RecordFps` (60), without the mouse cursor or sound, on the NVIDIA encoder or `libx264` when that fails. The game has to stay windowed: Starsector breaks screen capture in full screen and borderless modes. Keep the window uncovered and the mouse off it while a take runs, since a hovering cursor opens tooltips in the shot.

The whole run lands in `recording.mp4` in the run folder. Every `startClip` and `endClip` pair is also cut into `clips\NN_<name>.mp4` with half a second of padding on each side, so a scenario can stage several shots in one launch. Clip times come from the wall clock, matched to the recording's length, so they stay within a frame or two.

Start a take with a `showcase` step so the shot has no version readout, Version Checker messages or pause banner. Clips play at a constant frame rate.

The mouse steps drive the real cursor, so leave the mouse alone while such a take runs. A scenario with a `moveMouse` step records the cursor; others leave it out. `examples/record-skill-tree.json` films `art/description/skill_tree.gif`: it clicks the Skill Tree button on a fresh ship, picks a starting root and zooms out to the volumes. `examples/record-wormhole-anchor.json` films `art/description/wormhole_anchor.gif`: it fans out the anchors on a Stable Location, installs a Hegemony Wormhole Anchor and travels through it; it needs the test install's LunaLib setting that allows wormhole anchors before the Janus Device. `examples/record-hull-upgrades.json` films `art/description/hull_upgrades.gif`: it allocates a Modular Hull Socket on a fresh ship and installs a hull item in it. `examples/record-hull-items.json` films `hull_items.gif`, browsing a few hull items and installing two, `examples/record-crafting.json` `crafting_nanoswarms.gif` and `crafting_use.gif`, and `examples/record-star-charts.json` `atlas_open.gif`, `atlas_system.gif`, `atlas_chart_bench.gif`, `officers.gif` and `atlas_tree.gif`, and `examples/record-loot.json` `loot.gif`, salvaging an equipment cache that `ExiledSectorShowcaseLoot spawn` filled with only Exiled Sector loot, and `examples/record-anomalies.json` the clips merged into `anomalies.gif`: a fully open Spatial Breach, a Supply Convoy's tooltip and pod loot, a bolt-hole's choice of frigates or marines, and three shades sneaking slowly past a Depot's pickets before raiding it, with each chart opened from a Gateway colony the take founds first, `examples/record-phase-in.json` `phase_in.gif`, a terran planet phasing in through its Phase Gate after five seconds of the gate, and `examples/record-split-optics-helix.json` three Split Optics helix clips with their checks: continuous beams sweeping a shieldless Buffalo Mk.II, burst beams on a shielded Dominator, and Lion's Gaze splitting the helix into one drone that fires its own helix between two Cerberuses, and the Star Charts take needs the Star Charts debug tools off so the bench shows no debug button. Put a short `wait` after the last `endClip`, since the clip's padding would otherwise catch the game closing. Turn a clip into a GIF with `tools\make-gif.ps1`.

```powershell
.\tools\harness\run-harness.ps1 -Scenario tools\harness\examples\record-atlas.json -Record
```
