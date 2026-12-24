# Consistency and abstraction review (2026-12-24)

Nine read-only review agents, one per area plus one across modules. Findings reported by more than one agent are merged; the count of agents that found each is in brackets. Items marked verified were re-checked by hand after the agents finished.

## 1. Likely bugs and behaviour gaps

- [ ] HyperNavBeaconGrant gives a wormhole anchor without `WormholeAnchorDefinitions.recordFound`, unlike every other acquisition path, so an ANCHOR_FOUND gate only opens at the next load via HeldAnchorFinds. `exiledsector-skill-tree/.../effects/HyperNavBeaconGrant.java:51` (verified)
- [ ] Per-DMod and per-count effects (`PerDModMultEffect`, `PerCountPercentEffect`, the hand-written per-fighter-bay and per-vent constants) have no `statMode`, so `NpcBonusScaling:71` and `NotableEffectScaling:77` silently skip them; every other exclusion is listed by name in `UNSCALED_EFFECTS`. Fixing it starts scaling them for NPCs: needs a decision. (verified)
- [ ] `AtlasState.get/getIfCreated` read `getPersistentData()` directly, bypassing the `SaveData` guard against reading the old sector while a save loads over the running game. Same in `AtlasDevTools:104`. `exiledsector-star-charts/.../charts/atlas/AtlasState.java:82` (verified)
- [ ] `AbyssalStormTerrainPlugin` is the only anomaly terrain without the `Guarded.run` + `FirstFailureLog` wrapper (it extends `SystemOverlayTerrain`, not `ChartAnomalyTerrain`), and re-lists fog terrain via `getTerrainCopy` four times a second. Fix in `SystemOverlayTerrain.advance`.
- [ ] `UnlockedTooltipWatcher` scans screen children every frame even with loadouts switched off. `exiledsector-loadouts/.../ui/refit/UnlockedTooltipWatcher.java:47` [2]
- [ ] `ForgeGuards` sets its fleet name by hand, skipping `ChartAnomalyFleets.named` and its `setNoFactionInName(true)`; Hypershunt and Facility guards use it. Possibly intended. `forge/ForgeGuards.java:37`
- [ ] `AtlasTreeScreen:227,231,233` pass translated text to `addPara` unescaped (latent `%` crash) and `:231` drops `StyledText` highlights via `.plain()`.
- [ ] Unlocked LPC rolled-definition names have no translation keys; the weapon ones sit in the `starCharts` catalogue instead of `loadouts`. `UnlockedLpcs.java:46`, `UnlockedWeapons.java:47`
- [ ] `ConditionalStatEffect.damageTaken()` isn't lower-is-better; `ShieldSkillEffect:155-190` patches this per constant.

## 2. Dead code

- [ ] `RefitScreenLayout` and its test: no main-code users since b48650e17. (verified)
- [ ] `ExiledSectorDomain.hullCraftingBenchCraftingItems()` has no implementer; consumed in `HullCraftingBench:92,129`. (verified) [2]
- [ ] `onGameLoad(..., savedCargoes)` parameter unused by all three domains; star charts keeps a `loadingNewGame` field only to carry `newGame` into `afterSocketCustody`.
- [ ] `SkillDataResolver.resolve` is a pass-through to core `ShipRecords.resolve`.

## 3. Domain knowledge in core

