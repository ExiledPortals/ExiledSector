# Abstraction opportunities (scan of 2026-11-27)

A read-only scan of every module, the tests and `tools/editor`, split across eight agents and merged here. Each agent read every copy it cites. Counts and line numbers are from `parallel-work` at b57ed7e5d and will drift.

Path prefixes: `core/`, `tree/`, `charts/`, `hull/`, `mod/` mean `exiledsector-<module>/src/main/java/exiledsector/`; `SE/` means `core/skills/skilleffect/`; `editor/` means `tools/editor/src/`.

Ranking weighs copies removed, drift or data-loss risk removed, and whether the result reads better. Tiers: 1 = do first, 2 = worth doing, 3 = only alongside nearby work.

## Things the scan turned up that look like latent bugs

These came out of the abstraction work. They're agent-reported and not yet confirmed.

- Editor decorations silently drop unknown fields on save (`editor/pages/tree/model/decorations.ts`: every kind has a hand parse/serialize; `parseDecorations` refuses only unknown kinds). Nodes and types refuse unknown fields; decorations don't. See A1. Fixed by A1.
- Nested skill-type records (effect entries, hull-size effects, item cost) have no unknown-field guard either (`editor/pages/tree/model/fieldSchema.ts:72-101`, `serialization.ts:71-74`). See A2. Fixed by A2.
- `charts/anomaly/debris/DebrisTuning.java:23-33` `count` lacks the `Math.max(0, ...)` clamp every other tuning reader has. Fixed by F1 (`ChartGenContext.anomalyCount`).
- `charts/anomaly/breach/BreachTerrainPlugin.java:186-199` logs with plain `LOG.error` every frame on a persistent fault; `StormFrontTerrainPlugin.advanceLive` (`:199-205`) has no guard at all. Fixed by B5: `ChartAnomalyTerrain.advance` runs through `Guarded` and logs the first failure per terrain class.
- `hull/ui/socket/HullPatternPanel` lacks the `onScrollInside` tooltip hide the other HoloPanels have, so its tooltip may linger on scroll. Fixed by E1.
- `charts/generation/AppliedEffectCodec` calls `Float.parseFloat` unguarded; `ChartRun.atlasTreeLines` catches it at the call site instead. Fixed: `decode` skips an entry whose value does not parse, and the call-site catch is gone.
- Most core CSV tables never call `csv.report(LOG)`, so their row problems are collected and dropped (C1). Fixed by B3: every `CsvTable` reports.
- `tree/skills/npc/NpcFocus.java:93-117` splits on a literal `":"` and a nullable `Float`, while its siblings use `CsvRows.WEIGHT_SEPARATOR` and NaN (C2). Fixed by B1.
- `charts/run/cleanup/ChartRunCloser` calls `AtlasProgress.closed` and `PhaseLock.runClosing` outside its isolated `STEPS` list, so a throw there aborts the close. Fixed by F3.

## A. Editor (data-loss guards)

### A1. Decoration kinds as field lists (tier 1, done)
Done 2026-11-28: each kind spec in `decorations.ts` carries `fields`, with shared `LEADING_FIELDS`, `TAGS_FIELD` and `orbitFields`; parse, serialize and the unknown-field refusal derive from them. Tests in `roundTrip.test.ts`.

`editor/pages/tree/model/decorations.ts`: STAR:280, IMAGE:314, RING_BELT:359, THREAT_UNIT:399, SERPENT:425, SHROUDED_MAW:457, HYPERSHUNT:480, orbit helpers 248-262. Each field is named three times (interface, parse, serialize); the `noAurora` commit had to touch all three. Give each `DecorationKindSpec` a `fields: readonly DecorationField[]` (`{ key, read(json), keep?(value, decoration) }`), derive parse, serialize and an unknown-field refusal from it, and share `ORBIT_FIELDS`. Mirrors `JsonField`/`writeFields` in `fieldSchema.ts`. `roundTrip.test.ts` guards field order.

### A2. Nested type records through JsonField (tier 1, done)
Done 2026-11-28: `JsonField.nested` (`listOf`/`recordOf`) in `fieldSchema.ts` with `EFFECT_ENTRY_FIELDS`, `HULL_SIZE_EFFECT_FIELDS`, `ITEM_COST_FIELDS` and `INTEGRATED_EFFECTS_FIELDS`; `treeFileObject` writes through `TREE_FILE_FIELDS`. Unlock conditions stay hand-written.

`fieldSchema.ts` `serializeEffects`:72, `serializeHullSizeEffects`:76, the `itemCost` write :101, `serializeUnlockConditions`:52. Add `EFFECT_ENTRY_FIELDS`, `HULL_SIZE_EFFECT_FIELDS`, `ITEM_COST_FIELDS` and an `each`/`nested` option on `JsonField` so `writeFields` and `refuseUnknownFields` recurse. Unlock conditions are polymorphic; keep them hand-written if a table reads worse. Also `serialization.ts` lists tree-file top-level keys twice (`TREE_FILE_FIELDS`:33 and `treeFileObject`:154).

### A3. Items CSV record helpers (tier 3)
`editor/pages/items/model/anchors.ts:69`, `doctrines.ts:65`, `modifiers.ts:154` are identical apart from the column list; `phasedTraits.ts` names each field three times and re-implements `splitList`. Add `parseCsvRecords`/`serializeCsvRecords` to `shared/csv.ts`. Server-side, `server/dataFiles.ts:92-145` could become a `CSV_RESOURCES` table.

