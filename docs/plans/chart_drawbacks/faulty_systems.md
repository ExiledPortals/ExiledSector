# Faulty systems

> Proposal · Give ship systems a chance to fail on activation.

**Unbuilt community proposal, 2026-11-02.** In 0.98.5a-RC10, Inert (`CHART_NO_SHIP_SYSTEMS`) disables systems on ships in the player's fleet and their modules. [ChartPlayerModifiers](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/effect/ChartPlayerModifiers.java) checks fleet ownership after creation. Faulty would roll on each activation, potentially including allied fleets. Decide that scope before writing the tooltip.

## Battle rule

The proposed prefix `CHART_SHIP_SYSTEM_FAILURE_CHANCE_PERCENT` rolls `mid=15-20/high=30-35`. A failed use still spends the normal flux, charge and cooldown. Show `System failure` with `engine.addFloatingText` and a short fizzle sound. No extra CR or flux penalty is planned. The AI could retry after cooldown as usual.

At one chance in three, three consecutive failures have odds of one in 27. A ship relying on a single teleport stands to lose more than one with spare skimmer charges. Exclude fighters. Give Faulty and Inert the same `exclusive_groups` entry, provisionally `ship_systems`. Inert's existing `ship_system` tag alone does not prevent the pair from rolling.

## Timing risk

A proposed `charts.effect.ChartSystemFailurePlugin` would track each ship's `ShipSystemAPI.getState()` every frame and roll once on `IDLE` to `IN` or directly to `ACTIVE`. Keep last-seen states across the one-second roster refresh. On failure, try `deactivate()` and, if needed, `setCooldownRemaining(getCooldown())`.

An instant effect may already have fired by the first observed frame. Check Burn Drive, Plasma Jets, Phase Skimmer, Hyperion's teleport, Mine Strike, Temporal Shell, Fortress Shield, Damper Field, Recall Device, Entropy Amplifier, Lidar Array, Reality Disruptor, Targeting Feed and a toggle. Exclude any system whose effect cannot be cancelled cleanly. Validate charges and cooldown together.

## Integration

- Add the effect to `ChartModifier` and the chance to `ChartGenContext.battleRules()` and [ChartBattleRules](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/effect/ChartBattleRules.java), including `NONE` and `isActive()`. `ChartRunEffects.apply` and `ChartRunEffects.lift` manage `ChartPlayerModifiers.battleRules()`.
- Register the plugin beside `ChartMisfirePlugin` in [settings.json](../../../data/config/settings.json) and gate it with `ChartCombatPlugins.isCampaignBattle`.
- Update [chart data](../../../data/config/exiledSector/) in `star_chart_modifiers.csv`, `star_charts.csv` and `star_chart_prefix_rewards.csv`. Refresh `tools/editor_vocabulary.json` via `EditorVocabulary`.
- Add [tooltip and failure text](../../tooltip_wording.md) to both `starCharts` catalogues and update the [Star Charts guide](../../docs.md#star-charts). If allies are included, the draft reads `Ship systems on your side have a <bad>{value}%</bad> chance to fail when activated in the system.`
