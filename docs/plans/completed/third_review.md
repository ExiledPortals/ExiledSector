# Third review (2026-12-25)

Eight read-only Opus 5.5 high-effort review agents covered skill effects (now including auras), items, the skill tree, star chart runs, anomalies and the Atlas, loadouts and core UI, saves and lifecycle, and abstractions across modules. A ninth agent proposed a package structure. The briefs excluded everything in the earlier reviews and the settled non-bugs. Items marked verified were re-checked by hand against the code; medium means one link is still unchecked.

## 1. Bugs

Star charts:
- [x] Boss rewards are lost when a later engagement of the same battle is lost. `ChartObjectives.bossFellInBattle` marks the objective complete, sets Atlas completion, starts Boss Vengeance and rolls the boss charts, officer loot and anomaly boss loot into the battle's loot at kill time, but `ItemLootListener` records won or lost per engagement and delivers nothing when the last one was lost. `twinBossFell` has the same problem with `TWIN_BOSS_CHARTS_GIVEN`. Fix, with no loot ever delivered straight to cargo:
  - Boss falls and the battle is won: complete the objective (Atlas, intel, Boss Vengeance) and roll its loot only when the loot screen is built (`BossDefeatLootSource.addEncounterLoot`); set `TWIN_BOSS_CHARTS_GIVEN` there too.
  - Boss falls and a later engagement is lost: leave the objective open and let the battle's loot go, as vanilla does; the run's reconcile then finds the boss gone and takes the pod path below.
  - Loot with no loot screen to land on drops as cargo pods where it fell, using the pod spawning `ConvoyCargo.dropPods` already does (`Misc.addCargoPods`, tagged to the run). This replaces every current straight-to-cargo path: `ChartObjectives.deliverToPlayerCargo` (boss gone outside a player battle via `fleetGone`/`reconcile`, Skirmish flagships lost in a lost engagement) and `ItemLootListener.reportBattleFinished`'s `deliverBattleLoot` fallback for a won battle without a loot screen, across every `LootSource`.
  `charts/objective/ChartObjectives.java:140-234`, `charts/objective/BossDefeatLootSource.java`, `core items/drop/ItemLootListener.java:65,117-125` (verified)
- [x] Supply Lines hands an officer feedstock whenever a convoy's freighters reach zero, even when holdouts destroyed it without the player; the line says "supply convoys you defeat". Fix: require the player in the battle. `charts/anomaly/convoy/ConvoyScript.java:257-272` (verified)
- [x] Convoy ships delivered to held excavation guardians reset their loot ledger to the current size while the paid share stays, so less loot is left to earn. Fix: `raiseStart` per added ship. `charts/anomaly/excavation/ExcavationDeliveries.java:130-136` (verified)
- [x] A Faction Skirmish winner the player beat in the same run still has its last chance cleared and keeps its renown gain and trophies (mirror of the loser fix). `charts/officer/turn/OfficerTurn.java:282` (verified)
- [x] Losing a battle in which the player killed an officer's flagship runs both a victory and a defeat turn for that officer. Fix: skip the victory turn when its flagship is gone or the run already recorded it beaten. `charts/officer/turn/OfficerTurns.java:59-82` (medium)
- [x] Storm Front frigates join only the fleet the player engages, not enemy fleets vanilla pulls into the same battle. Fix: reinforce every hostile fleet of the battle in `ChartCampaignPlugin.pickBattleCreationPlugin`. (medium)
- [x] Opening a new chart from the Atlas while the old run's close is paused closes the old run a second time, and the stale close keeps stepping. `charts/run/ChartRunActions.java:96-97`, `ChartRunScript.java:152-170` (medium)
- [x] A run whose boss fleet fails to spawn still opens, consumes the chart and marks the Atlas cell failed. Fix: refund and abort, or don't mark it failed. `charts/run/ChartRun.java:273-279`, `charts/atlas/AtlasProgress.java:148-154` (needs a generation failure)

