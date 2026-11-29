# Flux reservation

Status: steps 1-10 built. The new wheels are placed in the core volume; their flavour awaits approval. All magnitudes are placeholders.

Flux capacity works as the ship's mana pool. Auras become stronger than they are today, and each one reserves a share of the ship's flux capacity instead of a plain flux capacity penalty. New nodes raise aura effect and aura area of effect, and make reservation cheaper.

## Decisions

- Reservation is paid once per aura. A ship pays an aura's base reservation while it has any magnitude of that aura's main effect. Nodes that strengthen the same aura add nothing to the cost, and refining effects (such as an area of effect bonus for one aura) never reserve.
- Enemy auras reserve too, as curse auras do under Blasphemy. Every standing effect that the ship projects onto other ships in a radius counts as an aura, buff or debuff.
- Proximity bonuses the ship itself gets (escort, formation speed, Panoptic Mesh), effects triggered by nearby destruction, and one-off support effects (shield damage sharing, hull damage ally repair, sacrifice) are not auras and never reserve.
- Integrating a node never adds reservation. An integrated block may strengthen its aura or add a second main effect of the same aura, never a new reserving aura (`AuraNodeRulesTest`).
- An aura with an equivalent hullmod never reserves (Entropy Projector, from the Adaptive and Abyssal Entropy Projector nodes). Nodes that stand in for a hullmod can't carry a reserving aura (`AuraNodeRulesTest`).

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

The two d-mod effects are one aura, so Sanctified Scars costs the same integrated or not. Every reserving aura reserves 10% for now (placeholder).

Harmonic Tuning has no radius, so aura area of effect does nothing for it. Its "does not stack" rule stays.

## Reservation

1. Each aura's base reservation is a percent of flux capacity, read from `data/config/exiledSector/aura_reservation.csv` (`aura`, `percent`), merged across mods. Auras are defined in code, so other mods can retune the shipped auras' percents; a row naming an unknown aura is skipped with a warning.
2. Reserved share for one aura = `base / (1 + efficiency / 100)`, where efficiency is the ship's summed `FLUX_RESERVATION_EFFICIENCY_PERCENT`. Efficiency divides the cost and never reaches zero.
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

Reactor hull items can also roll `FLUX_RESERVATION_EFFICIENCY_PERCENT` (prefix Partitioned), `AURA_AREA_OF_EFFECT_PERCENT` (suffix of the Halo) and `AURA_EFFECT_PERCENT` (suffix of Resonance).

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
