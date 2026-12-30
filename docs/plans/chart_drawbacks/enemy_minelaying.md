# Minelaying

> Proposal · Let enemy ships seed Doom mines.

**Unbuilt community proposal, 2026-11-02.** The 0.98.5a-RC10 build ships Ionized and Erratic. Minelaying would add a red-tier prefix, `CHART_ENEMY_MINE_CHANCE_PERCENT` (`high=1`).

## Battle rule

Once per second, each eligible enemy ship would have a 1% chance to lay a mine. At 30 ships, expect about 18 attempts per minute before placement failures. Exclude fighters, modules, hulks, phased ships and ships below 10% CR. These values are provisional.

Pick a point 200–500 su from the ship, retry a few times around ships and mines, then skip the drop if space is tight. The RC10 `MineStrikeStats` clearance constants are `MIN_SPAWN_DIST` (75) and `MIN_SPAWN_DIST_FRIGATE` (110). Check the final point after any displacement by the vanilla code.

Use Doom's `MineStrikeStats.spawnMine` as the reference. It spawns `minelayer2` with no weapon, applies missile damage bonuses through `applyDamageModifiersToSpawnedProjectileWithNullWeapon`, and gives the mine a stationary arrival with jitter, `mine_teleport` audio and five seconds of life. The aim is to punish fighter swarms and fast charges while leaving room to evade.

## Implementation and checks

- Add the chance to `ChartModifier`, `ChartGenContext.battleRules()` and [ChartBattleRules](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/effect/ChartBattleRules.java), including `NONE` and `isActive()`. [ChartRunEffects](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/run/ChartRunEffects.java) already installs and clears rules through `ChartPlayerModifiers`.
- Register a proposed `charts.effect.ChartMinelayerPlugin` in [settings.json](../../../data/config/settings.json). Use `ChartCombatPlugins.isCampaignBattle` and `ChartPlayerModifiers.battleRules()`. Follow `ChartMisfirePlugin` for the one-second refresh and failure logging. Roll each eligible ship independently. Ionized's `TimedStrikePlugin` picks one target per interval.
- In the [chart data](../../../data/config/exiledSector/), define the line in `star_chart_modifiers.csv`, weight it in `star_charts.csv` and set its difficulty and rewards in `star_chart_prefix_rewards.csv`. Refresh `tools/editor_vocabulary.json` via `EditorVocabulary`.
- Check crowded placement, owner filtering and cleanup together. In combat, verify allied blast damage, avoidance, sound and sprites on fleets without a Doom.
- Add [tooltip text](../../tooltip_wording.md) in the `starCharts` English and Chinese catalogues and update the [Star Charts guide](../../docs.md#star-charts). Draft wording is `Every second in the system, each enemy ship has a <bad>{value}%</bad> chance to lay a mine nearby.`
