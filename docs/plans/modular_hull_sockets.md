# Modular Hull Sockets

Hull items leave the per-ship sections and socket into the skill tree. The tree's sockets become Modular Hull Sockets that take both subroutines and hull items, with at most one hull item of each section per ship. Hull Upgrades stops being a module of its own and becomes part of the skill tree. Hull Upgrade points, Refit Schematics, hull patterns and market hull item stock are retired. Wormhole anchors leave the sockets for six new tree nodes, the Stable Locations.

Status: built 2026-12-19, apart from the circular Stable Location icon copy and the re-recorded `hull_upgrades.gif` and `hull_items.gif`. Each step below says where it lives.

## Decisions

- Ships no longer have sections. Hull items socket into the ship's skill tree.
- The tree's sockets are renamed Modular Hull Sockets in player text. They take subroutines and hull items. Saved ids (`subroutine_socket` node types, `SkillTier.SOCKET`) stay as they are.
- A ship holds at most one hull item of each section (bridge, crew quarters, engine room, reactor, armour plating, weapon mount, shield generator, phase coil, flight deck). A unique counts as its section. Subroutine limits stay as they are.
- Section requirements are checked against the ship when socketing: shield generator items need shields, phase coil items a phase cloak, flight deck items fighter bays, crew quarters items a crewed hull.
- Six new Modular Hull Sockets go on the outer edges of the tree, next to the six that exist (12 in all). The final count is decided after implementation.
- Wormhole anchors socket only into a new tree node, the Stable Location. Six go on the tree, each placed where it fits.
- Hull Upgrades is no longer a module or a domain. Its code joins the skill tree, and its LunaLib switch goes. Hull items work whenever the skill tree is on, and switching the skill tree off switches them off too.
- Hull items keep their names. Uniques stay hull items.
- Hull items keep their four-modifier limit.
- Hull item drops fall by about 50%. Uniques keep their 1 in 12 share of hull item drops, so they halve too.
- Markets no longer stock hull items. Atlas officers keep offering them.
- Star Chart hull item sources stay as they are. Percentage boosts (chart suffixes, the prefix reward column, breach and stellar flare bonuses, the Flare Hull Items atlas node) halve with the base rate, and the Listening Post prototype counts are a set reward.
- Hull items drop from player level 1 by default. The LunaLib drop level setting stays, with 1 as its new default, and gates every hull item type, unique subroutines included.
- Hull Upgrade points (both modes, Refit Schematics and Star Chart Progress), Refit Schematics and hull patterns are retired. Hull patterns refund the Nanite Feedstock they cost; Refit Schematics get no refund.
- The Master Schematic moves to the Skill Tree button: when Master Schematics are required, clicking the button on a ship whose tree isn't open yet offers to use one. Its setting, drops, starter grant, tooltip and console command move with it.
- Migration sends every section item to storage. No tree nodes are allocated for the player; they re-socket by hand. No message is shown.
- Hull items reach station modules the way socketed subroutines do. The module hull items setting and `HullUpgradeModuleShare` go.
- The Hull Items keybind (default L) goes.
- The Stable Location node uses vanilla `stable_location.png` with a ring and slow pulse drawn by the mod, in the style of the wormhole node art. Art options are shown as PNGs before anything is saved.

## Sockets

- `TreeSocketCustody.fitsTreeSocket` accepts hull items. The socket editor (`HeldSocketEditor`), socket mode, misfit return and the socket tutorial cover them.
- The one-per-section rule is a socket limit beside the subroutine kind and definition limits (`SocketPeers.Limit`), keyed by the hull item's section. `TreeSocketCustody.enforceLimits` unsockets extras.
- Hull items in the skill tree follow the socket custody rules: a sold or scuttled ship returns them to storage, a lost ship that isn't recovered destroys them, a recovered ship keeps them. Section custody (`SectionCustody`, `HullPatternCustody`, `SectionFitMigration`, the sections part of `IndustrialEvolutionHeldShips`) goes.
- Socketing checks flux reservation on the ship, as the socket editor already does for subroutines (`FluxReservationPreview`).
- Effects come from the skill tree effect source, as subroutines do. Hull-size lines (`frigate/destroyer/cruiser/capital`) still scale to the ship's size.
- `SocketedItemScaling` scales every hull item or one `HullItemType`, by effect or by drawbacks. `HullItemTypeEffect` gives each type its effect (`<SECTION>_ITEM_EFFECT_PERCENT`, `SUBROUTINE_EFFECT_PERCENT`, `DOCTRINE_ARCHIVE_EFFECT_PERCENT`). Targeting is gone: the Extended Warranty rolls 1-100% `SOCKETED_HULL_ITEM_EFFECT_PERCENT`.
- The officer skill Component Tuning (`SOCKETED_HULL_ITEM_EFFECT_PERCENT`) scales the hull items socketed in its officer's ship. Its text changes from sections to sockets.
- NPC trees still pass through empty sockets and never fill them, so NPC power doesn't change.
- Item storage shows "Socketed in {ship}" for hull items as it does for subroutines, in place of "Installed in {ship}… right-click its section".
- The skill tree panel is called Hull Items and lists only hull items, with the same Type filter (one chip per hull item type) and advanced search as the crafting bench's storage; the search opens beside the panel, and an open bench contracts to make room. Wormhole anchors are chosen only from the Stable Location's anchor fan, which has no storage slot. Done 2026-12-20: `ItemStoragePanel.openHullItems`, `ItemStorageFilter`, `AnchorFan`, `SocketPlacement`. Tests: `ItemStorageFilterTypesTest`, `ItemStorageAnchorTest`, `SocketPlacementRefusalTest`.
- The ship summary drops the "Hull Upgrades used/points" line (`SectionShipSummary`) and lists socketed hull items with the subroutines.

