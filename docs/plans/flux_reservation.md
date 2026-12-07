# Flux reservation

Status: steps 1-10 built. The new wheels are placed in the core volume; their flavour awaits approval. All magnitudes are placeholders.

Flux capacity works as the ship's mana pool. Auras become stronger than they are today, and each one reserves a share of the ship's flux capacity instead of a plain flux capacity penalty. New nodes raise aura effect and aura area of effect, and make reservation cheaper.

## Decisions

- Reservation is paid once per aura. A ship pays an aura's base reservation while it has any magnitude of that aura's main effect. Nodes that strengthen the same aura add nothing to the cost, and refining effects (such as an area of effect bonus for one aura) never reserve.
- Enemy auras reserve too, as curse auras do under Blasphemy. Every standing effect that the ship projects onto other ships in a radius counts as an aura, buff or debuff.
- Auras cover fighters and drones, allied or enemy, unless blacklisted; station modules stay excluded. The blacklist, which reaches ships only: the d-mod aura, Repair Coordinator, Disabled enemy damage, Gravity Drag and Entropy Projector.
- Proximity bonuses the ship itself gets (escort, formation speed, Panoptic Mesh), effects triggered by nearby destruction, and one-off support effects (shield damage sharing, hull damage ally repair, sacrifice) are not auras and never reserve.
- Integrating a node never adds reservation. An integrated block may strengthen its aura or add a second main effect of the same aura, never a new reserving aura (`SkillEffectDataTest`).
- An aura with an equivalent hullmod never reserves (Entropy Projector, from the Adaptive and Abyssal Entropy Projector nodes). Nodes that stand in for a hullmod can't carry a reserving aura (`SkillEffectDataTest`).

## Auras

| Aura | Main effect | Targets |
|---|---|---|
| Auxiliary Screen | `SMALLER_ALLY_DAMAGE_TAKEN_MULT` | allies |
| D-mod aura | `ALLY_ARMOR_DAMAGE_TAKEN_PERCENT_PER_DMOD`, `ALLY_TOP_SPEED_PERCENT_PER_DMOD` | allies |
| Repair Coordinator | `REPAIR_COORDINATOR_ARMOR_PERCENT` | allies |
| Harmonic Tuning | `ALLY_SHIELD_AND_PHASE_UPKEEP_PERCENT` | fleet, no radius |
| Terrifying Presence | `TERRIFYING_PRESENCE_ACCURACY_PENALTY_PERCENT` | enemies |
| Rate of fire aura | `RATE_OF_FIRE_AURA_MULT` | enemies |
| Disabled enemy damage | `DISABLED_ENEMY_DAMAGE_TAKEN_PERCENT` | enemies |
| Malfunction aura | `MALFUNCTION_AURA_PERCENT` | enemies |
| Gravity Drag | `GRAVITY_DRAG_TIMEFLOW_MULT`, `GRAVITY_DRAG_PHASED_TIMEFLOW_MULT` | enemies |
| Entropy Projector | `ENTROPY_PROJECTOR_ARCS_FLAT` | enemies, never reserves |
| Ballistic weapons | `AURA_BALLISTIC_WEAPON_DAMAGE_PERCENT`, `AURA_BALLISTIC_WEAPON_PROJECTILE_SPEED_PERCENT` | this ship and allies |
| Beam weapons | `AURA_BEAM_WEAPON_DAMAGE_PERCENT`, `AURA_BEAM_WEAPON_HARD_FLUX_PERCENT` | this ship and allies |
| Non-beam energy weapons | `AURA_NON_BEAM_ENERGY_WEAPON_PROJECTILE_SPEED_PERCENT`, `AURA_NON_BEAM_ENERGY_WEAPON_RANGE_PERCENT` | this ship and allies |
| Energy damage taken | `AURA_ENERGY_DAMAGE_TAKEN_PERCENT` | this ship and allies |
| Missiles | `AURA_MISSILE_WEAPON_FLIGHT_MANEUVERABILITY_PERCENT`, `AURA_MISSILE_WEAPON_HEALTH_PERCENT` | this ship and allies |
| Discipline | `AURA_FLUX_CAPACITY_PERCENT` | this ship and allies |
| Anger | `AURA_ADDED_HIGH_EXPLOSIVE_DAMAGE_FLAT` | this ship and allies |
| Wrath | `AURA_ADDED_KINETIC_DAMAGE_FLAT` | this ship and allies |
| Hatred | `AURA_EXTRA_FRAGMENTATION_DAMAGE_PERCENT` | this ship and allies |
| Clarity | `AURA_FLUX_DISSIPATION_PERCENT` | this ship and allies |
| Determination | `AURA_ARMOR_DAMAGE_TAKEN_PERCENT` | this ship and allies |
| Vitality | `AURA_HULL_DAMAGE_TAKEN_PERCENT` | this ship and allies |
| Haste | `AURA_TOP_SPEED_PERCENT`, `AURA_MANEUVERABILITY_PERCENT` | this ship and allies |
| Grace | `AURA_PHASE_CLOAK_ACTIVATION_COST_PERCENT`, `AURA_PHASE_CLOAK_UPKEEP_COST_PERCENT` | this ship and allies |