## B. Cross-module helpers (found by several agents)

### B1. One tag:weight list parser (tier 1, done)
Done 2026-11-28: `CsvRows.weightedEntries` and `WeightedEntry` in core `data/CsvRows`; NpcRoles, NpcFocus (with `isFocusTag`), NpcNodeTags and ChartNpcFocus use it. "tag:NaN", "tag:", "tag::" and "tag:1:" are now rejected.

`tree/skills/npc/NpcRoles.java:78,97`, `NpcFocus.java:93` (own `weight()` at :110), `NpcNodeTags.java:128`, `charts/charts/effect/ChartNpcFocus.java:72,119`. All loop `CsvRows.entries`, split, trim, parse-or-NaN, warn. `core/data/CsvRows.weights` exists but records problems and fixes validation, so it doesn't fit. Add `record WeightedEntry(key, weight, text)` and `CsvRows.weightedEntries(String, float bareWeight)`; `weights` delegates to it; callers keep their own filter and warning text. NpcRoles and NpcFocus also share the known-tag test `ThemeTags.allows(tag, SHIP) || NpcNodeTags.isNpcTag(tag)`, which can become one `NpcFocus.isFocusTag`.

### B2. Enum id lookups through EnumKeys (tier 1, done)
Done 2026-11-28: `EnumKeys.byId` and `EnumKeys.keys` in core `data/EnumKeys`; the listed enums use them.

About 25 hand loops over `values()`: core `ForgeOperation:83`, `InfusedCraft:71`, `ItemKind:38,48`, `ItemType:22`, `ModifierScope:32`, `ModifierSlot:28`, `LootCurve:26`, `ThemeTagScope:17`, `DecorationKind:22`, `CraftingInhibitor:48`, `Nanoswarm:194`, `ItemCodec:287`, `RefitSchematic:41` (exactly `EnumKeys.parse`); hull `ShipSection:35`; tree `DoctrineBehaviour:16`, `SubroutineKind:88`, `DoctrineInfestation:22`, `RadiusSize:25`, `NpcRoleFact:31`, `NpcLevelCategory:36`, `NodeGates:37`; charts `RewardKind:30`, `RewardGroup:67`, `CraftingTier:24`, `HullFeature:30`, `ScarDetector:73`, `IntentKind:20`. About nine `id()` methods return `name().toLowerCase(Locale.ROOT)`, which is `EnumKeys.key`. Add `EnumKeys.byId(E[] values, Function<E,String> idOf, String id)` and `EnumKeys.keys(Class)` for warning lists. `EnumKeys.parse` is case-insensitive and trims, so use `byId` with `EnumKeys::key` where exact matching matters.

### B3. CsvTable<T> for the static table holders (tier 1, done)
Done 2026-11-28: core `data/CsvTable`, used by about 50 tables in core, hull, tree and charts. Left on their own holders: ItemDefinitions, ItemModifiers, SalvageSiteDrops, WormholeAnchorDefinitions, NodeReplacements, ModspecCaches, the StarChart tables and OfficerTurnTables. The `CsvRows.colour` cell helper isn't done.

About 35 classes, each with PATH, LOG, a holder, `load()` via `ModCsv.load`, `register(rows)` via `forEachIdRow`, and `clear()`. For example core `ItemCraftingCosts:18`, `BattleLootRates:26`, `ThemeTags:32`, `ItemImplicits:34`; tree `NpcRoles:28`, `NpcLevelCaps:43`, `ModspecCaches:47`, `DoctrineArchives:65`; charts `ChartLoot:38`, `ScarTable:27`, `OfficerRewardTable:27`. Core/tree use `AtomicReference`, charts uses `volatile`, and most core tables never `report`. Generalise `core/data/IdAliases` into `CsvTable<T>(path, idColumn, log, empty, parser)` with `load`, `register` (returning problems, as the tests expect), `get`, `clear`, always reporting. Classes keep one-line static delegates. ItemDefinitions, ItemModifiers and SalvageSiteDrops (multi-part merges) stay as they are. Also charts loaders that bypass `forEachIdRow` (`ChartColonyItems:49`, `ChartDropRules:62`, `ChartFactions`, `ChartPois`, `ChartBlockedAbilities:28`, `ChartNpcFocus:45`) and hex-colour cells (`AtlasData:250`, `Engrams:95`) for a `CsvRows.colour`.

### B4. ItemDataIntegrity id-row and chance checks (tier 2)
"The row has no id" / "id X is already used on line N": core `ItemDataIntegrity:148,300`, tree `WormholeAnchorDataRules:54`, `SubroutineDataRules:264`, charts `Engrams:146`. Drop-chance checks: `WormholeAnchorDataRules:83`, `SubroutineDataRules:214` (twice), `DoctrineArchives:186`. Guaranteed flag: `WormholeAnchorDefinitions:151`, `DoctrineArchives:188`. Add `ItemDataIntegrity.forEachIdRow(rows, file, idColumn, check)`, `checkChance(...)` on `CsvRows.isValidChance`, and `CsvRows.isValidFlag`. Message wording is asserted in tests and must stay exact.