Items and loot:
- [x] Feedstock-only and spent fleets still roll faction fleet drops (Wormhole Anchors, modspec caches, root conduits, doctrine archives). The faction maps never check `itemShare`. The Nexus and mothership guards respawn every 15-25 days, so they can be farmed. `skill-tree items/drop/SkillTreeLootSource.java:87-99,126-138` (verified)
- [x] A node blueprint restock deletes blueprints the player sold to that market. Fix: tag our own listings as `MarketItemStock` does. `skill-tree items/blueprint/NodeBlueprintStock.java:55-61` (verified)
- [x] Clearing a sold ship's DRM items creates cargo in every submarket. Fix: `getCargoNullOk()`. `loadouts items/unlocked/UnlockedItemCustody.java:131-138` (verified)
- [x] "Became rare" on a DRM item turns a rare one common with the became-rare message, and leaves a 0-1 modifier common still common. `loadouts items/unlocked/UnlockedItemReforging.java:23-40`, `star-charts ui/chart/ForgeCraftingBench.java:185-188` (verified)
- [x] The forge bench keeps showing the pre-program details after a program runs, and after a twice-corruption replacement it holds the old item. `core ui/socket/CraftingBenchOpenFlow.java:233-255` (medium)
- [x] Crafting items drop in battles and salvage when no enabled domain can use them. `core items/drop/SalvageSiteDrops.java:172`, `core loot/CraftingLootSource.java:72`
- [x] The twice-corrupt forge program text leaves out LPCs. starCharts `en.json:1356` and zh_CN.
- [x] A failed DRM index read keeps that file as the append target, so the next item rewrites it without its other entries. `loadouts items/unlocked/UnlockedItemIndex.java:80-131`

Skill tree:
- [x] Clicking an anchor wormhole's exit releases the volume and refunds it, then the exit reopens at once; the confirmation promises to close the wormhole. Fix: release through the socket, with the preview and the action sharing one change. `skills/ShipTrees.java:244-250,391-400`, `ui/node/TreeAllocationSession.java:378-394` (verified)
- [x] A research station subsystem node with a learned phantom conflict re-queues its revert every campaign frame (`RespecPlan` releases nothing for station nodes), with a full member sync and a false "removed and refunded" log line each time. `effects/phantom/PhantomConflictWatch.java:223-252`, `skills/RespecPlan.java:19` (verified RespecPlan, loop medium)
- [x] Integration refunds are priced at the current LunaLib cost mode, not what was paid: integrate 6 on Static (12 SP), switch to Exponential and a Deintegration Schematic refunds 63. Fix: store SP spent per ship (new saved field with a default). `items/schematic/DeintegrationSchematic.java:17-20`, `skills/IntegratedNodes.java:31-51` (verified)
- [x] Elite aura NPC ships can keep Safety Overrides their tree was built without. Fix: one shared "SO possible" check that includes aura status. `skills/npc/build/NpcBuildContext.java:79`, `effects/NpcFleetLeveller.java:674-682`, `skills/npc/inflate/NpcWeaponStep.java:222-226` (medium)
- [x] Emptying or swapping a socket while undocked can drop a granted logistics notable. `ui/node/SocketActions.java:133-142,211-217` (low)

Skill effects:
- [x] Shared Fate scales the whole hit down but shares only the shield and hull damage, so the armor part vanishes: a hidden damage reduction on armored fighters. `skilleffect/fighter/PhaseEntangledWingsListener.java:77,98-102` (verified). Fix: armor stays local and is never shared, since armor damage is placed by the impact point and a wingmate has no matching spot.
  - Keep the hit point from `modifyDamageTaken` and, in `reportDamageApplied`, put the missing armor damage (`getTotalDamageToArmor()` / kept fraction minus what was dealt) on the struck fighter's own armor grid around that point, spread over the surrounding cells the way the engine spreads a hit.
  - First decompile `Ship.applyDamage`/the armor code to check whether the damage modifier also shrinks the hit strength the armor check uses. If it does, the shrunk hit is blocked more by armor and the hull share computed from `keptHull / keptFraction` comes out too low: work out the hull damage the whole hit would have dealt after the local armor and share that instead.
  - Shield and hull sharing stay as they are.