## Hull Upgrades into the skill tree

- `exiledsector-hull-upgrades` merges into `exiledsector-skill-tree`. Packages are `exiledsector.*` in both, so class names and save aliases don't change.
- `HullUpgradesDomain`'s hooks (effect source, loot source, item type, custody, stack absorbers) register from the skill tree domain. The `HULL_UPGRADES` domain switch, its LunaLib row and every `DomainContributions` check for it go.
- The strings in `data/strings/exiledSector/hullUpgrades/` move into the skill tree catalogues, keeping their keys.
- The module leaves the parent `pom.xml` and `exiledsector-mod/pom.xml`. `mvn package` rewrites the jar list in `mod_info.json`. Deploys must leave no stale hull upgrades jar in the mod folder.
- `CLAUDE.md`'s module list and domain notes change with it.
- The Hull Upgrades tab of the socket panel (`SocketPanelTab.HULL_UPGRADES`) goes.

## Screens removed

- The per-ship Hull Items screen and everything only it uses: `HullItemsScreen`, `SectionsDisplay`, `SectionEditor`, `SectionTransfer`, `ModularHull`, `RefitBackdrop`, `HullItemsLayout`, `HullUpgradePanel`, `SectionTile`, `HullPatternPanel`, `PatternShipCell`, `PatternShipPortraits`, the ship decorations and the level notice.
- The refit column's Hull Items button. It is no longer added at all; nothing we add to a vanilla refit panel is removed after it is added (MagicLib's paintjob button anchors on the last child).
- The hull items tutorial. The socket tutorial gains a hull items step, and the crafting bench tutorial's hull items step follows.
- The crafting bench stays reachable through `CraftingBenchScreen`; the hull-items-only bay (`CraftingBench.openHullItemsOnly`) goes.

## Crafting bench

- Crafting hull items socketed in a tree works as it does for socketed subroutines. Nothing else on the bench changes.

## Drops

| Source | Today | New |
|---|---|---|
| Battle loot, `battle_loot.csv` `hull_item` `per_100_dp` | 0.192 | 0.096 |
| Salvage, tech-mining and chart cargo, `HULL_ITEM_SALVAGE_SHARE` | 0.5 | 0.25 |
| Depot prototypes, `battle_loot.csv` `prototype` | 0.12 | 0.06 |
| Markets, `market_hull_items.csv` counts | 0-2 / 1-2 / 1-3 | none: `market_hull_items.csv` and `MarketHullItems` go |
| Atlas officer reward shares, `hull_item` / `biome_hull_item` | 35 / 15 | 35 / 15 |
| Unique share of hull item battle drops, `BattleItemDrops.BASE_UNIQUE_SHARE` | 1 in 12 | 1 in 12 |

- `item_salvage.csv` `chances` stays: subroutines, crafting items and feedstock share it. Refit Schematics leave it.
- Refit Schematic tier weights set the Logistics and Deintegration Schematic site rates (`SkillTreeSchematicDrops`). They become constants. The Master Schematic keeps a loot alert sound when the Refit one goes.
- The hull item drop level default becomes 1, and the one setting (`HullItemDropSetting`) gates every hull item type. The separate unique subroutine level is gone.

## Stable Locations