- [ ] Star Chart storage and item model in core: `ItemStore` (`starCharts()`, `carriesStarCharts`, `STAR_CHART_*`, absorb branch), `ItemData.ofStarChart/isStarChart`, `ItemDefinition.parseStarChart`, `RetiredItems`, `MaterialItemPlugin` "also works on charts", `LootAlert`. Move accessors to a star-charts `StarChartStore`; give `ItemTypeSupport` a cargo id and decoder. Keep the save field `holdsStarCharts`. [3]
- [ ] `CorruptionOutcome` holds each family's outcome list; move each into its family's support class.
- [ ] `ItemDataIntegrity` hard-codes per-family rules (`UNIQUE_SCOPES`, subroutine and doctrine slots, section implicits) that each domain's `ItemDataRules` hook exists for. `ItemDataRules.checkTierGate` default message names star charts.
- [ ] `BenchMode` holds `STAR_CHARTS`, `FORGE`, `ABYSSAL_FORGE` art and geometry; the bench's generic open action is named after wormholes throughout core (`Control.OPEN_WORMHOLE`, `wormholeOpened`, `WormholeButtonFx`, `Host.leave(wormholeMessage)`, `SkillTreeSounds.wormholeJumped()` default). Make `BenchMode` a record with `HULL_ITEMS` in core. [2]
- [ ] `ExiledSector.STRINGS_DIRECTORIES` names each domain's folder (why the rename touched core). Add `ExiledSectorDomain.stringsDirectory()`. [2]
- [ ] `RefitButtonConfig` owns the skill tree's K keybind; let `RefitButtonColumn.ButtonSpec` carry it.
- [ ] `ignoresMemoryFlagUnlocks()` relays a setting core already reads; replace with `ItemUnlock.gameStateUnlocksIgnored()` and drop the hook.
- [ ] `UnresolvedItem` keeps one field per domain, which is why `FrozenDoctrineNodes` lives in core. Needs a save migration; only worth doing with other UnresolvedItem work.
- [ ] Core UI classes used by only one domain: hyperspace cluster (`HyperspaceMode`, `Labels`, `GhostFlights`, `Route`, `Transition`), `SkillTreeNodeRingRenderer`, `StableLocationArt`, `OverReservedBanner`, `SlipstreamDecoration`, `StoragePlacement`, `ClickSwallow` (skill tree); `DecorationWarmup`, `HyperspaceClouds`, `PlanetClouds` (star charts).
- Noted, not cheap: `ShipSkillData` holds subroutine and anchor fields (save-stored).

## 4. Hook API shape

- [ ] Stack absorbers are added from domain constructors into a static list; add `stackAbsorbers()` read with `fromEveryDomain`. [2]
- [ ] Settings boilerplate: `DomainSwitch.addSettings` takes five strings every caller fills the same way; `HullItemDropSetting` and `UnlockedItemsSettings` repeat `xDropsOpen` pairs (give `LevelGateSetting` a gate); star charts writes settings inline in its domain class with raw `SettingsCreator`.
- [ ] Skill tree reloads settings two ways (`reloadSettings()` hook vs `ModSettingsListener.onReload` + manual first call in `SkillTreeSettings:46`).
- [ ] Material items localised twice: run `localiseGameText()` after the domains' `onApplicationLoad` and drop star charts' two loops.
- [ ] Item codex showing every domain's items lives in skill tree (`ItemCodex`, `ItemCodexEntry`); move to core.
- [ ] `NodeBlueprintStock` re-implements the market restock pipeline because `MarketStock` is typed to `ItemData`.
- [ ] Compat targets: `LostSectorCompat`/`NexerelinCompat` are core classes listed by `SkillTreeDomain`; `RefitFiltersCompat` is in loadouts but describes core's picker API (constants duplicated in `PickerList`, `PickerType`, `PickerFilterSettings`); add `CompatChecks.allTargets()` instead of the plugin merging lists. [3]
- [ ] Modifier-effect resolvers registered by hand per domain at different lifecycle points; add `ItemTypeSupport.modifierEffects()`.
- [ ] `ShipEffectSources` and `LootSources` combine domain and core lists two ways (`LootSources.all()` allocates per call); add `DomainContributions.followedBy`. `GrantedNodes` hand-codes `get(0)` where `firstOr` exists.
- [ ] Loadouts checks its own switch via `domainEnabledFor(ItemType.X)` (7 sites), inside content hooks already gated; use `UnlockedItemsSettings.enabled()` and drop the redundant checks. [2]

## 5. Duplicate helpers across modules