- [x] About a dozen effects join the combat engine once when built and never retry, so they do nothing on the player's ship in the refit simulator: Wreck Plating, Wreck Reclaim, Pirate Frenzy, Retaliatory Routines, Stardust, Heartless, the Intrusion reset, hull regrowth, ally repair, the EMP-dealt vent, Seraph Hunting, EMP conversion and EMP damage. Auras had the same bug (fixed in d82db52f7). Fix: register on the first combat frame. `skilleffect/ShipDestructionWatch.java:44-47`, `DealtDamage.java:64-67`, `EmpOnlyHits.java:53-74`, `special/IntrusionListener.java:56` (verified registration, simulator timing from the aura fix)
- [x] Two system swaps on one ship flip the hull spec on every stats pass and the last applied wins (e.g. Adaptive Gravity Drive plus Half-Remembered Song): `syncVariantRewrites` syncs to the first swap, then each swap's `SystemSwapBacking.apply` syncs to its own, making a fresh hull spec copy each time; `syncHullSpecChanges` outside stats passes shows the first. `skilleffect/shipsystem/SystemSwapBacking.java:25-29`, `core effects/SkillTreeHullMod.java:75,110-113,153-161` (medium). Fix, making every system swap mutually exclusive, present and future, with `SystemSwapBacking` itself as the marker (no data flag or tag; the `ship_system` theme tag also covers nodes that only boost the system):
  - One helper beside `SystemSwapBacking` (core `skilleffect.shipsystem`) lists the swaps a ship has from its resolved tree, which already holds allocated nodes and socketed hull items.
  - Refuse a second swap where one can be added, both asking that helper: `NodeEligibility.check` (player allocator and NPC builder) and the hull item socket refusal beside `SocketLimits` (socketing refused while a swap node is allocated, and the reverse), each with a reason line.
  - Only `syncVariantRewrites` changes the system: drop the sync from `SystemSwapBacking.apply`.
  - When two swaps still meet on one ship (old saves, changed socket rules), neither applies, the ship keeps its own system and the tree summary shows a conflict line, as `slotConversionConflicts` does for weapon slots.
  - Tests: a data test finds every registered effect backed by `SystemSwapBacking` and checks any two refuse each other on one ship; a rule test checks only `ShipSystemSwap` calls `setShipSystemId`.
  - Out of scope: other mods' hull mods that swap the system through the hull spec.
- [x] No Retreat resets retreating every frame, so an Emergency Phase Anchor dive may leave the ship off-map and invulnerable. `special/NoRetreatListener.java:20-24`, `phase/PhaseAnchorDiveListener.java:94` (medium, listener order unchecked)

UI:
- [x] The crafting bench details pane rebuilds outside the game-text language when F1 flips, and the storage panel's "crafting items stored" notice is translated before it; with Chinese on a game without CJK fonts both show missing glyphs. `core ui/socket/CraftingBenchPanel.java:574-577`, `ItemStoragePanel.java:157-159` (verified)

## 2. Design questions

- [x] Decided: switching Star Charts off deleting every sector anomaly from the loaded save for good (excavation sites, debris and their dormant fleets, breaches) is fine, but the setting must say so. Fix: extend `settings.starCharts.enabled.tooltip` (starCharts en/zh_CN), in the wording the per-anomaly sector settings already use: "When off, Star Charts and Ciphers stop dropping and the Wormhole Gateway can't be built or used. Charts you hold are kept. Turning it off also removes Excavation Sites, debris fields and breaches from the current game; turning it back on doesn't bring them back." `charts/anomaly/sector/SectorAnomalies.java:97-106` (verified)
- Decided, no change: the remembered Unlocked tab stays shared by the weapon and fighter pickers. `loadouts ui/refit/UnlockedPickerMode.java`
- Decided, no change: the D-mod aura reserves flux while the ship has no d-mods and the aura does nothing.
- [x] Decided: Perfect must not raise an immutable modifier. Fix: `ItemForging.perfectible` skips `rolled.immutable()`, as `excisable` does, and `perfect` refuses one; the star-charts `ForgeOperation` reads `perfectible`, so the forge follows. Test that an immutable modifier is never offered or changed. `core items/crafting/ItemForging.java:88-103` (verified)
- Decided, no change: socket edits in template mode (install, transfer in, empty) act on the live ship, as outside it; the plan covers nodes only.

## 3. Per-frame cost