### B5. Guarded steps and first-failure logging (tier 2)
`charts/charts/content/ChartContentGenerator.java` Build has 11 try/catch blocks funnelling into `report` (:140-655); `ChartLoadSweep:227` has a private `runSafely`; 56 `catch (RuntimeException | LinkageError e)` sites in charts, 66 repo-wide. Add `core` `Guarded.run(FirstFailureLog, what, Runnable)` and `Guarded.get(..., Supplier<T>, T fallback)`, next to `FirstFailureLog`. Use it for `ChartAnomalyTerrain.advance` so every terrain gets the same per-frame containment (fixes the Breach/StormFront issues above). The UI injection points (`core/ui/cargo/CargoCraftingBenchButton:28`, `core/ui/refit/RefitButtonColumn:44`, `tree/ui/refit/SkillTreeChipClickTarget:24`, `PhantomHullModRefitHider:29`) share a different fail-once-and-disable shape; an `InjectionGuard` instance per injector, plus `UiReflection.childPanelsWithPlugin(parent, pluginType)` for the four child-panel lookups. Keep each `resetForTests`. Don't convert catches that do more than log.
Done 2026-11-28 (the `Guarded` half): core `compat/Guarded.run/get` taking a `FailureReport`; used by ChartContentGenerator's Build, ChartLoadSweep's steps and `ChartAnomalyTerrain.advance`. `ChartAnomalies.askSafely` keeps its own catch: it is already the one helper for its hooks, and going through `Guarded` would not shorten it.

### B6. Combat timers and the in-combat guard (tier 2)
Countdowns written by hand beside `SE/Taper`: `FlareBaysListener:59`, `FluxShuntCouplingListener:51`, `KindredShuntListener:54`, `TemporalExhaustListener:63`, `SolarisOverdriveListener:54,63`, `HullLossLungeListener:52,73`, `RiseFromTheAshesListener:95`, `ArcStrikeSpeedListener:53`. Intervals beside `SE/TickTimer` (19 users, all in core): `AutoforgeEscortsListener:61,168`, `SwarmLinkCensus:51`, `PlayerFleetConditionScript:35`, `LionsGazeDrones:165`, and in charts `AnomalousDebrisTerrainPlugin:123`, `ExcavationBattlePlugin:58`, `ChartBattlePlugin:67`, `ChartMisfirePlugin:85`, `ChartRunScript:72`, `ScarCombatPlugin:86`, `ChartInfoTab:143`. System-activation edge with a private `systemActive` in `FluxShuntCouplingListener:118`, `TemporalExhaustListener:75`, `SolarisOverdriveListener:72`, `PhaseEntangledWingsListener:150` (`CombatGate.SYSTEM_ACTIVE` already holds the predicate). Proposal: use `Taper` (or generalise it to `Countdown`), move `TickTimer` to the core root, add `SystemActivation.justActivated(ship)`. Keep the Bomber carry-over (`BomberPayloadDetonation:127`) and any deliberately randomised `IntervalUtil`.
The "in combat?" guard is written 9 times (`CombatGlow:142`, `AuraField:53`, `DealtHullDamage:25`, `EmpOnlyHits:61`, `SwarmLinkCensus:30`, `EmpDealtHardFluxVentListener:41`, `ShipDestructionWatch:40`, `SeraphHuntingListener:106`, tree `SkillTreeCodexListener:77`) and the null-safe clock 6 times (`ArcWeapons:156`, `AccretionListener:24`, `HardlightMarking:59`, `MixedHitBlender:299`, `FamiliarFoeListener:66`, `EmpOnlyHits:181`). Add `exiledsector.LiveCombat.engineOrNull()` / `elapsedSeconds()`, mirroring `PlayerFleet.orNull()`. Related: `PlayerFleet.gapTo(entity)` for the five player-to-entity edge distances (`BreachTerrainPlugin:209`, `AnomalousDebrisTerrainPlugin:129`, `ChartRelays:76`, `ConvoyScript:156`, `PhaseGateEntityPlugin:227`); some subtract one radius, some two.

