# Recoiling weapons

> Proposal · Push ships back when they fire.

**Unbuilt community proposal, 2026-11-02.** The suggestion “All weapons cause insane recoil” would become a red-tier prefix, `CHART_WEAPON_RECOIL_FLAT` (`high=1`). A shot would push the firing ship opposite its weapon's facing. Turrets could shove a ship sideways through a broadside. A forward hardpoint would slow its charge.

## Proposed kick

`kick = 30 su/s × weapon size factor × line strength / hull size factor`

Use 1, 2 and 4 for small, medium and large weapons. Use 1, 2, 3 and 4 for frigates through capitals. At strength 1, a large gun would give a frigate 120 su/s of recoil and a capital 30 su/s. All numbers are provisional.

Add the kick to `ship.getVelocity()` along the firing axis without spin. Limit the backward component to the ship's top speed. Continuous beams would apply one kick per second, scaled by frame time. Exclude missiles and fighters. The initial proposal covers the player's side and exempts phased ships. Confirm whether allied fleets and phased weapons should follow those rules.

## Implementation and checks

- Add the strength to `ChartModifier`, `ChartGenContext.battleRules()` and [ChartBattleRules](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/effect/ChartBattleRules.java), including `NONE` and `isActive()`. `ChartRunEffects` already installs and clears rules through `ChartPlayerModifiers`.
- Register a proposed `charts.effect.ChartRecoilPlugin` beside `ChartMisfirePlugin` in [settings.json](../../../data/config/settings.json). Gate it with `ChartCombatPlugins.isCampaignBattle` and the active `ChartPlayerModifiers.battleRules()` value. Follow the one-second weapon roster refresh in [ChartMisfirePlugin](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/effect/ChartMisfirePlugin.java).
- On 0.98.5a-RC10, try detecting a shot from `WeaponAPI.getCooldownRemaining()` rising from near zero. Validate the timing in combat before relying on it. Count a burst once and scale by burst size. Check sustained beams, burst beams, fast guns, speed caps and sideways kicks.
- Update [chart data](../../../data/config/exiledSector/) in `star_chart_modifiers.csv`, `star_charts.csv` and `star_chart_prefix_rewards.csv`. Refresh `tools/editor_vocabulary.json` via `EditorVocabulary`.
- Add [tooltip text](../../tooltip_wording.md) to both `starCharts` catalogues and update the [Star Charts guide](../../docs.md#star-charts). Draft wording is `Weapons on your side <bad>shove their ship backwards</bad> when fired in the system, harder on smaller hulls.`