- [x] Damage taken near the flagship rebuilds a map of every captained ship each frame (`defense/FlagshipGuard` → `Flagships.CaptainedShips`); throttle as `scar/AllyProximity` does.
- [x] Ships once inside Anger, Wrath or Hatred keep running the hit-mixing pipeline after the aura leaves; return early when all magnitudes are 0. `aura/AuraHitDamageListener.java:39-46`
- [x] The two refit picker watchers each scan the dialog for the open picker every frame (see 4).
- [x] The excavation shaft battle plugin runs its deployment-screen reflection twice a frame. `charts/anomaly/excavation/ExcavationBattlePlugin.java:63-86`
- [ ] Grant-only NPC ships repeat a bounty lookup on every stats refresh. `skills/npc/level/NpcLevelCaps.java:269-278` Skipped: not per frame (stats refresh only), and no clean invalidation since a bounty can attach to an existing fleet.
- [x] Allocations: `IconFxKit.framePoint` (20 float arrays per framed icon per frame), `GhostFlight` (about 10 Vector2f per flight), `WormholeArt:110`, `TreeAllocationSession.plannedNodeSlots`, `SocketActions.socketedRadiusFootprint`, and small ones in Lion's Gaze, Refraction and beam reflection.

## 4. Abstractions

- [x] One core refit picker watch for `PickerFilters` and `UnlockedRefitWatcher`: refit enter and leave, the picker scan once a frame, and the picker class names (now written three times).
- [x] A core `WeaponTypeStats` for the per-weapon-type stat switches written six times (damage, rate of fire, ammo, ammo regen, flux cost).
- [x] A shared base for `DoctrineArchive` and `Subroutine` (frozen doctrine nodes and the four implicit overrides). `frozenDoctrineNodes` is save-stored: keep its name and check a save round trip.
- [x] One `DamageShaping` for the eight method bodies `HitMix.Hit` and `DamageMixPreview` share, so combat and tooltip stay in step.
- [x] Merge the two `TransientScripts` classes; `TooltipWatcher.register` uses the add-if-missing helper.
- [x] Existing helpers: `WeightedPick` for `NpcSplashes.pickWeighted`, `NpcShipVariety.weightedPick`, `CorruptionTier.roll`; `CombatQueries.isHostile` for five hand-written hostility checks; one popup list base for `FleetShipList` and `LinkedTreesList`; one chart-effect column parser for `ChartAnomalies` and `AtlasData`; `fitsEverySlot` on `NpcFluxUnit`. Built except `CombatQueries.isHostile`, adopted only in Flak Burst: the other checks count neutral ships as hostile.
- [x] `CraftCost` to star-charts (all its users are there); `SchematicItemPlugin` to skill-tree.
- [x] Split `NpcFleetLeveller` (694 lines, 14 npc classes import it for helpers): fleet seeds and keys, personality helpers to `NpcPersonalities`, identity helpers, `FleetLevelContext` in its own file.
- [x] Finish the skill-tree `effects` split: module tree classes to `effects.module`, NPC fleet listeners to `skills.npc.fleet`. Built except `NpcFleetSweepScript`, `NpcFleetDialogListener` and `SweptFleetMemberships`, which wait on the NPC plan session.
- [x] Oversized classes: `AtlasScreen` (chart parts mode, officer board host), `CraftingBenchPanel` (material tiles), `AtlasSystemArt` (art per anomaly). `SkillTreeCanvasPlugin` input only if it reads cleanly. `SkillTreeCanvasPlugin` input left as is: the split did not read cleanly.
- [x] Inline the contest resolver strategy (`IntentResolvers` is always empty); `OfficerFleets.recordIdsIn` for the two officer-fleet scans.

## 5. Package structure