### B7. Saved-string codecs (tier 2)
Six charts classes each define separators and hand-roll map/list encode/decode: `ChartRun:21`, `AtlasRunNode:14`, `AtlasOfficer:23` (seed/flag/counts/pairs helpers), `ScarMemory:93,117`, `ChartEnemyShipEffects:37`, `ChartNpcFocus:113`. Add `core/data/TextCodec` (`joinIds`, `splitIds`, `encodeMap`, `decodeMap`, `decodeIntMap`, `decodeFloatMap` that skips malformed entries); each class keeps its separators. Output must stay byte-identical (keep LinkedHashMap/TreeMap order); ScarMemory needs split-at-last. Alongside: `LastDecoded<T>` for the three hand-written last-input caches (`ScarMemory:106` and its fleetScars, `ChartEnemyShipEffects:100`). Done 2026-11-28: core `data/TextCodec` (`encodeMap`, `forEachEntry` with first- or last-separator keys) used by ChartRun anomaly states, AtlasRunNode data, AtlasOfficer scars and D-mod origins, ScarMemory and ChartNpcFocus; core `data/LastDecoded` for the three caches. Literal saved-string tests in `ChartRunTest`, `AtlasRunNodeTest`, `AtlasOfficerTest`, `ScarMemoryTest`, `ChartNpcFocusTest`. Not shared, since each has its own rules: the id lists (ChartRun drops bad ids and stores none as null, AtlasRunNode drops blanks and repeats on read, AtlasOfficer keeps empty entries) and joining is already `String.join`; AtlasOfficer decodes scars and D-mod origins strictly (a bad entry drops the officer) so it keeps its own loops; ChartEnemyShipEffects writes a tagged list rather than a map; per-number decoders stay with their callers, whose rules differ (ScarMemory trims, sums repeats and falls back to 0; ChartNpcFocus uses `CsvRows.numberOrNaN`).
The two modifier-line types (`ChartGenContext.AppliedEffect` and `AtlasEffects.Line`) duplicate summing, codec and splitting, and every tree consumer handles a chart list and an atlas list side by side (`AtlasTreeEffectGroups:39`, `AtlasTree:40`, `AtlasTreeData` parseEffects, `AtlasTreeEffectsPanel:220`). A generic `ModifierLine<M>`/`ModifierTotals<M>` removes that; a plain `TreeEffects{chart, atlas}` pair is the cheaper middle ground if enum generics read worse. Done 2026-11-28 as the pair: `charts/tree/AtlasTreeEffects(chartLines, atlasLines)` with `summedOver`, used by `AtlasTreeEffectGroups.Group`, `AtlasTree.summedLines`, `AtlasTreeData.parseEffects` and `AtlasTreeEffectsPanel`. Not `ModifierLine<M>`: `AppliedEffect` appears in about 99 files, most of them anomalies, so a generic would rename it everywhere for a duplication that only the tree consumers have. The two codecs stay apart: `AppliedEffectCodec` lets a bad number throw for its caller to catch, while `AtlasEffects.decode` drops it and writes in modifier order.

### B8. Modifier effect-name sets (tier 2)
19 inline `lines().stream().map(ModifierLine::effectName).collect(toSet())` and overlap checks: core `ForgeInfusions:64`, `ItemCrafting:505,507`, `AffixLayout:126,188`; charts `BiomeCraft:167`, `Engram:130,140,146,184,200` (has a private helper), `GrantedModifiers:56,61,91`, `WarpedModifiers:39,41,77,85`. Add `Modifier.effectNames()`, `RolledModifier.effectNames()` and `sharesEffectWith(Set<String>)`.