- A new tree tier, `STABLE_LOCATION`, and a skill type for it in `skill_types.json`. Wormhole anchors socket only there. Modular Hull Sockets take subroutines and hull items.
- Anchor code that checks for `SOCKET` moves to the new tier:
  - Socketing rules, misfit return and the anchor fan.
  - Auto-routing, templates and NPC anchor placement, including restoring saved NPC trees.
  - Rendering, tooltips, the tutorial and search.
  - Allocation sounds, whose switch has to cover every tier.
- The editor learns the tier: tier lists, labels, colours, clip paths, serialisers and the generated vocabulary.
- Wormhole Exit and Exoship node text ("in an allocated Subroutine Socket", `skill_types.json`, `RandomAssortmentCompat`) names Stable Locations.

## Save migration

One pass on load, guarded by a one-time flag like the existing converted-anchor release. It runs in the skill tree domain's `onGameLoad` before `ConvertedAnchorRelease`, `RetiredItems` and `SocketCustody.reconcile`: once sockets check the new tier, `returnMisfits` would otherwise pull anchors to storage without closing their wormhole exits. Old saves keep reading the removed fields through their aliases (`ShipSkillData.SAVED_FIELD_NAMES`, `frameworkPoints`).

1. Every hull item in a ship's or module's sections goes to storage. Section unlocks and hull upgrade points are cleared.
2. Refit Schematics are retired. The retired-items list handles item definitions only, so the pass also clears `ItemStore.refitSchematics`, and their special item row is tagged `exiledSector_retired_id`. Their drops, their up-tier crafting, their tooltip and their console command go.
3. Hull patterns are deleted and the Nanite Feedstock they cost is refunded: 500 per selected socket per linked ship.
4. Hull items left in market stock are removed.
5. Anchors in Modular Hull Sockets return to storage. Their wormhole exits close and the nodes they opened are refunded, as when an anchor is removed today. Player templates that socket an anchor into a Modular Hull Socket drop that anchor.
6. Saved NPC trees that hold an anchor in a socket have it moved to the nearest Stable Location their tree allocates, or dropped.
7. A save that had Hull Upgrades switched off loads with hull items working.

The save floor stays 0.10.0.

## Other removals and replacements

- Console commands: `LockSections` and `GrantRefitSchematics` go. `GrantMasterSchematics` moves to the skill tree with the Master Schematic.
- Harness: a socket step for hull items replaces `InstallHullItemStep`. `AddSchematicStep` and the `section:`, `schematic:` and `hullItemsButton` targets go. The hull items, hull upgrades, crafting and officer skills scenarios change, and the seven anchor scenarios socket into Stable Locations.
- Editor: the socket node's label changes to Modular Hull Socket, patterns go from the hull items page, and the vocabulary is regenerated.
- Tests built on sections, points, schematics, patterns, module shares and the Hull Upgrades domain switch are rewritten or deleted with the code.

## Docs

- `docs.md`: the hull items and Modules sections move to sockets, Wormhole anchors to Stable Locations, and Drops, Unique items after updates ("targets one other section") and Biome modifiers ("each hull item section") are reworded.
- README and `forum_post.bbcode` together: Hull Upgrade points, Refit Schematics from level 15, per-ship sections and the Hull Upgrades switch. The `hull_upgrades.gif` and `hull_items.gif` recordings are redone.
- `tooltip_wording.md`: the section items term row.
- zh_CN glossary: the socket entry becomes Modular Hull Socket.
- Other plans built on per-ship sections are revised or marked superseded: `sic_executive_officer.md`, `npc_fleet_pipeline.md`, `mirror_fleet.md`, `tutorials.md` and `hull_item_patterns.md`.

## Hull item hierarchy

Everything a Modular Hull Socket holds is a hull item. The abstract `HullItem` (skill tree `exiledsector.items`) owns the SOCKET-tier fit, the per-ship limits, the requirement check with its "Inactive: needs" line and the effect origin, and its three subclasses only add their own rules: `SectionItem` (`items.hull`, the Bridge to Flight Deck items), `Subroutine` (`items.subroutine`) and `DoctrineArchive` (`items.doctrine`, with the rest of the doctrine code). One core enum, `HullItemType`, names the eleven types and replaces `ItemKind` and `ShipSection`; `ItemType` keeps only `HULL_ITEM`, `STAR_CHART` and `WORMHOLE_ANCHOR`, and modifier rows scope through `ModifierScope`. Old saves load through the same aliases, and a Doctrine Archive saved as a subroutine converts on load with its frozen nodes.

