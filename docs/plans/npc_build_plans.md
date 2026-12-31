# NPC build plans

Status: steps 1, 2, 4 to 8, 10 and 11 are built and step 3 partly; step 9 is open. Follows `npc_fleet_pipeline.md` and changes how its steps 1 to 3 choose a ship's direction.

A levelled elite fleet should read as one game plan, and every ship in it should follow one build plan of its own. Meeting a Lion's Guard gaze battery should mean meeting beam ships: capital anchors with long beams, short-range High Intensity Laser ships on Safety Overrides, graviton escorts with missile spike. A Persean coalition carrier fleet should be carriers swarming with Pilums, bombers and strikecraft, held up by strong-shield line holders with point defense. A Luddic bulwark should be ballistic monstrosities like the Invictus behind armoured ballistic escorts. Within a ship, its plan decides the weapon groups it mounts, the range it fights at, the tree nodes it takes and its officer's skills, so they all amplify the same weapons.

Plans belong to elite fleets only. Every other fleet follows its faction's vanilla data. Weapon, wing and node variety stays, inside each ship's plan.

## Where the pipeline is today

The last cohesion report (`cohesion_report.txt`, regenerated with ships following their plan slots in 0dc24a3a0) still measures the old themes forced on FACTION fleets, before elite fleets, weapon weights and the uncapped build quality. It is stale until the next regeneration, and these are its numbers, ours against the same hulls on vanilla autofit:

| Plan | Fleet DP on ships whose largest group the plan names | With line holders | Twin | Twin with line holders |
|---|---|---|---|---|
| siege_line | 48% | 85% | 63% | 92% |
| breaching_squadron | 41% | 41% | 63% | 63% |
| black_ops_detachment | 94% | 94% | 52% | 52% |
| experimental_research_flotilla | 64% | 64% | 52% | 52% |
| hammerfall_group | 45% | 45% | 45% | 45% |
| stonewall | 0% | 90% | 0% | 64% |
| gaze_battery | 22% | 22% | 12% | 12% |
| fighter_swarm | 34% | 34% | 34% | 41% |
| sniper_squadron | 6% | 50% | 14% | 36% |
| raider_pack | 0% | 0% | 0% | 0% |
| bloodhounds | 16% | 16% | 44% | 44% |

Per ship, dedication to one weapon group is 67 to 97% against the twin's 67 to 81%, and fleet concentration 45 to 88% against 43 to 88%. What still holds the plans back:

- A slot could only pick weapons its faction knows, so a faction with few hulls or weapons for the slot's group (the Diktat's beams) filled the slot's mounts with what it had. Elite plans' weapon weights could add missing weapons, but no shipped plan uses them any more: buildarounds decide the weapons.
- Some plans name no weapon group (stonewall, raider_pack), so only their line holder roles count.
- Missile racks make many small hulls missile-led, which pulls bloodhounds's realisation under the twin's.

## Elite plans, slots, Ship Builds and buildarounds

An elite plan is a short list of plan slots plus the fleet-wide parts of the elite fleet's identity. Each slot is a kind of ship the fleet wants:

- its target share of the fleet's DP, filled first, which may be marked optional;
- the Ship Builds it draws from, each ship taking the one that suits its hull best;
- extra tree focus tags and officer skills on top of the Ship Build's;
- optionally a buildaround every ship in the slot must meet.

A Ship Build is a reusable kind of ship, independent of plan and faction: which hulls may take it (hull sizes and the hull facts it needs: weapon slot capacity for its main group, fighter bays, a shield, phase), its main weapon group and complement groups, its range band, its role and job, its damage needs (what counts as its pressure, its spike and its finisher), and its tree focus and officer skills. Several slots and plans share one Ship Build.

A buildaround is a named rule set, shared by any number of slots: the tree nodes every ship takes before anything else, the fighter wings it carries, the captain personality, and the weapon ordnance shares it must reach. Its rules are hard for the whole slot. A hull that can't meet them never joins the slot and goes to another one, and a plan only rolls for a faction with a hull able to meet the buildaround of every slot with a target share that isn't optional. Safety Overrides and Converted Hangar come only from a buildaround that requires them.

The weapon groups are the cohesion report's: beam, non-beam energy, ballistic, missile, strikecraft. A Ship Build's complement is what it may mount beside its main group, such as missiles for spike on a beam ship.

An elite plan only uses hulls its faction knows. It hands the hulls the faction rolled out to its slots and swaps ships for other hulls of that faction where a slot is short of its target share or a ship fits no slot. An elite fleet's identity and power come from its weapons, its trees, its officers, its elite ships and the uncapped build quality.

### Data

`data/config/exiledSector/npc_elite_plans.csv`, one row per elite plan:

| Column | Holds |
|---|---|
| plan | plan id, which also names its slots in `npc_build_plans.csv` and its fleet name (`npcElitePlan.name.<plan>`) |
| tech | the plan's place on the tech line, 0 (low tech) to 100 (high tech): every market faction within 20 of it can roll the plan, all of a faction's plans equally often. Every plan needs one: a plan without a valid tech is skipped |
| weapon_weights | weapons with weights: the plan's weapons lean by weight, a weapon its faction doesn't know joins what the fleet can fit, and a weight of 0 keeps a weapon out |
| roles | role weights for ships without a slot |
| weapon_bias | weapon tags the palette leans to for ships without a slot |
| tree_focus | the commander's and unslotted ships' tree focus |
| officer_skills | the commander's skills |
| splash_chance | 0 to 1, how often each ship swaps in a weapon or wing its faction doesn't know, replacing the fleet's splash rate |
| auras | aura hull items with weights the plan's aura ships roll from; which ships those are is set per buildaround |
| note | free text |

