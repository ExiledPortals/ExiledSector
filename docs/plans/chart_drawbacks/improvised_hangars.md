# Improvised hangars

> Proposal · Apply Converted Hangar penalties across the fleet.

**Unbuilt community proposal, 2026-11-02.** The proposed red-tier prefix `CHART_IMPROVISED_HANGARS` (`high=1`) would apply penalties to the player's carriers throughout a chart run, even without the hull mod.

## Balance reference

The original draft used 1 deployment point per 5 wing OP. Starsector 0.98.5a-RC10 uses **1 per 6 OP**. Take the following RC10 `ConvertedHangar` values as starting points for balance.

- Multiply fighter refit time by 1.5. Apply `1 / 1.5` to both `replacement_rate_decrease_mult` and `replacement_rate_increase_mult`.
- Add 0.4 of base refit time to rearming through `fighter_rearm_time_extra_fraction_of_base_refit_time_mod`.
- Add 20 minimum crew.
- Add `max(1, ceil(wing OP / 6))` to deployment points and supplies to recover. For a positive base recovery cost, multiply CR per deployment by `1 + added DP / base supplies to recover`.

Count every fitted wing with `FighterWingSpecAPI.getOpCost(stats)` over `getVariant().getFittedWings()`. Vanilla's `ConvertedHangar.getFighterOPCost` skips native bays, so pass the full sum to `computeDPModifier` instead. See `FighterSkillEffect.STRIKECRAFT_OP_DEPLOYMENT_COST_FLAT` for the DP, supplies and CR adjustments.

## Decisions to make

- Should empty carriers and bayless ships pay the minimum DP and crew? The initial proposal exempts ships without fitted wings.
- Should the penalties stack with a fitted Converted Hangar and ignore its skill-tree waivers? The initial proposal says yes to both. The existing `CONVERTED_HANGAR_*` effects use the shared `WaivedPenalty` record and `Stats.CONVERTED_HANGAR_NO_*` keys.

## Integration

- Add a flag to `ChartModifier` and `ChartGenContext`. The proposed `charts.effect.ChartHangarPenalties` would apply before ship creation through [ChartPlayerModifierSource](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/effect/ChartPlayerModifierSource.java) and [ChartPlayerModifiers.applyToShip](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/effect/ChartPlayerModifiers.java), using `MOD_ID`.
- Handle entry and exit in `ChartRunEffects.apply` and `lift`. Today `applyToShip` requires nonempty fleet multipliers, and `set` marks the player fleet for a stat update only when those multipliers change. A standalone flag must also trigger both paths. Check a run with this line alone, a carrier with native bays, another fleet and the refit and deployment screens after leaving.
- Update [chart data](../../../data/config/exiledSector/) in `star_chart_modifiers.csv`, `star_charts.csv` and `star_chart_prefix_rewards.csv`. Refresh `tools/editor_vocabulary.json` via `EditorVocabulary`.
- Add [tooltip text](../../tooltip_wording.md) to both `starCharts` catalogues and update the [Star Charts guide](../../docs.md#star-charts). For the wing-only rule, use `Ships in your fleet with fitted wings suffer <bad>Converted Hangar</bad>'s penalties in the system.`