- [ ] Tooltip watcher: `DamageSplitTooltips` (core) and `UnlockedTooltipWatcher` (loadouts) are line-for-line the same loop; one core watcher with ordered dressers. [2]
- [ ] Refit picker watcher: `PickerFilters` and `UnlockedRefitWatcher` both track refit, resolve the dialog parent and scan for the same picker classes.
- [ ] Sector-memory flag read/write copied ~12 times across all modules; helper sits in `CompatTarget`. Add root `SectorMemory`; move `JanusDevice` out of `items/anchor`. [3]
- [ ] `isPointDefense` (7 copies), `hasShields` (8), `moduleFighterBays` (2) across all four modules. [2]
- [ ] Owned-variant clone to REFIT: `ShipTreeSync:337`, `NpcGrants:116`, `ModuleLinks:81`, `NpcFleetLeveller:656`; add core `OwnedVariants`.
- [ ] `KeyboardPan` (skill tree) only needs core `CanvasCamera`; Atlas screens lack WASD panning (UX call).
- [ ] `CampaignScreen.isClear` in `charts.run` has no chart imports; `ChartInfoTab:124` repeats it.
- [ ] `SkillTreeInfoTooltipRenderer` re-implements core `TitleBodyTooltip`.
- [ ] Confirm dialog built twice: `HoloPanel.openConfirm` (three variants sharing setup) and `MasterSchematicOffer:64-126`.
- [ ] Existing helpers bypassed: `WeightedPick` (`NpcSplashes.pickWeighted`, `CorruptionTier.roll`), `EnumKeys.byId` (`ItemUnlock`, `Style`, `UniqueSource`), `FleetMembers.of` (6 sites), `CombatData.getOrCreate` (6 sites), `Misc.normalizeAngle/getAngleDiff` (`Auroras`, `StormOrbit`), rarity label key built by hand 3 times (add `ItemRarity.displayName()`).
- [ ] `render/Fade` math (`unit`, `lerp`, `smooth`, ...) is used in ~148 files including loot and NPC code; move to a root `Easing`.
- [ ] Run-scoped seeds built by string concatenation at 11 sites; add `ChartRun.random(purpose[, key])`. `ChartContentGenerator:428,488,532` use `new Random(seed ^ SALT)` beside `Seeds.derived`.

## 6. Repo-wide conventions to settle (one decision each)

- [ ] Log prefix: `"[ExiledSector] "` (~160 lines), none (~80), `LOG_TAG + ": "`, and `CompatChecks.PREFIX` differ. [3]
- [ ] Config paths: `ExiledSector.configPath(...)` vs hard-coded `"data/config/exiledSector/..."` (most). [3]
- [ ] CSV problems: half the loaders discard `CsvRows` and `LOG.warn` directly or parse numbers by hand (NPC tables, `OfficerTurnTables`, `ChartNpcFocus`, `ItemCraftingCosts`, `SalvageSiteDrops`). [3]
- [ ] Throttles: hand-rolled float timers vs `TickTimer` (`AutoFlareListener`, `AutoforgeEscortsListener`, `BomberPayloadDetonation`, `SwarmLinkCensus`, `AbyssalStormTerrainPlugin`, `AnomalousDebrisTerrainPlugin`, `BreachTerrainPlugin`, chart battle plugins). [3]
- [ ] Console output: partly translated (`ConsoleArgs`, `CampaignCommand`) and partly English literals (~45 classes).
- [ ] Startup registries: seven hand-written compare-and-set loops (`CraftingMaterialFamilies`, `ItemEffects`, `ModifierSources`) vs `updateAndGet` elsewhere.
- [ ] Tutorial text uses the game catalogue while other canvas text uses the UI catalogue (`TutorialBox:50`); intended?

## 7. Per-module structure

Core skill effects
- [ ] `DealtDamage` subscribers all repeat the live-dealer, hostile, non-hulk guard; filter once in `DealtDamage`.
- [ ] Generalise `PerCountPercentEffect` into `PerCountStatEffect` with `perFighterBay`/`perFluxVent` factories (replaces 6 hand-written constants, fixes their null mode).
- [ ] Move `TargetDamageBonusListener`/`Effect` (weapon), `FragmentSwarms`/`FragmentCover` (shipsystem) and `ModuleShare`/`ModuleShares` (stationmodule, imported by the root `SkillEffect`) to the framework root.
- [ ] Drop the `description(float, HullSize)` overload (DescribeContext carries hull size); 16 constants carry the same routing override.
- [ ] Per-hull-size values joined three ways (`FlagshipPaceListener`, `LowBaseArmorBonus`, `AuraHullScale`); add `HullSizeTable.scaled/joined`.
- [ ] Max CR flat bonus hand-written 3 times under two suffixes; `StatTarget.PercentagePoints` can't take a source label.