The old `safety_overrides` column is gone: nothing read it once slots took Safety Overrides from their buildaround.

`data/config/exiledSector/npc_slots.csv`, one row per slot. A slot is defined once, and every plan that places it gets the same slot with its own share:

| Column | Holds |
|---|---|
| slot | slot id |
| builds | the Ship Builds the slot draws from |
| tree_focus | theme tags and NPC tags with weights, added to the Ship Build's |
| officer_skills | skills with weights, added to the Ship Build's |
| buildaround | buildaround ids with weights, blank for none |
| prefers_speed | yes makes the slot favour faster hulls: each hull's score is multiplied by its base top speed over 100, so the fastest hulls a faction has fill it first and slower ones still qualify; blank or no for none |
| note | free text |

`data/config/exiledSector/npc_build_plans.csv`, one row per slot an elite plan places:

| Column | Holds |
|---|---|
| plan | elite plan id |
| slot | a slot from `npc_slots.csv`, at most once per plan |
| share | target DP share, such as `0.4`, followed by `optional` when the plan may still roll for a faction with no hull for the slot (`0.1 optional`), or `rest` for the one slot per plan that takes what the others leave |
| note | free text |

`data/config/exiledSector/npc_ship_builds.csv`, one row per Ship Build:

| Column | Holds |
|---|---|
| build | Ship Build id |
| hulls | hull sizes, and needs such as `bays`, `carrier` (the game's own carrier hint: a Condor or a Legion, but not a one-bay Anubis), `shield`, `phase`, `energy_slots` or `ballistic_slots`, each ruled out with `no_` |
| main | main weapon group |
| complement | complement groups |
| range | close, mid or long |
| role | an `npc_roles.csv` role |
| job | an `npc_jobs.csv` job |
| pressure | the groups that count as its flux pressure |
| spike | the groups that count as its spike |
| finisher | the groups that count as armour cracking, or none |
| tree_focus | theme tags and NPC tags with weights |
| officer_skills | skills with weights |
| note | free text |

`data/config/exiledSector/npc_buildarounds.csv`, one row per buildaround:

| Column | Holds |
|---|---|
| buildaround | buildaround id |
| nodes | node types every ship takes first, any number of them. Brackets set conditions: hull sizes (`escort_package (destroyer, cruiser)`), `if eligible` (required only on hulls that can take the node, never turning the others away) and `integrated` (the ship also integrates it). Node types joined with `\|` need only one: the ship takes the one nearest its root that its hull can take, and holding any counts. `chance 0.5` makes only that share of ships take the node, rolled per ship, never turning a hull away. `optional` takes the node only once the ship holds every other node of the buildaround, after them, never turning a hull away. `if beam_third` takes the node only on ships holding that ship fact (the fact ids of `npc_node_tags.csv`) once their weapons are fitted, never turning a hull away. `if shield_hull`, `if armour_hull` and `if phase_hull` go by the hull: phase hulls, then hulls without a shield or whose armour beats their shield efficiency, both against the median of their size and whatever the shield arc (`NpcLayerBalance.mainLayer`), then the rest. These nodes count towards the node budget, and the ship's tree takes that layer as its defence layer |
| wings | fighter wings every ship carries, each in at least one bay. One of them may be marked `(every bay)`, as in `dagger_wing (every bay)`: it fills every bay that isn't built in, apart from one for each other listed wing, and `wing_role` stays blank |
| personality | the captain personality of every ship, officers included |
| officer_skills | officer skills every officer in the slot takes first and makes elite first |
| weapons | ordnance shares as `property>=share` or `property<=share`; properties joined with `+` must all match and `(a\|b)` needs any one |
| lean | weapon_bias tags with weights the palette leans to, without a share |
| tree_focus | theme tags and NPC tags with weights, added to the Ship Build's and the slot's |
| affinity | high_tech, midline or low_tech: every choice node takes that tech level's option |
| hulls | hull sizes the buildaround takes, blank for any; other hulls in the slot roll another buildaround |
| root | high_tech, midline or low_tech: every ship starts its tree from that root, whatever its design type |
| wing_role | a wing role (assault, bomber, fighter, interceptor, support): every bay not built in carries wings of that role, the first one fitted or the faction's highest tier one |
| d_mods | 0 to 5: every ship ends its fit with exactly that many d-mods, vanilla picking the ones added; blank leaves the fleet's own |
| preferred_hull_mods | hull mods (such as rugged) that make a hull with one built in a likelier pick for the slot and for this buildaround, without turning other hulls away |
| critical_strike_chance | 0 to 100: the base critical strike chance every ship gets on all weapons; their trees then favour critical strike nodes |
| aura_count | 0 to 3: how many auras each aura ship carries; never on a buildaround that requires Safety Overrides |
| aura_ships | how many ships per fleet carry the auras, largest first, 1 when blank; the others follow the buildaround without auras |
| auras | aura hull items with weights this buildaround rolls from instead of the elite plan's |
| note | free text; the first row documents the syntax |

Weapon rule properties are the weapon groups (ballistic, energy, non_beam_energy, beam, missile and non_beam), the range bands (close, mid, long), range thresholds (over_ followed by a base range, as in over_700, for weapons whose base range is above it), the damage types (kinetic, high_explosive, fragmentation, energy_damage; energy alone is the weapon group), emp for weapons whose EMP per second is at least twice their damage per second, missile guidance (torpedo for strike missiles without tracking such as the Reaper and Hammer, guided for anything that tracks at all, good_tracking for missiles that aim themselves such as the Harpoon but not the Sabot), shield_spike for how much shield damage one volley deals (kinetic and energy weapons only, ranked among weapons of the same size, with soft flux counted at a quarter, and set by hand in `npc_weapon_overrides.csv` for scripted weapons) and the weapon axes (burst, sustain, shield_pressure, armour_cracking, disable, point_defense, range, strike).

Weapon weights may add weapons a faction doesn't know, but never Superweapons Arsenal content: an added weapon passes the same stops as a splash (`NpcSplashStops`), stays within the fleet's splash tier cap, and a fleet whose splashes are forbidden adds nothing. No shipped plan sets any weapon weights; they remain for modders. The editor round-trips all four files, and `ModEditorDataTest` pins their loaders.

## Who is elite

- Star Charts bosses are always elite, at the full boost, and keep their chart names. Regular chart fleets are never elite and build at the uncapped quality as before.
- Bounty fleets are elite in proportion to their difficulty, so only the hardest get the full boost, and any elite bounty gets its full plan.
- Fleets of factions marked elite in `npc_fleet_rules.csv` (omega, threat, dweller and the Zea factions) are fully elite, but they hold no markets, so they get the boosts and no plan.
- Every other fleet is not elite: no plan, no elite boosts, its faction's build quality.

This is an interim rule for the sector. How elite fleets should spawn in the regular sector, beyond bounties and elite factions, is still open.

An elite fleet gets the old Elite NPC Fleets boosts at its elite share (bigger trees, more ships with trees, stronger node bonuses), the uncapped build quality, and an elite plan. Its plan is rolled once from its seed among the plans whose tech is within reach of its faction's and whose slots with a target share that isn't optional have a hull the faction knows. An ordinary fleet takes the plan's fleet name; a fleet with its own identity (a boss, a bounty, a named fleet) keeps its name. Saved fleets keep the plan, seed and quality they already have.

## Non-elite fleets follow the faction's vanilla data

A fleet that isn't elite has no plan and no slots. Its hulls, weapons and wings come from its faction's vanilla data through our inflater and splashes, and our trees and officers grow on top. A ship without a slot keeps the pipeline's behaviour from before plans: its focus from its stock variant, its role from its job, its tree from its faction focus.

## How an elite fleet gets its plan

1. At spawn, after the doctrine, pick the elite plan as above and store it with the fleet's seed.
2. When the fleet inflates, score every hull in the fleet against every slot's Ship Builds from fixed hull facts the pipeline already reads (`NpcHullFrame`, `NpcWeaponFamily.slotWeightIn`, `ShipProfile`, bays, shield and phase facts). A hull that can't mount enough of a build's main group scores zero there, and a hull that can't meet the slot's buildaround (`NpcBuildaroundFit`) never joins the slot, not even as overflow.
3. Fill each slot up to its target share, best-scoring hulls first by DP; the ship that reaches the target may take the slot past it. Spare ships go to the rest slot, or to the slot that scores them best when the rest slot can't take them. Before that, ships are swapped for stock variants of faction hulls: first to meet each target (the rest slot has none), then every ship no slot takes (civilian hulls too, never the flagship) for the fitting hull closest in DP for the slot with the most room, so no ship stays unslotted and fleet DP stays close.
4. Store the slot and Ship Build on the member as a variant tag (`exiledSector_npcPlanSlot:<plan>:<slot>:<build>`), as the Converted Hangar decision is stored, so the inflater, tree, officers and audit read the same plan.

The assignment uses the fleet's seed and is deterministic.

## What the slot drives

Everything below reads the ship's Ship Build within its slot.

- Weapons: the build's main group is the ship's focus family, replacing the stock variant's (`NpcWeaponStep.focusFamiliesOf`). A slot palette lean goes first in `NpcPaletteBiases`, ahead of the faction focus lean. Job gap fillers are limited to the build's complement. The build's range band feeds the range spread rule.
- Damage needs: the armament rules read the build's pressure, spike and finisher groups instead of the blanket rules. A beam build counts sustained beam fire as its pressure. A ballistic brawler build needs kinetic for pressure and HE for its finisher. A carrier build counts its bombers. The phase flux budget and capacitors first on phase hulls stay.
- Burst: the build's spike groups carry the burst want, so a beam build with missile spike values missile and Antimatter Blaster volleys.
- Role and job: taken from the build, so the tree's role focus and payoffs agree with the weapons.
- Tree: the build's, slot's and buildaround's `tree_focus` join the faction focus. Nodes for groups the build doesn't mount stay out, which the spill measure tracks.
- Officers: masteries and skills from the build's and slot's `officer_skills`.
- Splashes: a splash keeps to the build's main and complement groups.
- Buildaround: its required nodes come first in the tree (`NpcBuildaroundNodes`) and the ones marked integrated are integrated, its weapon shares join the armament rules and its lean the palette (`NpcBuildaroundLean`), its wings go into free bays (`NpcRequiredWings`), and its personality replaces the captain's. Safety Overrides and Converted Hangar come only from a buildaround that requires them.

## Plans for the three reference elite plans

Shares and tags are first guesses for review in the editor.

### gaze_battery

| Slot | Hulls | Share | Weapons | Range | Role / job | Tree and officers |
|---|---|---|---|---|---|---|
| beam_anchor | cruiser, capital with energy slots | 0.4 | beam; missile spike | long | artillery / anchor | beam, long_range, shield; gunnery_implants, energy_weapon_mastery |
| hil_brawler | destroyer, cruiser with energy slots | 0.15-0.3 | beam and non-beam energy | close | brawler / strike, Safety Overrides | beam, flux, close_range; energy_weapon_mastery, field_modulation |
| graviton_escort | frigate, destroyer, cruiser | 0.2 | beam for pressure; missile spike | mid | support / escort | beam, point_defense, shield; gunnery_implants, point_defense, field_modulation |
| ballistic_line | any hull without energy slots | rest | ballistic; point defense | mid | bastion / line | shield, point_defense, armour; field_modulation |

The Diktat's hull pool carries few energy slots, so the editor's hull check will show how much of a gaze battery can be beam ships at all.

### fighter_swarm

| Slot | Hulls | Share | Weapons | Range | Role / job | Tree and officers |
|---|---|---|---|---|---|---|
| carrier | bays | 0.35-0.55 | strikecraft (bombers and fighters); point defense | long | carrier / pure_carrier | strikecraft, fleet_support; helmsmanship, combat_endurance |
| strike_carrier | bays and missile slots | 0.1-0.25 | strikecraft; Pilum and other missile spike | long | missile / support | strikecraft, missile; missile_specialization |
| line_holder | shield, cruiser or destroyer (Monitor, Eagle, Champion) | 0.2-0.35 | ballistic; point defense | mid | bastion / line | shield, point_defense; field_modulation, point_defense |
| frigate_escort | frigate | rest | ballistic or energy; missile | mid | skirmisher / escort | mobility, point_defense; helmsmanship |

### stonewall

| Slot | Hulls | Share | Weapons | Range | Role / job | Tree and officers |
|---|---|---|---|---|---|---|
| ballistic_anchor | capital, cruiser (Invictus, Dominator, Eradicator) | 0.35-0.55 | ballistic; missile spike | mid | bastion / anchor | armour, hull, ballistic; impact_mitigation, ballistic_mastery |
| armoured_escort | destroyer, frigate | 0.25-0.45 | ballistic | mid | bastion / line | armour, hull, combat_readiness; damage_control, polarized_armor |
| missile_support | any with missile slots | 0-0.2 | missile; ballistic | mid | missile / support | missile, ammo; missile_specialization |
| pd_carrier | bays (Shepherd, Mora) | rest | strikecraft; point defense | long | carrier / pure_carrier | strikecraft, hull; combat_endurance |

## Plans for the other elite plans

One line per plan: its slots, main group first. Full rows go into the CSV and get reviewed in the editor.

- siege_line: ballistic artillery anchors (long), HE breaker cruisers (mid, ballistic with missile spike), carrier support, objective runners.
- breaching_squadron: kinetic and HE brawlers on Safety Overrides (close, ballistic), burst skirmisher frigates (close, ballistic with missile spike), armoured anchors.
- black_ops_detachment: phase strikers (energy burst, Antimatter Blasters, close), objective runners (frigates, phase hulls included, fastest first), shield line holders.
- experimental_research_flotilla: non-beam energy skirmishers on Safety Overrides (close) or flux scaling, beam escorts (mid), shield line holders.
- hammerfall_group: ballistic lancers (close, mobility, burst), armoured anchors, missile support.
- raider_pack: ballistic and energy raiders on pirate volume nodes (close, burst, hulls without fighter bays), missile raiders (spike), hangar raiders, raider carriers.
- bloodhounds: missile hunters (strike), fast ballistic skirmishers, a mobile anchor.
- sniper_squadron: sensor gunlines on League Sniper Training (long, ballistic and energy), long-range ballistic artillery, objective runners (0.1), shield line holders.
- daggerstorm: carrier hulls with Daggers in every bay (0.6), a frontline of ballistic and energy destroyers to capitals that aren't carriers (rest, about 0.3), objective runners (0.1).

## Buildarounds

Each buildaround and the slots that follow it. Required nodes in order; a volume node comes through its volume's wormhole anchor.

| Buildaround | Nodes | Other rules | Slots |
|---|---|---|---|
| lions_gaze_battery | Lion's Gaze, Advanced Optics, Integrated Targeting Unit | beam at least 50%, beam over 700 range at least 50% | experimental_research_flotilla.beam_escort, gaze_battery.beam_anchor and graviton_escort |
| scatter_overrides | Safety Overrides, High Scatter Amplifier | beam at least 50% | gaze_battery.hil_brawler |
| safety_overrides_brawler | Safety Overrides, Hardened Subsystems | close at least 50% | breaching_squadron.so_brawler, experimental_research_flotilla.pulse_skirmisher |
| cutthroat | Pick Off The Stragglers, Cheap Shots, Blood in the Water, Unstable Injector | | raider_pack.raider |
| unsafe_pirate | Safety Overrides, Hardened Subsystems, Freebooter's Charge, Blood in the Water | close at least 50% | raider_pack.raider |
| fluxer | Flux Generator, Flux Overdrive, Flux Coil Adjunct, Flux Distributor (integrated), Voltage Regulation System if beams are a third, Weapon Inhibitor if ballistics are half | missile at most 20%; aggressive | experimental_research_flotilla.pulse_skirmisher |
| converted_hangar | Converted Hangar | | raider_pack.hangar_raider |
| sensor_snipers | League Sniper Training, High Resolution Sensors | ballistic or energy at least 60%, missile at most 15% | sniper_squadron.sensor_gunline (long-range ballistic and energy gunlines, destroyer to capital) |
| hull_anchor | Reinforced Bulkheads, Field Repair Nanites | two auras on the largest ship | stonewall.ballistic_anchor |
| shunted_armour_brick | Shield Shunt, Heavy Armor, Armored Weapon Mounts | close at least 50% | breaching_squadron.armoured_anchor, hammerfall_group.armoured_anchor |
| mobile_slab | Heavy Armor, Auxiliary Thrusters, Nav Relay, Armored Weapon Mounts, Advanced Turret Gyros, Knight's Charge, Litany of the Fallen | | breaching_squadron.armoured_anchor, hammerfall_group.armoured_anchor |
| scarred_tank | Perseverance Through Faith, Sanctified Scars integrated, Heavy Armor, Armored Weapon Mounts, then Restriction Breeds Creativity once the others are held | cruiser and capital; 5 d-mods; leans ballistic; prefers hulls with Rugged Construction built in | breaching_squadron.armoured_anchor, hammerfall_group.armoured_anchor |
| pd_escort_carrier | Integrated Point Defense AI, Unified Targeting Core if eligible, Escort Package if eligible | Xyphos wing; point defense at least 30% | siege_line.carrier_support, stonewall.pd_carrier |
| missile_barrage | Torpedo Spec, Expanded Missile Racks, ECCM Package | missile at least 40% | hammerfall_group.missile_support, stonewall.missile_support, raider_pack.barrage_raider |
| telemetry_barrage | Torpedo Spec, Expanded Missile Racks, ECCM Package, Telemetry Uplink; on shield hulls Hardened Shields; on armour hulls Heavy Armor, Armored Weapon Mounts; on phase hulls Adaptive Phase Coils | cruiser and capital; missile at least 40% | hammerfall_group.missile_support, stonewall.missile_support |
| torpedo_skirmisher | XIV Torpedo Doctrine, Torpedo Spec, Expanded Missile Racks | torpedoes at least 10%, no missiles with tracking | breaching_squadron.burst_skirmisher |
| burst_salvo | Predictor Calibration, Weak Point Bracing, ECCM Package | tracking missiles that spike shields or have high burst at least 10%; 25% base critical strike chance | breaching_squadron.burst_skirmisher |
| martyr_fireship | Ludd's Light, Safety Overrides if eligible, Auxiliary Fuel Tanks | reckless; ballistic at least 60%, close at least 50% | none since the Martyr Host archetype was deleted |
| bolt_coherer_gunline | Modular Bolt Coherer, Particle Accelerator, Refracting Projectiles | non-beam energy at least 60% | black_ops_detachment.shield_line, experimental_research_flotilla.shield_line |
| storm_skirmisher | Ion Cascade, Ion Spill, Modular Bolt Coherer | non-beam energy EMP at least 50%; leans to disable weapons, so EMP missiles such as Sabots | experimental_research_flotilla.storm_skirmisher |
| lightning_beamer | Ion Cascade, Ion Spill, Advanced Optics | beam EMP at least 50%; leans to disable weapons, so EMP missiles such as Sabots | experimental_research_flotilla.storm_skirmisher |
| shield_ripper | Split Chamber | non-beam kinetic or energy damage at least 60%, missile HE at least 15% | bloodhounds.fast_skirmisher (ballistic or energy skirmisher builds) |
| shield_tank | Hardened Shields, Extended Shields and Shield Arc to a 300 degree arc, Flux Distributor, Stabilized Shields | Field Modulation; high tech affinity | black_ops_detachment.shield_line, experimental_research_flotilla.shield_line |
| steady_runner | Hardened Subsystems | steady; Helmsmanship | every objective_runner slot |
| overrides_runner | Safety Overrides, Hardened Subsystems | aggressive; Helmsmanship; close at least 50% | every objective_runner slot |
| tripad_runner | TriPad Backdoor, Hardened Subsystems | steady; Helmsmanship | every objective_runner slot |
| critical_point_unstable_runner | Critical Point Protection, Unstable Injector | steady; Helmsmanship; only unphased hulls that Critical Point Protection gives more armor than Heavy Armor would (frigates below 400 base armor) | every objective_runner slot |
| navy_heartbeat | Navy Heartbeat, Augmented Drive Field, Fuel Additive, Militarized Subsystems if eligible, Adaptive Drive Field if eligible | ballistic at least 70%; tree focus ballistic and damage | siege_line.artillery_anchor, hammerfall_group.ballistic_lancer |
| bulwark_capital | Auxiliary Screen, Hold the Line, Domain-Pattern Laminate, Heavy Armor, Integrated Targeting Unit or Dedicated Targeting Core | capitals only; midline root; tree focus midline | siege_line.artillery_anchor |
| dagger_storm | Expanded Deck Crew, Modular Fleet Override, Martyr's Payload | Daggers in every bay | daggerstorm.dagger_carrier |
| frontline_bulwark | on shield hulls Hardened Shields, Stabilized Shields, Flux Distributor; on armour hulls Heavy Armor, Armored Weapon Mounts, Reinforced Bulkheads | the tree and the officer follow the same defence | daggerstorm.frontline |
| bomber_carrier | Modular Fleet Override, Expanded Deck Crew, Joint Strike Package; Recovery Shuttles, Nav Relay and Hardened or Stabilized Shields each on half the ships | bomber wings in every bay | siege_line.carrier_support |

Rules shared by all of them:

- Required nodes are the tree's first goals, ahead of every other goal, and they override the NPC tree's dislikes: a logistics node or a campaign-only node (Fuel Additive, Militarized Subsystems) is taken when required, and so is one that pulls against what the tree already took, such as Unstable Injector beside Integrated Targeting Unit. The ship's logistics cap rises by what its required logistics nodes need, if-eligible ones included, so Navy Heartbeat takes Militarized Subsystems on civilian hulls; its other logistics goals keep the normal cap. A hull mod of the ship's stock variant that excludes a required node, such as Heavy Armor for Critical Point Protection, is removed and its ordnance points freed instead of becoming a node, whether or not the tree has a node for that hull mod. If the ship then misses the required node, it keeps the hull mod.
- An if-eligible station subsystem (Adaptive Drive Field) is never taken in the tree: when the ship gets a research station subsystem, the required one takes the place of the rolled one.
- Integrated required nodes are integrated first, and the ship's integration count rises to cover them. Its other integrations go to its required nodes next, in their listed order, before its payoff and best goals. Flux Distributor (`fluxer`) and Sanctified Scars (`scarred_tank`) are marked integrated. A node the fleet already grants can't be integrated.
- Volume nodes come through the NPC wormhole anchor path. A required node behind a node gate the player hasn't met, or in a volume whose gate is unmet, makes the buildaround unusable, read the way the player's tree reads the gate: Ion Spill waits for the Remnant gate. Until then their slots stay empty and a plan with such a slot doesn't roll unless the slot is optional. NPC volume grants check gates on their own, as before.
- Lion's Gaze split beams are drones and never roll Rift Harmonics, while a ship's own split helix beams each roll on their own.
- A hull meets a buildaround when its nodes exist and are reachable within the node budget, the hull can take each required node, it has a free bay for each required wing, and its mounts can hold each minimum share from its faction's weapons.

## Editor page

The editor's NPC plans page shows what each elite plan in `npc_elite_plans.csv` and `npc_build_plans.csv` produces, so a plan can be judged by its fleets rather than its numbers, and places slots into plans with their shares. Slot settings (Ship Builds, buildarounds, tree focus, whether it prefers faster hulls) are edited by hand in `npc_slots.csv`. Saving writes only `npc_build_plans.csv` and leaves the slots file as it was.

### Overview

One card per plan, named as the game names the fleet (the elite plan's fleet name), with its tech slider (its reach shaded and the count of factions in reach, named on hover) and its splash chance beside the name, the factions its tech reaches and warning count, and a faction filter above the cards. The plan detail has the same two controls beside its name. Each slot is one full-width bar coloured by its main group, filled up to its target share of the fleet's DP (lighter when optional), with the rest slot taking what the others leave. The bar holds only the slot's name, its warnings in short words with the full sentences on hover, its target percent with an Optional tick, a Rest tick and a button that takes the slot out of the plan. Only one slot per plan takes the rest: ticking Rest asks first, then the slot gives up its target and the former rest slot takes that target. Unticking Rest gives the slot what the other targets leave. Under the bars the card picks a slot to add and shows its target total.

A foldable slot library beside the cards lists every slot in `npc_slots.csv` with its Ship Builds, its buildarounds and the plans that place it; a slot joins a plan by dragging it onto the card.

### Plan detail

A toolbar (faction, fleet type, fleet points, level, seed, Generate, Generate more, a Gates met / not met switch and the Vanilla / Modded switch) with the plan's weapon weights beside it, each weapon by name and weight; whether its factions know it, add it or keep it out shows on hover. Below it one column per slot, side by side in plan order and scrolling sideways when they don't fit, then a column to add a slot (picked or dragged in) and an Unslotted column. While there are unsaved changes Generate becomes Save and generate, since fleets are built from the files on disk.

Each slot column is headed by its share fields with the button that takes it out of the plan, the other plans that place the slot and, once fleets are shown, the share of their DP it got; its warnings; its note cut to one line with the rest on hover (the first row's note documents the file and isn't shown); its Ship Builds with their damage jobs, tree role and focus and officer skills; what the slot adds; and its buildaround in full: each required node with its icon, its conditions as badges (if eligible, integrated, hull sizes), the volume and anchor of a node that needs one and the gate it waits behind, then its weapon rules, lean, wings, personality and tree focus as chips. A buildaround whose node waits behind a gate the Gates setting leaves unmet is marked locked. Last comes the count of the faction's known hulls that qualify, as "N of M" of the hulls its Ship Builds take, with the qualifying hulls and the reason each other one is turned away on hover ("can't reach Lion's Gaze", "mounts can't hold beam ≥ 50% (best 32%)", "Safety Overrides not allowed on capitals"). Every id shows by its display name.

Checks shown as warnings:

- no known hull qualifies for a slot;
- a slot's main group has no known weapon in the faction;
- the targets add up to more than 1, or to less when no slot takes the rest;
- a slot's damage jobs or tree focus name a group it doesn't mount;
- unknown ids and bad values, weapon weights that aren't whole numbers or name no vanilla weapon included, and buildaround nodes with bad conditions, unknown personalities, lean tags or weapon rule properties.

Left for later: a slot takes every hull another slot needs; the weapons a slot's palette lean favours (step 5); tree focus as the notables and keystones it reaches first.

### Sample fleet

Generate builds an elite fleet by the real pipeline for the chosen faction, vanilla fleet type, fleet points, level, seed and Gates setting, and replaces the fleets shown; Generate more adds another with the next seed. The elite fleet builds at the uncapped quality with the elite boosts, so there is no quality choice. Under Modded, plans can be built for the modded factions too. Per fleet: plan realisation, concentration and the DP split by weapon group. Each ship is a card under the column of the slot the pipeline stored on it: its picture, hull and DP, officer level and personality, Ship Build, role and job, whether it fights with the slot's main group, and its buildaround checklist: each required node ticked or crossed, integrated ones marked and if-eligible nodes that didn't apply shown as not applying, each weapon rule with the ship's share ("beam 64% ≥ 60%"), and each required wing present or missing. Then its weapons with ranges, point defence, wings, the notables and keystones it took with its small nodes counted by tag (the full list one click away), officer skills, and dedication, amplification, spill, range fit and officer fit. A card in the Unslotted column says for each slot why the ship can't join it.

The qualifying hulls and the reasons come from the same `NpcBuildaroundFit` checks the game runs (`shortfall` names the first rule a hull breaks), and the Gates setting registers the node gates as met or as in a new game before the helper builds.

The requests run in the editor's describe helper (`server/describe.ts`, `exiledsector.tools.EditorDescribeServer`) on `NpcPaperFleets` with the test kit's vanilla data, through `EditorSampleFleets` and `NpcSampleFleets`. The first one loads the vanilla data in a few seconds; later ones take one to three. Render tests run in jsdom, like the other pages.

### Faction tech page

One line from low tech on the left to high tech on the right, with the market factions of the vanilla or modded content placed at their positions, coloured as derived or overridden, and the automated factions in grey for reference; market factions without combat hulls are listed under it. Only market factions roll elite plans: the factions Nexerelin lists as playable, unless marked otherwise, and the factions marked as market factions. Clicking a faction picks its row in the table below, which lists the factions on the line, or every faction with Every faction on: its mod (the mod its faction file comes from), whether it is a market faction (Derived from Nexerelin, Yes or No), combat hull count, low tech, midline and high tech shares, derived position, an override and the position the game uses. Overrides save to `npc_faction_tech.csv`, and overrides for factions missing from the loaded content stay listed.

## Measures

The cohesion report's build plans section becomes this plan's scoreboard:

- plan realisation: the share of fleet DP on ships whose plan matches their slot, against the vanilla twin;
- fleet concentration;
- per ship dedication with complement, amplification and spill;
- officer fit and range coherence.

The paper combat power columns stay as a sanity check against the power targets in `npc_fleet_pipeline.md`.

## Order of work

1. Done. Paper carriers fly with their wings, so carrier plans can be measured (00647a23b).
2. Done. `npc_build_plans.csv` holds a first-guess plan for every elite plan; the `<faction>_default` rows it first had are gone with step 10. `NpcBuildPlans` (`exiledsector-skill-tree`, `skills/npc/plan`) loads and checks it at startup; `NpcBuildPlansTest` and `NpcBuildPlanDataTest` cover the loader and the shipped rows, `ModEditorDataTest` pins the loader to the editor and the editor saves the file byte for byte.
3. Partly done. The NPC plans page is a read-only evaluation page: overview cards with one bar per slot and a faction filter, and the plan detail with one column per slot, its checks fed by the hull and weapon facts from the describe helper (`EditorBuildPlanFacts`). Its checks cover every warning listed above except "a slot takes every hull another slot needs", plus unknown ids and bad values. Left for later: the weapons in palette lean order rather than all known ones (needs step 5), and tree focus shown as the notables and keystones it reaches first.
4. Done. The plan step: `NpcFleetPlan` (`skills/npc/plan`) takes the elite plan's slots, else none, when the weapon step starts, and assigns every combat member a slot with `NpcPlanSlotAssignment` seeded from the fleet. The weapon step stores plan and slot on each fitted variant as an `exiledSector_npcPlanSlot:<plan>:<slot>` tag (`NpcShipSlot`), which the armament rules, flux baseline, audit, tree and officers read. A ship without the tag (old saves, fleets without a plan) keeps the old behaviour.
5. Done. Weapons follow the slot: the slot's main group is the focus family (`NpcPlanSlot.focusFamilies`; a carrier slot keeps a gunship's own focus), `NpcSlotLean` leads the palette biases, job gap fillers come only from the complement, and the range anchor stays inside the slot's range band. Swaps, splashes and variety picks may not add guns outside the slot's groups, and the armament repair swaps such guns for in-slot ones where a mount allows; point defence is exempt.
6. Done. `NpcArmamentRules.forSlot` reads the slot's pressure and finisher groups instead of the blanket damage mix (`NpcSlotArmament`): a beam slot counts beam fire as pressure, a carrier's wings count as its pressure and bombers as its finisher, and a slot without a finisher needs no armour cracking. The burst lean counts only the slot's spike groups.
7. Done. Role and job come from the slot and the audit's role, point defence and range band repairs leave slotted ships alone. The slot's `tree_focus` replaces the plan's beside the faction focus, its `officer_skills` replace the plan's in the officer repick, and its Safety Overrides and Converted Hangar chances replace the fleet-wide rolls (never both on one ship; the tree takes Safety Overrides only when the slot put it on). The elite plan's `roles`, `weapon_bias`, `tree_focus` and `officer_skills` columns stay in `npc_elite_plans.csv`: the doctrine roll, the commander's skills and the plan lean of unslotted ships still read them.
8. Done. The editor page's sample fleets in slot columns and each slot's qualifying hulls.
9. Retune plan shares, tags and weapon weights against the cohesion measures, then check power. The cohesion and plan report sections still force the old themes on FACTION fleets and need rewriting to build elite fleets before they measure this.
10. Done. Elite fleets replace both the fleet themes and Elite NPC Fleets (`skills/npc/elitefleet`): `npc_fleet_themes.csv` became `npc_elite_plans.csv` with weapon weights, the 25% theme roll and the faction default plans are gone, an elite fleet (above) rolls its plan at spawn (`NpcEliteFleets`, `effects/NpcEliteFleetListener`) and builds at the uncapped quality, its weapon weights add and keep out weapons (`inflate/NpcPlanWeapons`, `inflate/NpcPlanWeaponLean`), and Star Charts bosses grow their chart trees toward the elite tree size (`NpcElite.chartNodeCount`). Hulls are never changed. The build quality names are LOW, FACTION and UNCAPPED (ELITE in older saves reads as UNCAPPED). The editor shows elite plans with their weapon weights and builds their fleets into slot columns.
11. Done. Ship Builds and buildarounds: a slot's weapons, role, job, damage needs, tree focus and officer skills moved into reusable Ship Builds (`npc_ship_builds.csv`, `NpcShipBuilds`), and slots may follow a buildaround (`npc_buildarounds.csv`, `NpcBuildarounds`). `NpcBuildaroundFit` decides which hulls can meet one, `NpcPlanSlotAssignment` and `NpcEliteFleets` turn away the rest, `NpcBuildaroundNodes` takes the required nodes first and `NpcGoalPursuit` integrates the marked ones first, `NpcBuildaroundLean` and `NpcRequiredWings` fit its weapons and wings, and `NpcOfficers` gives its personality. The elite plan `safety_overrides` column and the slot Safety Overrides and Converted Hangar chances are gone. `NpcBuildaroundQualificationTest` (opt-in with `-Dexiledsector.buildaroundQualification=true`) writes how many known hulls of each faction meet each buildaround slot and which plans stop rolling.

## Decisions taken for steps 4 to 7

Each is the simplest choice and sits in one place, so it can change later:

- Slot strictness: every non-point-defence mount comes from the main and complement groups where the faction knows a weapon that fits it; a mount nothing in the slot's groups fits keeps what autofit and the job's gaps give it (`NpcArmamentRules.keepsSlotGroups`, `NpcArmamentRepair.repairSlotGroups`).
- Only elite fleets take a plan; every other fleet follows its faction's vanilla data (`NpcFleetPlan.planFor`).
- Slot shares are fixed targets, not rolled per fleet (`NpcPlanSlotAssignment`).
- With a plan, Safety Overrides and Converted Hangar come only from a buildaround that requires them; unplanned fleets keep the fleet-wide rolls (`NpcWeaponStep.planFit`). A ship whose buildaround requires Converted Hangar always flies a wing under the size's cost cap: one that autofit left empty or upgraded past the cap is refilled (`NpcConvertedHangarFit.settleRequired`).
- Built-in weapons outside a slot's groups count in every measure but are never fought (mounts the fit can't change are skipped).
- No plan belongs to a faction. Elite fleets of vanilla and modded market factions alike roll the plans within reach of their tech, when their known hulls fit those plans' main slots; automated factions roll none.
- An elite plan never brings hulls its faction doesn't know, and weapon weights are the only way it brings weapons the faction doesn't know.