The two d-mod effects are one aura, so Sanctified Scars costs the same integrated or not. Every reserving aura reserves 10% for now (placeholder), except the unique aura items at 15-25%.

Harmonic Tuning has no radius, so aura area of effect does nothing for it. Its "does not stack" rule stays.

## Hull size scaling

A fixed reservation share would let a frigate carry an aura for a whole fleet, so every reserving aura scales its strength with the source ship's hull size: the stored magnitude is the frigate value, times 1/2/3/4 for frigate/destroyer/cruiser/capital. Tooltips show the four values with slashes, as vanilla does. Wrath's low end stays at 1. Auxiliary Screen and Entropy Projector stay unscaled.

| Aura | Frigate/destroyer/cruiser/capital |
|---|---|
| Discipline | 3/6/9/12% increased flux capacity |
| Anger | 7/14/21/28 high explosive damage per second |
| Wrath | 1 to 10/20/30/40 kinetic damage per second |
| Hatred | 5/10/15/20% |
| Clarity | 4/8/12/16% increased flux dissipation |
| Determination | 2.5/5/7.5/10% reduced armor damage taken |
| Vitality | 5/10/15/20% reduced hull damage taken |
| Haste | 2.5/5/7.5/10% increased top speed, 2.5/5/7.5/10% increased maneuverability |
| Grace | 5/10/15/20% reduced phase cloak activation cost, 5/10/15/20% reduced phase cloak upkeep |
| Networked Fire Control | 5/10/15/20% ballistic damage, 5/10/15/20% ballistic projectile speed |
| Prismatic Cascade Emitter | 5/10/15/20% beam damage, 3/6/9/12% hard flux |
| Cohesion Field Emitter | 12/24/36/48% projectile speed, 5/10/15/20% range |
| Energy damage taken | 3/6/9/12% |
| Missiles | 5/10/15/20% maneuverability, 5/10/15/20% hitpoints |
| D-mod aura | 0.5/1/1.5/2% armor damage taken and 1/2/3/4% top speed for each d-mod |
| Repair Coordinator | 0.6/1.2/1.8/2.4% |
| Harmonic Tuning | 8/16/24/32% |
| Terrifying Presence | 10/20/30/40% |
| Rate of fire | 6/12/18/24% |
| Disabled enemy damage | 8/16/24/32% |
| Malfunction | 2/4/6/8% |
| Gravity Drag | 3/6/9/12%, phased 5/10/15/20% |

## Reservation

1. Each aura's base reservation is a percent of flux capacity, read from `data/config/exiledSector/aura_reservation.csv` (`aura`, `percent`), merged across mods. Auras are defined in code, so other mods can retune the shipped auras' percents; a row naming an unknown aura is skipped with a warning.
2. Reserved share for one aura = `base / (1 + efficiency / 100)`, where efficiency is the ship's summed `FLUX_RESERVATION_EFFICIENCY_PERCENT`. Efficiency divides the cost and never reaches zero. Below zero it multiplies instead: share = `base × (1 + |efficiency| / 100)`, so 100% reduced efficiency doubles it (as Path of Exile does).
3. The ship's shares are summed, clamped to a maximum (placeholder 80%), and applied as one `modifyMult(1 - total)` on flux capacity under a single mod id. A multiplier comes after every flat and percent source, so the reservation is a share of the final capacity and capacity nodes still help.
4. It applies wherever the ship's stats are applied, so the refit screen shows the reduced capacity and combat uses it. Flux capacity is a live stat, so nothing needs rebuilding mid-combat.
5. Flux level is measured against the reduced capacity, so high-flux-level effects trigger sooner on a ship with many auras. That's intended synergy.