Cheap, with no save impact and few visibility changes, all approved 2026-12-25:
- [x] `ui.socket` → `ui.bench` in every module, gathering the crafting bench from `ui.market`, the core `ui` root launchers and star-charts `ui.chart` (`CraftingBenchSubmarket` moves too: update its class name in `submarkets.csv` and alias the old name, since saves store submarket plugins).
- [x] `skills.skilleffect.render` → `ui.util` (about 115 of 121 importers are UI, terrain or item code).
- [x] Core `npc.grant` → `skills.npc.grant`.
- [x] Tooltip helpers in the core `ui` root → `ui.tooltip`; codex classes from `ui.inspect` (core and skill-tree) → `ui.codex`.
- [x] rules.csv commands from skill-tree `ui.anchor`, star-charts `ui.chart` and `charts.run` → `exiledsector.rulecmd`, one `ruleCommandPackages` entry.
- [x] Skill-tree `skills` root → `skills.integration` and `skills.hullmod`; `ui.section` → `ui.cargo`; doctrine revert classes → `items.doctrine`.
- [x] `MagneticStorm` → `anomaly.magneticstorm`, `StellarFlares` → `anomaly.stellarflares`.
- [x] Tests: the paper simulator classes (core 29, skill-tree 6) → `testkit.paper`; core test `exiledsector.charts` fakes → `testkit`.

Judgement calls, all approved 2026-12-25:
- [x] Ship and fleet drawing out of `ui.decoration` into `ui.ships` (about 25 classes).
- [x] `modifiers` → `items.modifier` (`ModifierSlot` is save-stored: alias).
- [x] Combat helpers (`CombatQueries`, `TickTimer`, `Countdown`, `ExpiringStacks`, `PlayerStatus`, `Flagships`, `LiveCombat`) → `exiledsector.combat`.
- [x] The hit-blending pipeline (17 classes) → `skilleffect.damage`.
- [x] Rename `effects` (reads as a twin of `skilleffect`), e.g. `effectsource`.
- [x] Skill-tree `skills` root → `skills.allocation` and `skills.shiptree`.
- [x] Atlas officer repairs → `charts.officer`; territory classes → `charts.atlas.territory`; `ui.atlas` → `ui.atlas.tree` and `ui.officerboard`.
- [x] Loadouts spec machinery → `items.unlocked.spec`.

Leave: the harness, the skill-tree `ui` root groups (still 15-30 package-private members each), and the small packages that are real stat parts or documented helpers.

Every move: check each moved class for save storage first (XStream-stored classes need a `ChartSaveAliases`/`ItemSaveAliases` entry, as `ModifierSlot` does) and keep the two `skills` root splits (cheap and judgement) as one layout.

CLAUDE.md changes the moves need: drop the `render` rule; describe `skilleffect.damage` as framework (the hit-blending pipeline), not a ship part; add `exiledsector.combat` for combat helpers and the `effects` rename; fix the items root list (`SocketLimits` is in `custody`) and add the loadouts families; allow nested chart sub-stages; add lines for `rulecmd`, `ui.bench`, `ui.codex` and `testkit.paper`.

## 6. Dead code

- [x] No users: `HoloPanel.swapOut` (and `onSwappedOut` with its overrides), `ItemStoragePanel.setModifyHandler` (with its field and branch), `craftingBenchButtonBounds`, `craftingBenchContains`, `SocketPanelPlacement.withAdvancedSearchArea`, `FullScreenRefitButton.openScreenOnModuleTabParent`, `UiReflection.declaredFloats`, `UnlockedWeaponModifier.changesSpec`, `UnlockedLpcModifier.changesSpec`, `OnHitSkillEffect.RIFT_SERIES_DAMAGE_SHARE_PERCENT` and `RIFT_SERIES_MAX_DAMAGE` (verified).
- [x] Test-only: `OfficerSkillEffectSource.ownModuleItemModifiers`, `AtlasGenerator.factionAt` (production repeats it as `AtlasOpening.territoryOwnerOf`), `NpcNodeBudget.directionNodes`; the NPC audit helpers move into test code.

## 7. Notes

Built 2026-12-26 on `review3-combined` and adversarially reviewed in four rounds. Pods left in a closed run are lost (in the review register). Open: what happens to a chart whose boss can never be placed (kept today). Re-evaluate once the variant uplift work is finalised, when it's clear whether a boss fleet can still come back blank.

Waiting on the NPC plan session: the `skills.npc.fleet` move and anything in `skills/npc/plan`. Not bugs: the Sleeper Habitat officer cap (vanilla overfills the same way), the phasing trait condition stubs (needed for saved markets).