Core UI
- [ ] Search debounce hand-written 3 times (`FilterPanel`, `CraftingBenchPanel`, `ItemStoragePanel`); add `ui.util.SettlingText`.
- [ ] `ChipFlow.Colors` unpacked by hand at 8 sites; add `ChipFlow.chip(...)`.
- [ ] Render allocations: `new RadialBand(new Vector2f)` per keystone per frame (`SkillTreeNodeRingRenderer:162`, `WormholeArt:110`), `RingBeltRenderer:23`, `SkillTreeTooltipTable.stretched()`.

Skill tree
- [ ] `skills.npc` depends back on `effects.NpcFleetLeveller` for seeds and doctrine (13 classes); extract `NpcFleetSeeds`, `NpcFleetDoctrine`, `NpcBuildQuality`.
- [ ] Anchor reward sources (`GateRewardAnchors`, `HyperNavBeaconGrant`, `AlphaSiteOmegaCache`, `DeserterBountyAnchors`) sit in `effects`; move to `items.anchor`. `GateRewardAnchors:139` hand-rolls `OneTimeLoadPass`.
- [ ] `Subroutine` and `DoctrineArchive` duplicate ~40 lines of firmware and frozen-node code; extract `FirmwareHullItem` (check an old save loads).
- [ ] `FleetShipList` and `LinkedTreesList` share a popup-list skeleton; `LinkedTreesList` builds cards by hand (no ship tooltip).
- [ ] Per-frame allocation: `IconFxKit.framePoint` new `float[]` per light, `ColorUtil.lighten/mix` per frame in anchor and doctrine cargo icons; 4-5 records per connector per frame in `SkillTreeNodeConnectorRenderer` (and `AtlasTreeView`); hovered-node tooltip recomputes ~20 inputs per frame to compare a signature.
- [ ] Bare field names: `ShipPartsDisplay` (`ship`, `state`, `layout`, `views`), `StatSheetPanelPlugin`, `SkillTreeStatPanel`, `LinkedTreesBar`.
- [ ] `SocketLimits`/`SocketPeers` in `items.custody`, CLAUDE.md puts socket limits in the items root (fix code or doc).
- [ ] Stand-in member caching duplicated in `ModuleTrees:170,258`.

Star charts
- [ ] Multi-class anomalies in the anomaly root: dense nebula (4 classes), `MagneticStorm` (rest in `magneticstorm/`), `StellarFlares` + `FlareLuck` (rest in `stellarflares/`).
- [ ] Anomaly tuning read three ways (records, `*_KEY` strings, static accessor class); standardise on `<Anomaly>Tuning` records with `of(ChartGenContext)`, add `ChartGenContext.anomalyMult(ChartModifier)`.
- [ ] `ChartIds` holds ~20 keys used by one class each; `ChartFleetLedger` splits its keys between itself and `ChartIds`.
- [ ] Officer board repairs live in `charts.atlas`; repair sequence written twice (`AtlasTerritoryPlacer:56`, `OfficerTurns:99`).
- [ ] `addPara` escaping done three ways (`ChartRunIntel`, `PhaseDisplacementIntel`, `ChartObjectiveIntel.safe`); use `VanillaText.plainPara`.
- [ ] `StarCharts.absorbCharts` is storage logic in the root, guard duplicated in `ChartStorageTransfer`.
- [ ] `ExiledSectorDisableChartOptions` is the only rule command outside `ui.chart`, forcing an extra `ruleCommandPackages` entry.
- [ ] `AnomalyContentSite.addEntity` lacks the `String... tags` that `addTerrain` has; all 5 callers tag on the next line.
- [ ] `dialogFor` checks `run.holds(target)` in two anomalies, not the other four.
- [ ] `SleeperHabitat` bypasses `RunParticipant.intelLine()`; `SleeperPods`/`RelayStates` bypass `StateFields`.
- [ ] Black hole tuning keys sit in `breach/BreachLines`.
- [ ] Bare field names: `AtlasState state` (6 classes), `AtlasTreeData data`, `DrawnWreck width/height`.

Loadouts
- [ ] `UnlockedWeaponCombatLine` repeats add-magnitude-then-ensure-listener 4 times.