Reserved flux is not shown as locked hard flux: venting would clear it, and it would change shield and hard flux behaviour.

## Aura scaling

- `AURA_EFFECT_PERCENT` scales every aura's strength. It is read in `AuraSourceListener`, which every aura listener extends (Entropy Projector moves onto it first).
- `AURA_AREA_OF_EFFECT_FLAT` and `AURA_AREA_OF_EFFECT_PERCENT` scale every aura's radius (in su) through the per-source range overload of `AuraField.strongestPerShip`. The flat adds before the percent, and the existing per-aura range effects pool with them: `SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT` with the flat, `TERRIFYING_PRESENCE_RANGE_PERCENT` with the percent. `AURA_RANGE_PERCENT` is aliased to `AURA_AREA_OF_EFFECT_PERCENT`.
- Every aura description that names a radius shows it with both bonuses applied. The newer "Nearby allies gain" auras name no radius.

All the scaling effects live in the `aura` part, since they only matter for auras.

## Tooltip lines (drafts)

| Line |
|---|
| Flux Reservation: `<bad>10%</bad>` (appended to each aura's main effect) |
| `<good>20%</good>` increased flux reservation efficiency |
| `<good>20%</good>` increased effect of auras from this ship |
| `<good>20%</good>` increased area of effect of auras from this ship |
| `<good>+200</good>` to area of effect of auras from this ship |
| Nearby allies gain `<good>10%</good>` increased ballistic weapon damage. (the new auras, PoE-style; the radius is 1000 su and also covers this ship) |

The ship summary shows the total reserved share: "Flux Reservation: `<bad>35%</bad>`".

## Unplaced node types

| Node |
|---|
| **Broadcast Amplifiers** (notable)<br>20% increased effect of auras from this ship.<br>15% increased area of effect of auras from this ship.<br>Integrated: 25% increased effect, 20% increased area of effect. |
| **Partitioned Flux Banks** (notable)<br>40% increased flux reservation efficiency.<br>10% reduced area of effect of auras from this ship.<br>Integrated: 50% increased flux reservation efficiency, 10% reduced area of effect. |

## Wheels (core volume, outer ring)

The Networked Fire Control, Prismatic Cascade Emitter and Cohesion Field Emitter wheels were too strong for the core volume and became unique hull items (below); their rows stay here for reference.

Each wheel runs from an outer ring node through two lead-ins to its notable. The lead-ins of an aura wheel give its stats to this ship only, at about half strength, and reserve nothing. Flavour text for the new notables is pending.

| Wheel | Ring node | Lead-ins | Notable |
|---|---|---|---|
| Networked Fire Control | `affinity_13`, outward | Ballistic Weapon Damage (5%), Ballistic Projectile Speed (5%) | ballistic weapons aura, 10% damage and 10% projectile speed |
| Prismatic Cascade Emitter | `affinity_23`, outward | Beam Weapon Damage (5%), Beam Hard Flux (3%) | beam weapons aura, 10% damage and 5% hard flux |
| Cohesion Field Emitter | `affinity_2`, outward | Non-Beam Energy Projectile Speed (10%), Non-Beam Energy Range (5%) | non-beam energy aura, 25% projectile speed and 10% range |
| Thermal Dispersal Field | `affinity_16`, outward | Energy Damage Resistance (3%) twice | energy damage taken aura, 5% reduced |
| Telemetry Uplink | `affinity_18`, outward | Missile Maneuverability (5%), Missile Hitpoints (5%) | missiles aura, 10% maneuverability and 10% hitpoints |
| Field Coil Array | `affinity_24`, outward | Flux Reservation Efficiency (8%), Aura Area of Effect (8%) | 12% reservation efficiency, 10% increased area of effect |
| Cold Reserve Banks | `affinity_6`, inward | Flux Reservation Efficiency (5%) twice | 10% reservation efficiency, 10% flux dissipation |
| Reactor Signal Tuning | `affinity_7`, outward | Flux Reservation Efficiency (8%), Aura Area of Effect (8%) | 12% reservation efficiency, +200 area of effect |
| Tuned Projector Housings | `affinity_10`, outward | Aura Effect (5%) twice | 10% reservation efficiency, 15% increased aura effect |

Reactor and Bridge hull items can also roll `FLUX_RESERVATION_EFFICIENCY_PERCENT` (prefix Partitioned), `AURA_AREA_OF_EFFECT_PERCENT` (suffix of the Halo) and `AURA_EFFECT_PERCENT` (suffix of Resonance).

## Unique aura items

Twelve unique hull items in the general drop pool, each in the socket that matches its stats: Discipline and Clarity in the Reactor; Anger, Wrath, Hatred and Prismatic Cascade Emitter in the Weapon Mount; Networked Fire Control in the Bridge; Cohesion Field Emitter in the Shield Generator; Determination in the Armor Plating; Vitality in the Crew Quarters; Haste in the Engine Room; Grace in the Phase Coil. Discipline, Anger, Wrath, Hatred, Clarity, Determination, Haste and Grace reserve 25% and Vitality 15%; these nine share the Prismatic Cascade Emitter starburst recoloured per aura and have blank descriptions the user will write. Networked Fire Control, Prismatic Cascade Emitter and Cohesion Field Emitter are the former wheel notables, reserve 10%, use their circular node icons and have no flavour yet.

| Item | Line |
|---|---|
| Discipline | Nearby allies gain 3/6/9/12% increased flux capacity. |
| Anger | Nearby allies' ballistic and energy weapons add 7/14/21/28 high explosive damage per second. This damage is scaled by the weapon's base DPS. |
| Wrath | Nearby allies' ballistic and energy weapons add 1 to 10/20/30/40 kinetic damage per second. This damage is scaled by the weapon's base DPS. |
| Hatred | Nearby allies' weapons deal extra fragmentation damage equal to 5/10/15/20% of each hit's damage. |
| Networked Fire Control | Nearby allies gain 5/10/15/20% increased ballistic weapon damage. Nearby allies gain 5/10/15/20% increased ballistic weapon projectile speed. |
| Prismatic Cascade Emitter | Nearby allies gain 5/10/15/20% increased beam weapon damage. Nearby allies deal 3/6/9/12% of their beam weapon damage to shields as hard flux. |
| Cohesion Field Emitter | Nearby allies gain 12/24/36/48% increased non-beam energy weapon projectile speed. Nearby allies gain 5/10/15/20% increased non-beam energy weapon range. |
| Clarity | Nearby allies gain 4/8/12/16% increased flux dissipation. |
| Determination | Nearby allies gain 2.5/5/7.5/10% reduced armor damage taken. |
| Vitality | Nearby allies gain 5/10/15/20% reduced hull damage taken. |
| Haste | Nearby allies gain 2.5/5/7.5/10% increased top speed. Nearby allies gain 2.5/5/7.5/10% increased maneuverability. |
| Grace | Nearby allies gain 5/10/15/20% reduced phase cloak activation cost. Nearby allies gain 5/10/15/20% reduced phase cloak upkeep. |

Every weapon size adds the same amount. A shot's share is the damage per second times the weapon's base seconds between shots (damage per shot over damage per second), capped at 2 seconds. Beams add the per-second amount to their own damage per second. Missiles get no added damage but do gain Hatred's fragmentation. Wrath rolls a fresh value on every hit, with the low end fixed at 1.

Three unique Bridge items change auras instead of granting one, and reserve nothing themselves:

| Item | Lines |
|---|---|
| Supreme Ego | 100% reduced flux reservation efficiency. 50% increased effect of auras from this ship. |
| Champion of the Cause | 20% increased flux reservation efficiency. 15% increased effect of auras from this ship. |
| Sovereignty | 50% increased area of effect of auras from this ship. 20% increased flux reservation efficiency. |

The unique Armor Plating item The Golden Rule turns a Midline ship into an escort: for every 5 Midline Affinity it grants 1% increased flux reservation efficiency and 1% reduced non-point-defense weapon damage. The damage line is `NON_POINT_DEFENSE_WEAPON_DAMAGE_PERCENT` (`NonPointDefenseDamageListener`, skipping weapons with the PD or PD_ONLY hint, which includes weapons a node reclassified as point defense).

The added and extra damage joins the hit through the hit mix, so it lands as one hit. Weapon damage bonuses and increased damage of its own type scale it, and the target takes it with that type's shield, armor and hull multipliers.

## Steps

1. Done. Aura registry: `Aura` (id and main effects) and `AuraReservations` (CSV loading, loaded in `ExiledSectorModPlugin.onApplicationLoad`) in `exiledsector-core` `skills/skilleffect/aura`; `AuraReservationsTest`.
2. Done. `FluxReservation` (same package) sums the shares and applies one `modifyMult` under `exiledSector_fluxReservation`, called from `SkillTreeHullMod.applyResolved` after every tree, item and hull mod effect is applied; `FluxReservationTest`.
3. Done. `EntropyProjectorListener` extends `AuraSourceListener`; aura range widens its target search (the chain hop keeps its own range) and aura effect scales each arc's damage.
4. Done. `AURA_EFFECT_PERCENT` and `AURA_AREA_OF_EFFECT_PERCENT` in `AuraSkillEffect`, read in `AuraSourceListener` (`strength`, `auraRange`); each field takes its source's range. Tests in each field's test class, plus `DisabledEnemyDamageFieldTest`.
5. Done. Strings in `data/strings/exiledSector/core` (effects, `aura.fluxReserved`) and `skillTree` (`summary.fluxReserved`); descriptions in `AuraSkillEffect`, summary total in `SkillTreeBonusSummary` and `ShipTreeSummaryRenderer`; `AuraDescriptionTest`.
6. Done. Aura magnitudes raised in `skill_types.json` (no aura node had a flux capacity penalty).
7. Done. `docs/docs.md` "Auras" under Skill tree.
8. Done. Area of effect: `AURA_AREA_OF_EFFECT_FLAT` and the renamed `AURA_AREA_OF_EFFECT_PERCENT` in `AuraSkillEffect`, read in `AuraSourceListener.auraRange`; `AuraDescriptionTest`, the field tests.
9. Done. Shared stat auras: `SharedStat` (the nine stats and how each applies), `SharedStatAuraListener` and `SharedStatAuraField` in `skills/skilleffect/aura`, beam hard flux through `BeamHardFluxListener.grant`; registered in `Aura`, rows in `aura_reservation.csv`; `SharedStatAuraFieldTest`.
10. Done. The nine wheels above in `ship_skill_tree.json`, their types in `skill_types.json`, and the reactor modifiers in `item_modifiers.csv` and the `reactor_regulator` pools.
11. Done. Unique Bridge auras: `SharedStat` `FLUX_CAPACITY`, `ADDED_HIGH_EXPLOSIVE_DAMAGE`, `ADDED_KINETIC_DAMAGE` and `EXTRA_FRAGMENTATION_DAMAGE`; the hit side in `AuraHitDamageListener` (flat adds through `HitMix.Hit.addDamage`, extra damage through `gainDamage`); strikecraft coverage in `SharedStatAuraField`, `AuxiliaryScreenField`, `HarmonicTuningField`, `RateOfFireAuraField` and `MalfunctionAuraField` (blacklisted auras keep ships-only checks); rows in `aura_reservation.csv`, `item_modifiers.csv` and `hull_items.csv`. Tests in `AuraHitDamageListenerTest`, `SharedStatAuraFieldTest`, `HitMixTest`, `HitConversionsTest` and `MixedHitBlenderTest`.
12. Done. Hull size scaling: `AuraHullScale` (multipliers and the slash text), `AuraSourceListener.hullScaledStrength` read by every scaled listener, slash values in `AuraSkillEffect`; magnitudes rebased to frigate values in `skill_types.json` and `item_modifiers.csv`. The three wheels removed from `ship_skill_tree.json` and `skill_types.json`, their notables added as `unique_networked_fire_control`, `unique_prismatic_cascade_emitter` and `unique_cohesion_field_emitter` in `hull_items.csv` with their modifiers in `item_modifiers.csv`. `AuraHullScaleTest`.
13. Done. Clarity, Determination, Vitality and Haste: `SharedStat` `FLUX_DISSIPATION`, `ARMOR_DAMAGE_TAKEN`, `HULL_DAMAGE_TAKEN`, `TOP_SPEED` and `MANEUVERABILITY`, their effects in `AuraSkillEffect` and auras in `Aura`; rows in `aura_reservation.csv`, `item_modifiers.csv` and `hull_items.csv`. Tests in `SharedStatAuraFieldTest`.
14. Done. Grace: `SharedStat` `PHASE_CLOAK_ACTIVATION_COST` and `PHASE_CLOAK_UPKEEP_COST`, the Phase Coil item and its rows. Tests in `SharedStatAuraFieldTest`.
15. Done. Supreme Ego, Champion of the Cause and Sovereignty: rows in `item_modifiers.csv` and `hull_items.csv`; negative efficiency multiplies the share in `FluxReservation.share`. Tests in `FluxReservationTest`.