### B9. Small existing-helper bypasses (tier 3)
- Stat on/off toggles beside `StatMods`/`ScaledBonus.Tracker`: `BeamGlareListener:41`, `HyperEngineListener:38`, `PhaseVoidUpkeepListener:80`, `InertialSuperchargerListener:43`, `MothershipUplink:27`, `CrewLossHullDamageListener:60`, `ShipSystemSkillEffect:56`, charts `ChartRunEffects:64`, `TraitEffect:114`.
- Sprite loading beside `SpriteCache`: `BreachTerrainPlugin:472`, `BreachCorePlugin:80`, `AnomalousDebrisTerrainPlugin:221`, `StormOverlay:149` (maybe a `SpriteCache.sprite(category, key)` overload).
- `ColorUtil.lighten` re-derived: `NodeBeams:75`, `HoloBeams:66`, `ResearchStationView:276`, `AtlasSystemPreview:498`, `AtlasTerritoryBorders:274`, `DoctrineIconFx:728`. Raw `glColor4f` unpacking: `HyperspaceClouds:377`, `NodeRadiusRingRenderer:120` (also a hand `glBlendFunc` inside a GlScope at :97), `PhaseArcs:96`, `AtlasTerritoryBorders:178`, `AtlasDebrisField:119`; add `GLDraw.color(Color, alpha)`.
- `VanillaText.escapeFormat` re-implemented in `ChartObjectiveIntel:93`; `RandomRounding.round` in `ChartDrops:174` and `ConvoyRules:53` (keep RNG draw order).
- LunaSettings read directly in `RuthlessSectorCompat:49` and `UnknownSkiesCompat:96` instead of `ModSettings.otherModBooleanOr/StringOr` (ModSettings doesn't catch LinkageError yet).
- `LootDelivery.announceSalvaged` re-implemented in `CraftingLootSource:50`; `ApiMember` bypassed in `tree/compat/MagicLibCompat:22`; 52 hardcoded `"data/config/exiledSector/"` paths against 26 `ExiledSector.configPath` calls.
- Percent settings clamped by hand: `NpcTreeConfig:49,62`, `ModuleShareSetting:17,36`, `DiminishingReturns:33`; add `ModSettings.percentOr`.
- `CombatQueries.anyShipWithin` for five `anyNear(shipGrid, ..., instanceof ShipAPI ...)` copies; `ExpiringStacks` re-done in `BorrowedGraceListener`; `ArmorCells.scale` for `FighterSkillEffect:537` and `AffinityStrikecraft:91`.

### B10. Easing, clamps and decorative hashes (tier 3)
77 inline `Math.max(0f, Math.min(1f, x))`, about 6 private clamps, 9 private lerps, several smoothsteps that equal `Fade.smooth`/`Fade.window`, and 16 `MIN + random.nextFloat() * (MAX - MIN)` in core ui. Add `Fade.unit`, `Fade.lerp`, `Fade.easeOut` (Fade lives in `SE/render`; a `ui/util/Ease` home would read better). The same int hash is copied in `ShroudedMawRenderer:232`, `tree/ui/infestation/InfestationHash:10` and `charts/ui/atlas/StormWeather:88`, and `CargoIconFx.hash` (a splitmix variant) is imported by unrelated classes in three modules. Move both variants to `exiledsector.Seeds` unchanged so no pattern reshuffles.

## C. Skill effects

### C1. FleetWideEffects as a FleetStat table (tier 1, done)
Done 2026-11-28: `SE/logistics/FleetStat` (ten rows, `applyAll`/`clearAll`), tested by `FleetStatTest`. Move-slow supply and half-fueled fuel stay in `FleetWideEffects.applyPlayerFleetConditions`.

`SE/logistics/FleetWideEffects.java`: about 11 setters of one shape (`:128, 148, 177, 207, 386, 408, 449` fleet-level, `:231, 268, 362` member-level), nine public `applyX` wrappers only tests call, and the hand-kept parallel `applyFleetSyncEffects`:87 / `clearFleetSyncEffects`:101. An enum `FleetStat` (mod key, source text, stat accessor, flat/percent setter via `StatMods`, value function, `apply`/`clear`) makes forgetting the clear side impossible. Sign rules and the terrain penalty's `MutableStat`/`percent / 100` need checking per entry; the tests would need rewriting.

### C2. One dealt-damage router (tier 2)
`SE/DealtHullDamage:15`, `SE/flux/EmpDealtHardFluxVentListener:36` (DealtEmpRouter), `SE/special/SeraphHuntingListener:86` (DealtDamageRouter with drone aliasing). Same in-combat guard, `ensureEngineListener`, IdentityHashMap and forwarding; only the hull/EMP filter differs. Merge into `DealtDamage.register(dealer, receiver)` plus `alias(drone, firingShip)`. Decide whether drone damage should count for every receiver (today only Seraph's).

### C3. Hit listener bases (tier 2)
Eight `onHit { HitMix.resolve(...) }` resolvers (`StrikecraftEmpListener:21`, `BeamEmpListener:22`, `DamageConversionListener:39`, `EmpConversionListener:33`, `HighExplosiveConversionListener:40`, `DamageTypeListener:34`, `EmpDamageListener:24`, charts `ChartEnemyDamageListener:53`) could extend a `HitMixListener`. Ten listeners implement `DamageDealtModifier` and always return null instead of extending `HitSideEffectListener` (`BallisticPierce`, `ConcussionShell`, `FlakBurst`, `Injunction`, `KillFluxVent`, `MissileSnare`, `ProjectileEcho`, `Refraction`, `Furor`, `HelplessKillFrenzy`).

### C4. Framework classes in the wrong package (tier 3)
`scar/DamageTakenReductionListener` is generic framework; move it to the root beside `DamagePercentListener` and let `shield/AutomatedShieldDamageListener:23` extend it. Shared flux operations sit as statics on unrelated listeners (`EmpHardFluxVentListener.ventHardFlux`, `FluxShuntCouplingListener.share/ventSoftFlux`, `PhaseEntryFluxShedListener.softenHardFlux`, `BeamHardFluxListener.convertToHardFlux`); a root `FluxMoves` would read better. `PerDModPercentEffect` and `special/PerShroudedPercentEffect` differ only in the count.

### C5. Small combat helpers (tier 3)
`CombatData.getOrCreate(ShipAPI, key, type, creator)` for five custom-data get-or-create copies (`AccretionStacks:14`, `MissilePrefabrication:47`, `MissileReloader:42`, `AllyProximity:23`, `SkillTreeHullMod:292`). `PlayerStatus.showIfPlayer(ship, debuff, shownValue, text)` for five "shown value" invalidation blocks (`HullfoamListener:56`, `FluxBoosterListener:74`, `FluxOverdriveListener:46`, `UnstableShieldsListener:101`, `ArmorEnergizerListener:98`).

## D. Core

### D1. Null-object ItemTypeSupport (tier 2)
`core/items/ItemTypes.java:29-117` has 12 methods of the shape `support == null ? <default> : support.x()`, restating every interface default, and callers repeat it (`Item:77,131`, `ItemData:42`, `ItemPlugin:49`, `ItemUnlock:57,92`, `AffixLayout:51,56`, `ItemCrafting:365`). An `UnregisteredItemType` that overrides only `available`, `create`/`convert` and `takesCraftingItem` lets `supportOf` never return null and says in one place what a switched-off domain means for an item type. Keep `of()` for `ItemDefinitions.support()`.

### D2. NodeRequirements tags beside their tests (tier 2)
`core/skills/tags/NodeRequirements.java:17-24` lists the tags and `:59-91` switches on the same literals. Two enums (`ShipRequirement`, `HullRequirement`) holding tag plus predicate. `campaign_only`/`player_only` must stay explicitly never-met (`NodeRequirementsTest:195`).

### D3. Smaller core items (tier 3)
- `DecorationLoader.java:82-160`: seven parsers each read id/x/y/tags with 29 float casts; a `Placement` record and `TreeJson.floatOf/floatOr`, optionally parsers on `DecorationKind`.
- `MaterialItems.java:29-84` walks the same three sources in `ids`, `tier`, `color`; one private `entry(itemId)`.
- `ItemNames.NameWords.parse` for the copy in `charts/items/name/StarChartNames:32`.
- `SocketLossListener:18` re-derives player losses that `PlayerEngagement.playerLossIds()` already computes.
- `ItemDefinition.java:48-101`: five telescoping constructors and four withers restating 17 components; group late fields into an `Extras` record.
- `CargoIconLook.java:5-27`: 13 positional components, nine booleans; an `EnumSet<Trait>`.
- `ShipHullSizes.rank(HullSize)` for `ExcavationRules:96`, `StormRules:45`, `ValueScaling:62`.

## E. UI

### E1. HoloPanel tooltip and scroll plumbing (tier 1, done)
Done 2026-11-28: `ItemHoverTooltip.hideIfShowing`, HoloPanel's default `onScrollInside`/`advanceOpen` and `attach(SocketPanelPlacement)`, and core `ui/util/ScrollMemory`. The `tooltipTile` helper and the `IconTileCell.Hooks` fold aren't done.

`queue(() -> { if (hoverTooltip.isShowing(key)) hoverTooltip.hide(); })` in eight panels across four modules (`CraftingBenchPanel:1218,1346`, `ItemStoragePanel:1128`, hull `HullPatternPanel:435`, `HullUpgradePanel:418`, charts `AtlasAnomalyPanel:167`, `StarChartStoragePanel:358`, tree `ItemIconStrip:80`): add `ItemHoverTooltip.hideIfShowing(key)`. Make the `onScrollInside` hide and `advanceOpen` refresh the HoloPanel defaults (fixes HullPatternPanel). Add `attach(SocketPanelPlacement)` for four copies, and `ScrollMemory.offsetOf/restore` for six scroll save/restore clamps (`AdvancedSearchPane:215,228`, `CraftingBenchPanel:1180`, `ItemStoragePanel:949,968`, `HullPatternPanel:295,355,383`, `HullUpgradePanel:248,262`). A HoloPanel `tooltipTile(key, show, click)` helper would also cover the hull-panel "queue show, queue hide, queue click" hooks, and `IconTileCell.Hooks` could fold into `TileInput.Handler`.

### E2. ChromeTile base for socket tiles (tier 2)
`ItemCell:103`, `IconTileCell:53`, `CraftingBenchTile:84`, `BenchTrayRow:39`, `BenchTrayList` MaterialIconHover, `SectionTile:48`, hull `PatternShipCell:52`: each stores a position, forwards input to `TileInput`, and null-checks before `TileChrome.draw`. `CraftingBenchTile` and `BenchTrayRow` share the `lit ? on : hovered ? HOVER : available ? IDLE : DULL` chain; `SectionTile:131` re-declares `TileChrome.BACKGROUND`. An abstract `ChromeTile` with `frame()` and `renderContent(alpha)`, plus `TileChrome.frameFor(...)`. ItemCell and PatternShipCell need a hook between chrome and content.

### E3. Atlas search and tooltips (tier 1 for search, search done)
Done 2026-11-28: `charts/ui/atlas/TermSearch<K>` replaces AtlasSearch; AtlasTreeSearch extends it. The tier 3 tooltip part is open.

`charts/ui/atlas/AtlasSearch.java` and `AtlasTreeSearch.java` are the same stateful class keyed on `AtlasCell` versus a node id (query, alpha, cycling `nextMatch`, `refreshMatches`); only the tree's anomaly focus differs. One `TermSearch<K>` with an optional `focus(Predicate<K>)`. Leave tree `NodeSearch` out (lazy matching). Tier 3: a `TitleBodyTooltip` for the three cached title/body tooltips in `AtlasScreen:1030` and `AtlasTreeScreen:499` (and `ChartInfoWindow:243`).

### E4. Skill-tree dialogs and confirmations (tier 2)
`tree/ui/SchematicDialog`, `SkillTreeTemplateNameDialog` and `SkillTreeTemplateListOverlay:51-110` repeat the open flag, backdrop, centred `Look.MODAL` frame, blocking contract and button-pair layout; a `ModalDialogFrame` used by composition, sized by parameter. Tier 3: `DeleteConfirmation` and `node/ReleaseConfirmation` are the same arm-then-confirm timer (`ArmedConfirmation<K>`); `ItemGrid:47` and `SectionedTileGrid:131` share row layout and corner badges.

## F. Star Charts

### F1. Anomaly framework (tier 1-2)
- Timed strike plugins: `anomaly/breach/BreachLightningPlugin:22`, `effect/ChartArcStrikePlugin:19`, `anomaly/stormfront/StormBattlePlugin:19` share constants, the campaign-battle gate, the advance/interval/failure loop and near-identical `canBeStruck` filters (afterimages, modules, phased). A `TimedStrikePlugin` base, or at least an `ArcStrikes.strikable/spawnArc` helper. Keep per-plugin owner rules and Storm's weighted pick. Tier 1. Done 2026-11-28: `charts/effect/TimedStrikePlugin`.
- Tuning readers: about 9 classes with private `count`/`flag`/`percent` around `context.anomalyPercent(...)` and 8 ad hoc `> 0f` flags. Add `anomalyOn`/`anomalyCount` and `ChartModifier` overloads to `ChartGenContext:446`. Fixes the Debris clamp drift. Tier 1. Done 2026-11-28: `ChartGenContext.anomalyOn`/`anomalyCount`.
- GuardedStation owning its anomaly id and guard factory: removes ShipyardGuards/ComplexGuards (identical but for lineup and salt), three `liveRunFor` copies, the per-constant `musterGuards` in ForgeSite and the key-only dialog subclasses. Tier 2. Done 2026-11-28: `charts/anomaly/GuardedStation` holds the anomaly id and a `VanillaDefenders.Factory` (`musterGuards`, `liveRun`, `textKey`); `CoredLineup.guards(nameKey)` builds the RAT lineups' factory, so the lineups moved onto AbyssalShipyard and AbyssalResearchComplex; `GuardedSiteDialog` takes the station and reads its description and guarded keys from it.
- Settling Dust is hard-coded into three `ChartAnomalies` hooks (`:253, 301, 310`) because it spans anomalies; a `RunWideRule` list iterated beside `inRun(...)`. Its `storedStacks` re-implements `AnomalyState.integer`. Tier 2. Done 2026-11-28: `charts/anomaly/RunWideRule`, iterated through `ChartAnomalies.RUN_WIDE_RULES` (holding `SettlingDust.RULE`); `storedStacks` reads through `AnomalyState.integer`.
- Terrain bases: `SystemOverlayTerrain` for `AbyssalStormTerrainPlugin` and `layout/abyss/AbyssalDarknessTerrainPlugin` (keep the ABOVE layer and blend for foiler mods); `CircularAnomalyTerrain` for the containsPoint/render range/effect radius boilerplate and a shared description line. Tier 3. Done 2026-11-28: `charts/layout/SystemOverlayTerrain` (ABOVE layer, player-in-system gates, `coverViewport` with normal blend) and `charts/anomaly/CircularAnomalyTerrain` (containsPoint and render range), with `ChartAnomalyTerrain.descriptionPara`; the effect radii stay on Breach and Event Horizon, since Anomalous Debris reports none and a shared one would give it an effect radius.
- Tier 3: `AnomalyState.listHas/addToList` (`ForgeStates:49`, `ExcavationStates:61`); `AnomalyDialog.showLootThen` (four copies incl. `ChartRaid:553`); a fleet-by-tag lookup. Done 2026-11-28: `AnomalyState.list/listHas/addToList`, `AnomalyDialog.showLootThen` (static for ChartRaid, which is not an AnomalyDialog) and `content/ChartAnomalyFleets.aliveWithTag`, used by LaunchingStation and BreachIncursion.

### F2. Officers (tier 1-2)
- `atlas/TerritoryContext` and `officer/turn/TurnSetup` carry the same five reward-roll fields with telescoping constructors and the same null-defaulting, copied field by field in `OfficerTurns:111`. One `OfficerRolls` record. A sixth roll kind becomes one edit instead of about ten. Not persisted. Tier 1. Done 2026-11-28: `charts/officer/OfficerRolls`.
- `OfficerScavenging:30`, `OfficerStartingItems:39`, `OfficerTrophyRefits:34` build the same `RewardContext` and the same guard; `RewardContext.forOfficer(sector, officer, adjust)`, and move `tierFor` off OfficerStartingItems. Tier 2. Done 2026-11-28: `charts/officer/reward/RewardContext.forOfficer` and `OfficerRanks.rewardTier`; the three try/catch guards stay, since their log lines and fallbacks differ and `Guarded` belongs to the anomaly work.

### F3. Chart content and run (tier 2)
- `ChartFleetMarks` should own every chart-fleet memory key: `ChartTiers:164` reads TIER/STRENGTH_BONUS/BOSS raw beside `ChartFleetMarks.tierOf`; raw reads in `ChartContentGenerator:276-299`, `ChartFleetLedger` (about ten sites), `SettlingDustFleets:38`, `ChartAnomalyFleets:111`, `Pickets:160`. Optional: a core null-safe `Memories.of(entity)` for about 29 `x == null ? null : x.getMemoryWithoutUpdate()` copies. Done 2026-11-28: `content/ChartFleetMarks` reads and writes the tier, seed, run membership, boss and strength marks (`markRunFleet`, `inRun`, `tierOrNull`, `seedOf`, `markBoss`, `hasBossMark`); the start, paid and spent keys stay with their owner `loot/ChartFleetLedger` (`forgetStart`, `recordedOwnStart`, `raiseStart`, `absorb`), which SettlingDustFleets, ChartAnomalyFleets and Pickets now call. The key constants stay in `ChartIds`, where tests read them. `Memories.of` skipped: it touches every module for a one-line saving.
- Seven phased-trait condition classes (`phasing/trait/AbyssalBloom` and six others) differ only in a constant effect list. One `PhasedTraitCondition` looking up effects by condition id; the seven classes stay as empty stubs for save compatibility. Done 2026-11-28: `PhasedTraitCondition.EFFECTS_BY_CONDITION`; `market_conditions.csv` points the seven rows at it, and Phase-Displaced keeps its own class for the origin line.
- `ChartRunCloser`: make the two pre-close hooks the first `CloseStep`s (behaviour change: a throw no longer aborts the close). Done 2026-11-28: `CloseTarget` carries the run, and the two steps run only when it is known.

## G. Skill tree

### G1. Gates and sockets (tier 2)
- `skills/unlock/MothershipGate` and `compat/AbyssSingularity` are the same "defeated a specific hull" gate with their own engagement listeners; a `DefeatedHullGate` record and one `GateBattleListener` over all gates (with FactionEncounterGate). Mothership also checks the losing fleet's member list; make that a flag or unify on purpose. Flag keys are persisted. Plus `HullIds.isOrDerivesFrom(spec, ids)` for four hull-or-base-hull copies (`NightcrossUnlocks:100`, core `FleetHullVisuals:55`, `HullModules:110`).
- `SubroutineKind.matches(item/definition)` and `subroutineOf(item)` for 11 open-coded kind checks; `SocketedItems.inAllocatedSockets(data)` for 7 copies of the TreeMap/allocated/lookup loop (EmptyShells iterates unsorted today).
- `WormholeAnchorSocketLimits` and `SubroutineSocketLimits` state each limit twice (refusal predicate and `SocketPeers.Limit` list); derive both from one `limitsOf`.
- `UnlockConditionType` is half a registry and `SkillTypeUnlockStatus:43-58` switches on the other half; per-constant checks remove the split.
- Tier 3: `ShipSchematic.heldIn/takeOneFrom` defaults (removes two static `held`s and two button overrides); `CompatTarget.missingFactions` and `CompatTarget.sectorFlag`; `isShown`/`screenCentre` on `InfestedGeometry` for `ShroudInfestation:105` and `ThreatInfestation:102`.

## H. Harness, console and compat

- Harness (tier 1): 32 steps open with the same `HarnessCampaign.notInCampaign(...)` guard, with the step name sometimes hard-coded and sometimes `name()`; an abstract `CampaignStep` with `advanceInCampaign(ctx, sector)`, mirroring `CampaignCommand.runInCampaign`. 43 `new StepOutcome(false, false, "...")` calls want a `StepOutcome.running(detail)`. Optional `requirePositive(what, count)` for eight constructor guards. DefeatChartBoss and AdvancePhasePull check only at start; confirm per-frame checking is harmless or leave them. Done 2026-11-28: `mod/harness/CampaignStep` (27 steps), `StepOutcome.running` and `HarnessScenario.requirePositive`; the first-frame-only steps stay on HarnessStep.
- Console (tier 2): move `badSyntax(problem)`/`usage()` from `AtlasTargetCommand:71` into core `CampaignCommand` for eight charts commands; `ConsoleArgs.rangeProblem(what, min, max)` for the "from 1 to N" / "whole number from A to B" messages. Done 2026-11-28: core `CampaignCommand.usage()` and `badSyntax()`/`badSyntax(problem)`/`badSyntax(unusedArguments)`, overridden by `AtlasTargetCommand` and the eight commands; `ConsoleArgs.rangeProblem` covers the five "must be a whole number from A to B" lines. The "Usage:", "Can't use" and range templates are in the core catalogue; each command's own usage text and subject stay English like the rest of the console. Not covered: the "Give a ... from 1 to N." lines (`copiesOrComplain`, `ChartSoak`, `GrantHullItems`) and `AtlasGrant`'s plural "must be whole numbers", which word it differently.
- Compat (tier 3): `OptionalApi.missingFeatures(apis...)` for seven hand-built missing-feature lists (`NexerelinCompat:65,68`, `RandomAssortmentCompat:65`, `SecondInCommandCompat:113`, `RuthlessSectorCompat:62`, `VaultsOfKnowledgeCompat:185-194`), plus a small factory for Vaults' four identical OptionalApis.
- Loot (tier 3): `DroppableDefinitions.uniqueHullItems(kind, allowed)` for `HullItemDrops:73` and `BattleItemDrops:132`; an `ItemBattleLootSource` interface for the "compute Loot then screen or cargo" pairs is low payoff.

## I. Tests

- `CombatTestShips` (68 users) is bypassed by about 52 listener tests that hand-mock ships and dynamic stats (e.g. `ArmorEnergizerListenerTest:25`, `PlasmaAggregatorListenerTest:34`). Add a deep-stub stats option and migrate package by package. Tier 2.
- `CombatEngineExtension`: grid helpers return void, so about eight tests stub `getCheckIterator` themselves to verify; and about 20 tests hand-roll `mockStatic(Global)` for the engine. Return the grid mocks, add `missileGridOver`, migrate. Tier 2.
- `TestSaves` in core test (`plain()`, `withItemAliases()`, `roundTrip`) for 12 copies of XStream setup across three modules; a mod-side `withPlugin()`. Tier 2.
- `TestAtlasRules` builder for 25 positional `AtlasRules` constructions and 22 `AtlasRegion(..., Map.of(), Map.of(), Map.of())`. Tier 2.
- Tier 3: `FleetContributors.member/fleetOf` for about 20 logistics tests; `SubroutineRows.row` moved down to skill-tree test (72 uses in mod, inline copies in tree); `TestTrees.placed/standardRadii` and a socket-tree fixture for five subroutine tests with drifting teardown; `TestHits.damage/rolling`; `HullItemRows.row` re-inlined in six tests; editor `commitField` in `labelledQueries.ts`.

## Looked at and left alone

Agents rejected these as already factored, too small, or worse for readability: the per-part enum `backing` fields (enums can't inherit); `TargetDamageBonusListener` subclasses (`ensureListener` dedups by class); aura Field/Listener pairs and drone pools; console command bases and `ConsoleArgs` in core and tree; compat in core (already on CompatTarget/OptionalApi/ApiMember); item plugins, craft entries, custody classes; GL `glBegin` blocks and polar offsets in painters; the Atlas screens' input dispatch and search-bar placement; the fleet builders in charts (already share Makeup/ChartAnomalyFleets); the ChartRaidObjective subclasses and the anomaly States classes; `AtlasStormPainter`'s puff rings (lambdas would read worse); the 49 `new AtlasGenerator(...)` one-liners; and a typed client-side editor resource registry.
