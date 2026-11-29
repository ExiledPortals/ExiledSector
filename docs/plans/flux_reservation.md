# Flux reservation

Status: steps 1-7 built on `flux-reservation`; the new nodes await approval and placement. All magnitudes are placeholders.

Flux capacity works as the ship's mana pool. Auras become stronger than they are today, and each one reserves a share of the ship's flux capacity instead of a plain flux capacity penalty. New nodes raise aura effect and aura range, and make reservation cheaper.

## Decisions

- Reservation is paid once per aura. A ship pays an aura's base reservation while it has any magnitude of that aura's main effect. Nodes that strengthen the same aura add nothing to the cost, and refining effects (such as a range bonus for one aura) never reserve.
- Enemy auras reserve too, as curse auras do under Blasphemy. Every standing effect that the ship projects onto other ships in a radius counts as an aura, buff or debuff.
- Proximity bonuses the ship itself gets (escort, formation speed, Panoptic Mesh), effects triggered by nearby destruction, and one-off support effects (shield damage sharing, hull damage ally repair, sacrifice) are not auras and never reserve.

## Auras

| Aura | Main effect | Targets |
|---|---|---|
| Auxiliary Screen | `SMALLER_ALLY_DAMAGE_TAKEN_MULT` | allies |
| D-mod armor aura | `ALLY_ARMOR_DAMAGE_TAKEN_PERCENT_PER_DMOD` | allies |
| D-mod speed aura | `ALLY_TOP_SPEED_PERCENT_PER_DMOD` | allies |
| Repair Coordinator | `REPAIR_COORDINATOR_ARMOR_PERCENT` | allies |
| Harmonic Tuning | `ALLY_SHIELD_AND_PHASE_UPKEEP_PERCENT` | fleet, no radius |
| Terrifying Presence | `TERRIFYING_PRESENCE_ACCURACY_PENALTY_PERCENT` | enemies |
| Rate of fire aura | `RATE_OF_FIRE_AURA_MULT` | enemies |
| Disabled enemy damage | `DISABLED_ENEMY_DAMAGE_TAKEN_PERCENT` | enemies |
| Malfunction aura | `MALFUNCTION_AURA_PERCENT` | enemies |
| Gravity Drag | `GRAVITY_DRAG_TIMEFLOW_MULT`, `GRAVITY_DRAG_PHASED_TIMEFLOW_MULT` | enemies |
| Entropy Projector | `ENTROPY_PROJECTOR_ARCS_FLAT` | enemies |

The two d-mod auras share one listener and field. They stay separate auras with their own reservation, since a ship can take either alone.

Harmonic Tuning has no radius, so aura range does nothing for it. Its "does not stack" rule stays.

## Reservation

1. Each aura's base reservation is a percent of flux capacity, read from `data/config/exiledSector/aura_reservation.csv` (`aura`, `percent`), merged across mods. Auras are defined in code, so other mods can retune the shipped auras' percents; a row naming an unknown aura is skipped with a warning.
2. Reserved share for one aura = `base / (1 + efficiency / 100)`, where efficiency is the ship's summed `FLUX_RESERVATION_EFFICIENCY_PERCENT`. Efficiency divides the cost and never reaches zero.
3. The ship's shares are summed, clamped to a maximum (placeholder 80%), and applied as one `modifyMult(1 - total)` on flux capacity under a single mod id. A multiplier comes after every flat and percent source, so the reservation is a share of the final capacity and capacity nodes still help.
4. It applies wherever the ship's stats are applied, so the refit screen shows the reduced capacity and combat uses it. Flux capacity is a live stat, so nothing needs rebuilding mid-combat.
5. Flux level is measured against the reduced capacity, so high-flux-level effects trigger sooner on a ship with many auras. That's intended synergy.

Reserved flux is not shown as locked hard flux: venting would clear it, and it would change shield and hard flux behaviour.

## Aura scaling

- `AURA_EFFECT_PERCENT` scales every aura's strength. It is read in `AuraSourceListener`, which every aura listener extends (Entropy Projector moves onto it first).
- `AURA_RANGE_PERCENT` scales every aura's radius through the per-source range overload of `AuraField.strongestPerShip`. The existing per-aura range effects (`TERRIFYING_PRESENCE_RANGE_PERCENT`, `SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT`) pool with it: flat first, then percent.
- Every aura description shows its range with the bonus applied, as Terrifying Presence and Auxiliary Screen already do.

All three new effects live in the `aura` part, since they only matter for auras.

## Tooltip lines (drafts)

| Line |
|---|
| `<bad>15%</bad>` of flux capacity is reserved. (appended to each aura's main effect) |
| `<good>20%</good>` increased flux reservation efficiency |
| `<good>20%</good>` increased effect of auras from this ship |
| `<good>20%</good>` increased range of auras from this ship |

The ship summary shows the total reserved share: "This ship's auras reserve `<bad>35%</bad>` of its flux capacity."

## Node suggestions (drafts, not placed in any tree)

| Node |
|---|
| **Aura Effect** (small)<br>10% increased effect of auras from this ship. |
| **Aura Range** (small)<br>15% increased range of auras from this ship. |
| **Flux Reservation Efficiency** (small)<br>15% increased flux reservation efficiency. |
| **Broadcast Amplifiers** (notable)<br>20% increased effect of auras from this ship.<br>15% increased range of auras from this ship.<br>Integrated: 25% increased effect, 20% increased range. |
| **Partitioned Flux Banks** (notable)<br>40% increased flux reservation efficiency.<br>10% reduced range of auras from this ship.<br>Integrated: 50% increased flux reservation efficiency, 10% reduced range. |

## Steps

1. Done. Aura registry: `Aura` (id and main effects) and `AuraReservations` (CSV loading, loaded in `ExiledSectorModPlugin.onApplicationLoad`) in `exiledsector-core` `skills/skilleffect/aura`; `AuraReservationsTest`.
2. Done. `FluxReservation` (same package) sums the shares and applies one `modifyMult` under `exiledSector_fluxReservation`, called from `SkillTreeHullMod.applyResolved` after every tree, item and hull mod effect is applied; `FluxReservationTest`.
3. Done. `EntropyProjectorListener` extends `AuraSourceListener`; aura range widens its target search (the chain hop keeps its own range) and aura effect scales each arc's damage.
4. Done. `AURA_EFFECT_PERCENT` and `AURA_RANGE_PERCENT` in `AuraSkillEffect`, read in `AuraSourceListener` (`strength`, `auraRange`); each field takes its source's range. Tests in each field's test class, plus `DisabledEnemyDamageFieldTest`.
5. Done. Strings in `data/strings/exiledSector/core` (effects, `aura.fluxReserved`) and `skillTree` (`summary.fluxReserved`); descriptions in `AuraSkillEffect`, summary total in `SkillTreeBonusSummary` and `ShipTreeSummaryRenderer`; `AuraDescriptionTest`.
6. Done apart from placement. Aura magnitudes raised in `skill_types.json` (no aura node had a flux capacity penalty); the new skill types above are in `skill_types.json` but in no tree.
7. Done. `docs/docs.md` "Auras" under Skill tree.
