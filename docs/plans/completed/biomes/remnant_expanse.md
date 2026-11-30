# Remnant Expanse modifiers

Hull items dropped in Remnant Expanse systems can carry a Remnant Expanse modifier. The biome is Remnant space, so its set is about networked machines and machine precision: bonuses from nearby allies, fortress shields, and critical strikes on the Fire Control Suite, Command Suite, Specialist Crew, Phase Coil Array and Armor Plate.

Status: built 2026-11-04. The framework is built (`../anomalies/abyssal_rift.md`, Biome modifiers): rows in `item_modifiers.csv` ending `_REMNANT_EXPANSE`, mapped in `biome_modifiers.csv`, reserved at item load and granted to 30% of hull items dropped here, picked by each row's `weight` when a part has several. Values are placeholders, and the effect lines are settled when built, after checking how each effect stacks (`docs/tooltip_wording.md`).

## Modifiers

| Item | Name | Effect | Placeholder | Theme |
|---|---|---|---|---|
| Command Suite | Predictive (prefix), weight 500 | `CRITICAL_STRIKE_CHANCE_PERCENT` | 15-25% | Remnant targeting cores |
| Command Suite | Hair-trigger (prefix), weight 250 | `CRITICAL_STRIKE_CHANCE_PERCENT` and `WEAPON_MALFUNCTION_PERCENT` | 25-35% and 7-10% | overclocked targeting |
| Command Suite | Opportunist (prefix), weight 250 | new: `CRITICAL_STRIKE_CHANCE_AGAINST_HELPLESS_SHIP_FLAT` | +5-8% | Remnant hunting doctrine |
| Specialist Crew | of Ruthlessness (suffix) | `CRITICAL_STRIKE_MULTIPLIER_PERCENT` | 15-25% | crews who learned from Remnant |
| Drive Assembly | Lattice (prefix) | new: increased top speed per nearby allied ship | 2% per ship within 1000 su, up to 10% | formation flight |
| Reactor Regulator | of the Nexus (suffix) | new: dissipation clears hard flux while shields are up | 10-15% of flux dissipation | Remnant shield tech |
| Fire Control Suite | of Marksmanship, of Precision, of Lock-on, of Terminal Guidance (suffixes), weight 250 each | new: `<WEAPON TYPE>_CRITICAL_STRIKE_CHANCE_FLAT` | +2-4% with ballistic, non-beam energy, beam or missile weapons | Remnant fire solutions |
| Fire Control Suite | of Lethality (suffix), weight 500 | new: `CRITICAL_STRIKE_MULTIPLIER_FLAT` | +5-10% | Remnant fire solutions |
| Fire Control Suite | Arcing (prefix), weight 100 | new: `CRITICAL_STRIKE_EMP_PERCENT`, a share of a critical strike's damage dealt again as EMP | 10-20% | crits discharge into the hull |
| Shield Emitter | Fortress-tuned (prefix) | new: reduced shield damage taken while not firing, tapering in and out | 5-10%, over 3 s each way | the Fortress Shield |
| Phase Coil Array | of the Ambush (suffix) | new: `PHASE_EXIT_CRITICAL_STRIKE_CHANCE_PERCENT` | 40-60% for 3 s after leaving phase | strike from phase |
| Launch Assembly | Swarm-linked (prefix) | new: fighter damage per nearby friendly fighter | 2% per fighter within 500 su, up to 20% | drone swarms |
| Armor Plate | of Bracing (suffix) | new: `CRITICAL_STRIKE_EXTRA_DAMAGE_TAKEN_PERCENT`, scaling the bonus damage of critical strikes taken | 15-25% less | Remnant-hardened plating |

Lattice counts allied ships only, never fighters, drones or modules.

Redone 2026-11-30 for critical strikes (framework in `weapon.CriticalHits`). Relay-linked was retired with its effect, and old Relay-linked items load as Predictive. Four rows moved to other biomes with new names, aliased in `modifier_id_aliases.csv`: Ion-patterned became Storm-patterned (Storm Belt Fire Control Suite), of the Expanse became of the Rift (Abyssal Rift Specialist Crew), of the Relay moved to the Collapsed Reach Phase Coil Array, and Self-mending became of Annealing (Furnace Armor Plate).

Fortress-tuned: the reduction climbs to full over 3 s while none of the ship's weapons fire, and falls to nothing over 3 s once any fires. Of the Nexus: a share of the ship's flux dissipation applies to hard flux while its shield is up, as vanilla's hard-flux dissipation fraction does.

Arcing queues its EMP as a late hit (`EmpOnlyHits`) at the hit point, and only for hits that land on hull or armor. Opportunist counts a target as helpless through `HelplessShipDamageListener.isHelpless`. Bracing scales the crit's bonus damage, not the hit, so it does nothing against a hit that does not crit.

## Build order

1. [x] The nine rows in `item_modifiers.csv` and `biome_modifiers.csv`, with strings (en and zh_CN). Built: rows ending `_REMNANT_EXPANSE`; the crew row reuses `HIGH_TECH_AFFINITY_FLAT`.
2. [x] The new effects, each in its ship part's `skilleffect` package with tests, and the nav rating `AffinityScaling` row with its step of 50. Built: `TOP_SPEED_PERCENT_PER_NEARBY_ALLY` (`aura.FormationSpeedListener`), `HARD_FLUX_DISSIPATION_PERCENT` (`flux`, percentage points on vanilla's hard flux dissipation fraction), `EMP_DAMAGE_MULT` (`weapon.EmpDamageListener`, through `HitDamageRestorer.scaleEmpForThisHit`), `HOLD_FIRE_SHIELD_DAMAGE_REDUCTION_PERCENT` (`shield.HoldFireShieldListener`), `STRIKECRAFT_WEAPON_DAMAGE_PERCENT_PER_NEARBY_STRIKECRAFT` (`fighter.SwarmLinkListener`), `UNHIT_ARMOR_REGEN_PERCENT` (`defense.UnhitArmorRegenListener`) and `NAV_RATING_PER_HIGH_TECH_AFFINITY` (`SpecialSkillEffect`, `AffinityScaling.NAV_RATING_STEP`).
3. [x] `docs/docs.md` for the shared target, the shield taper and the armor repair's flux cost and limits. Built: the Remnant Expanse modifiers section.
4. [x] The critical strike rows, the moved rows and the `weight` column. Built: `weapon.CriticalHitStatEffect` (the flat crit stats), `CRITICAL_STRIKE_EMP_PERCENT` (`onhit`), `CRITICAL_STRIKE_EXTRA_DAMAGE_TAKEN_PERCENT` (`defense`), `PHASE_EXIT_CRITICAL_STRIKE_CHANCE_PERCENT` (`phase.PhaseExitCritListener`), weighted picks in `BiomeModifiers` and `ForgeInfusions`.

## Decisions

- Self-mending costs 1 hard flux per armor point restored (`UnhitArmorRegenListener.HARD_FLUX_PER_ARMOR`), and each tick's repair is cut to the flux room left, so it never overloads the ship.
- Swarm-linked counts allied strikecraft from any carrier, never ship-system drones, and raises the strikecraft's weapon damage (summed with its other weapon damage sources).
