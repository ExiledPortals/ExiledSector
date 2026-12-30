# Theme tags

> Open · The first pass is in the data. Review assignments and exceptions.

The first pass is in the game. The outstanding decision is whether the assigned themes and the exceptions for tagless modifiers match the intended crafting and NPC behaviour.

## Review the live data

Use the [vocabulary](../../data/config/exiledSector/theme_tags.csv) with [item modifiers](../../data/config/exiledSector/item_modifiers.csv), [Star Chart modifiers](../../data/config/exiledSector/star_chart_modifiers.csv), [ship skill types](../../data/skilltrees/skill_types.json) and [Atlas types](../../data/skilltrees/atlas_tree_types.json). Review current rows directly so renamed effects and later content are included.

A theme describes what a line does. Fit requirements, gates, volumes and pool membership control where it can appear. Check each theme's allowed scope and inherited parents. For example, `beam` also counts as `energy` and `weapon`, while `energy_damage` belongs to `damage_type`. Avoid writing a parent beside its child. The [NPC review](npc_build_cohesion.md) lists damage-type candidates.

## Tagless decisions

Only `TARGETED_HULL_ITEM_EFFECT_PERCENT_EXTENDED_WARRANTY` has `none`. This applies to the targeted scaling line only. The same item's supply drawback still has `supplies`. A tagless line cannot match a tag bias or guaranteed-tag craft. Its base pool weight still matters when it can roll.

The original review also flagged these currently tagged lines. Decide whether each should keep its themes.

| Source | Candidates |
| --- | --- |
| Hull item capabilities | `FIGHTER_BAYS_FLAT`, `SYSTEM_CHARGES_FLAT`, `CREATE_FRONT_SHIELD_IF_NONE_SHIELD_GENERATOR` |
| Hull item rules and bonuses | `LOWEST_AFFINITY_AS_HIGHEST`, `NON_MISSILE_PROJECTILE_ECHO_CHANCE_PERCENT`, `TIMEFLOW_MULT_TESSERACT_STILLWELL`, `ZERO_FLUX_ALWAYS_ON` |
| Chart encounters and rules | `CHART_TWINNED_BOSS`, `HYBRID_CHART_ENEMY_LUDDS_LIGHT_AT_ANY_COST`, `CHART_FORCED_AUTOPILOT` |
| Chart rewards | `CHART_COLONY_ITEM_PERCENT` |

Apply approved changes to the source rows. Check tag vocabulary and item integrity with `SkillTypeDataTest` and `ModItemDataTest`. Inspect the affected crafting odds and F1 labels where shown.
