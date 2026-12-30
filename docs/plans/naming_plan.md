# Naming

> Open · Node and type renames have save mappings. Settle remaining names and migrations.

The Crafting Bench, volume, Erasure Cipher and infestation terminology shipped. The renamed strikecraft skill types now use `strikecraft_*` IDs. Use the shipped [type](../../data/config/exiledSector/type_id_renames.csv) and [node](../../data/config/exiledSector/node_id_renames.csv) mappings when checking old saves.

## Names still under consideration

| Current name | Decision and dependencies |
| --- | --- |
| `gate_pascal_visited` | [The gate](../../data/config/exiledSector/node_gates.json) opens on finding the Nightcross anchor. Update the gate ID, tree tags and editor vocabulary together. `RelockedGates` stores condition type names, so preserve those names. |
| `sindrian_dictat` | The tree volume and `wormhole_anchor_sindrian_dictat` use this spelling. The faction ID is `sindrian_diktat`. A rename needs an item alias, volume tags, anchor data, NPC faction volumes, editor data and both language catalogues. Preserve the faction ID. |
| `armour` | Decide whether the theme tag should match the display spelling “Armor”. Change the vocabulary, consumers, weights and editor together if approved. |
| `orbitAnchors` and `orbitAnchorId` | Choose names that distinguish tree orbit centres, `ShipAnchors` section points, `HyperspaceAnchor` and wormhole anchors. The JSON and editor must round-trip the same fields. |
| `AtlasRegion` and `AtlasBiome` | The first describes a biome type and the second a placed pocket. Rename the pocket first if adopting those terms. Preserve placement for existing seeds and the saved `AtlasState.siteRegions` map. |

## Changes with compatibility costs

- The `exiledSector_socketable` cargo ID, `ItemStore`'s `socketables` key and the old `framework` names reach saved data, lookups and translation keys. Plan a cargo migration before changing any persisted ID. Old stacks still need a loadable special item definition.
- Hull Upgrade Points stores the English LunaLib radio option. Localising it requires a way to separate the saved value from the display label or migrate that value.
- Keep single-node deallocation distinct from the cascade that releases stranded nodes. A rename of `released_skill_nodes.json` would also affect `build-common.ps1`, `NodeIdHistoryDataTest` and the editor's `reservedNodeIds.ts`.
- A merge of `ui.socket` and `ui.section` would need a decision on shared package-private UI classes. Retiring `StarChartImplicits` and `CHART_BASE_FLEETS` would change the handling of external data even though the shipped `star_chart_implicits.csv` has only a header. Evaluate that separately.

For a saved-name change, check old saves and templates with `ShipTreeRenamesTest` and `SkillTreeTemplateStoreTest`, or item aliases with `ModItemDataTest` as appropriate. Check both language catalogues and editor round trips for any changed data fields.