Done 2026-12-19: `HullItem`, `HullItem.socketLimits` (type, kind and definition limits, checked with the anchors' volume limit by `SocketLimits`), `HullItemOrigin` (replaces `SocketOrigin` and `SubroutineOrigin`), `HullItemType`, `ItemTypes.supportOf(HullItemType)`, the Socket Items filter chip per hull item type in `ItemStoragePanel`, and the editor vocabulary's `hullItemTypes`. Tests: `HullItemSaveConversionTest`, `SocketLimitsTest`, `ItemStorageFilterTypesTest`.

## Steps

1. [x] Hull Upgrades merged into the skill tree, with its domain switch removed. Done 2026-12-19: the `exiledsector-hull-upgrades` module is gone and its classes keep their packages in `exiledsector-skill-tree`; `SkillTreeDomain` registers its hooks, its strings are in the skill tree catalogues, and core `DomainSwitch` has no `HULL_UPGRADES`. Tests: `DomainSwitchesTest`.
2. [x] Hull items in Modular Hull Sockets: socket rules, the one-per-section limit, effects, scaling, module reach, storage status and the ship summary. The six new sockets on the outer edges. Done 2026-12-19: `HullItem.canSocketInto` and `unmetRequirement`, `SocketLimits` (through `SocketPeers`), `TreeSocketCustody`, `SkillTreeEffectSource` with `HullItemOrigin` and the shared `SocketOrigin` (so `SocketedItemScaling`, Component Tuning and `ModuleTreeShare` treat hull items as socketed items), `ItemStoragePanel`, `ShipTreeSummaryRenderer` and `SkillTreeBonusSummary`; the sockets are `subroutine_socket_21` to `_26` in `ship_skill_tree.json`. Tests: `HullItemSocketingTest`, `HullItemEffectsTest`.
3. [x] Sections, the Hull Items screen, hull upgrade points, Refit Schematics and patterns removed, with the save migration. Done 2026-12-19: `RetiredHullUpgrades` (section items to storage, points and stored Refit Schematics cleared) and `RetiredHullPattern` (the Feedstock refund), run once from `SkillTreeDomain.onGameLoad`; `SocketFitRepair` replaces the section fit repair, and the Refit Schematic special item row is retired. Tests: `RetiredHullUpgradesTest`, `SocketFitRepairTest`, `ShipSkillDataSaveAliasTest`.
4. [x] Master Schematic on the Skill Tree button. Done 2026-12-19: `MasterSchematicOffer`, `MasterSchematicRules`, `MasterSchematicSetting` and `MasterSchematicTooltip`, opened from `SkillTreeRefitButton` and every other way into a locked tree. Tests: `MasterSchematicOfferTest`, `MasterSchematicRulesTest`, `SkillTreeRefitButtonTest`.
5. [x] The drop changes and market stock removed. Done 2026-12-19: `battle_loot.csv` (`hull_item` 0.096, `prototype` 0.06), `SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE` 0.25, `MarketHullItems` and `market_hull_items.csv` deleted, `MarketHullItemRemoval` clears old stock once, and `LevelGateSetting` takes a default per gate; `HullItemDropSetting` (default 1) now gates every hull item type and replaced the unique subroutine gate. Tests: `MarketHullItemRemovalTest`, `SectionItemDropsTest`, `ItemUnlockTest`.
6. [x] Stable Locations: tier, node art, tree placement, anchor code, NPCs, editor and the anchor migration. Done 2026-12-19: `SkillTier.STABLE_LOCATION`, the `stable_location` skill type, `stable_location_1` to `_6` in `ship_skill_tree.json`, `StableLocationArt`, `SocketPlacement` and `AnchorFan`, `AnchorRoute`, `TemplateCodec`, `NpcFactionVolume`, `NpcTreeTag` and `SocketedAnchorRelease`; the editor tier is in `tools/editor/src/pages/tree/model/types.ts`. Tests: `SocketedAnchorReleaseTest`, `WormholeAnchorSocketingTest`, `NpcTreeTagTest`, `TemplateCodecTest`. Still to do: the circular copy of the Stable Location icon.
7. [x] Docs, README, forum post, glossary, tutorials, harness and editor. Done 2026-12-19: `docs.md`, `README.md` with `forum_post.bbcode`, `tooltip_wording.md` and the zh_CN glossary; superseded notes on `npc_fleet_pipeline.md`, `mirror_fleet.md` and `tutorials.md`, and `hull_item_patterns.md` moved to `completed/`; the socket tutorial's hull items step is in `SocketTutorial`; the harness anchor, hull items, hull upgrades and Concord forge scenarios in `tools/harness/examples/`; the editor's socket label and drop level labels. `sic_executive_officer.md` is left to its own session. Still to do: re-recording `hull_upgrades.gif` and `hull_items.gif` from the updated scenarios.
