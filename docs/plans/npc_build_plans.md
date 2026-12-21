# NPC build plans

Status: steps 2 and 4 to 8 are built and step 3 partly; steps 1 and 9 are open. Follows `npc_fleet_pipeline.md` and changes how its steps 1 to 3 choose a ship's direction.

A levelled NPC fleet should read as one game plan, and every ship in it should follow one build plan of its own. Meeting a Lion's Guard gaze battery should mean meeting beam ships: capital anchors with long beams, short-range High Intensity Laser ships on Safety Overrides, graviton escorts with missile spike. A Persean coalition carrier fleet should be carriers swarming with Pilums, bombers and strikecraft, held up by strong-shield line holders with point defense. A Luddic bulwark should be ballistic monstrosities like the Invictus behind armoured ballistic escorts. Within a ship, its plan decides the weapon groups it mounts, the range it fights at, the tree nodes it takes and its officer's skills, so they all amplify the same weapons.

Weapon, wing and node variety stays, inside each ship's plan.

## Where the pipeline is today

The cohesion report (`cohesion_report.txt`, build plans and showcase sections) measures this directly. With every theme forced, none of the three fleets above reads as described:

| Theme | Fleet DP on ships whose plan matches the theme | Vanilla twin |
|---|---|---|
| diktat_gaze_battery | 0% | 12% |
| league_coalition_carriers | 0% | 0% |
| luddic_faithful_bulwark | 38% with line holders | 45% |

With steps 4 to 7 built, the cohesion report's forced themes read: diktat_gaze_battery 22% (twin 12%), league_coalition_carriers 34% (34%), luddic_faithful_bulwark 90% with line holders (64%).

Per ship, dedication to one weapon group is 65 to 79%, about the same as vanilla autofit's, and our tree amplifies vanilla's weapons as much as our own. The causes:

- A ship's weapon family comes from its stock variant's weapon share (`NpcWeaponStep.focusFamiliesOf` through `NpcBuildIdentity.focusOf`), then from the faction family and the job's gaps.
- The theme's weapon bias is the last palette lean (`NpcPaletteBiases.forShip`: job, focus, then `NpcThemeLean`), so it only breaks ties, and any of its top tags satisfies it.
- Roles are chosen apart from weapons and hulls, so the tree's role focus pulls nodes away from the fitted weapons (an Eagle with ballistics and beam notables, a phase striker on a Vanguard, a carrier role with empty bays).
- Some themes name no weapon group, and missile racks make many small hulls missile-led.
- The damage mix rules added in December (flux pressure on every armed ship, armour cracking on line, anchor and strike jobs, beams never counting for flux pressure) cover every ship the same way, which pushes ships toward generalist mixes.

## Fleet plans and plan slots

A fleet plan is a short list of plan slots. Each slot is a kind of ship the fleet wants:

- which hulls may take it (hull sizes and the hull facts it needs: weapon slot capacity for its main group, fighter bays, a shield, phase);
- its share of the fleet's DP, as a range;
- its main weapon group and its complement groups;
- its range band;
- its role and job;
- its damage needs: what counts as its pressure, its spike and its finisher;
- its tree focus tags and officer skills;
- its Safety Overrides and Converted Hangar chances, where they apply.

The weapon groups are the cohesion report's: beam, non-beam energy, ballistic, missile, strikecraft. A slot's complement is what it may mount beside its main group, such as missiles for spike on a beam ship.

A themed fleet uses its theme's plan. An unthemed fleet uses its faction's default plan, built from the faction focus and doctrine. A faction with no plan (a modded faction) gets a generic plan from its focus, so every fleet has one.

### Data

New file `data/config/exiledSector/npc_build_plans.csv`, one row per slot:

| Column | Holds |
|---|---|
| plan | theme id, or `<faction>_default` |
| slot | slot id, unique within the plan |
| hulls | hull sizes, and needs such as `bays`, `shield`, `phase`, `energy_slots` or `ballistic_slots` |
| share | DP share range, such as `0.3-0.5` |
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
| safety_overrides | chance, for slots built around it |
| converted_hangar | chance, for carrier slots built around it |
| note | free text |

`npc_fleet_themes.csv` keeps its faction, volume and fleet type weights. Its `roles`, `weapon_bias`, `tree_focus` and `officer_skills` columns move into the plan's slots, where they apply per ship rather than to the whole fleet. The editor round-trips the new file, and `EditorRoundTripTest` pins its loader.

## How a fleet gets its plan

A new step after doctrine and theme, replacing today's role choice:

1. Pick the fleet plan: the rolled theme's, otherwise the faction default.
2. Score every hull in the fleet against every slot from fixed hull facts the pipeline already reads (`NpcHullFrame`, `NpcWeaponFamily.slotWeightIn`, `ShipProfile`, bays, shield and phase facts). A hull that can't mount enough of a slot's main group scores zero there.
3. Fill each slot up to its minimum share, best-scoring hulls first by DP. Then hand out the rest by score, within each slot's maximum share. A hull that fits no slot takes the plan's line holder slot.
4. Store the slot on the member as a variant tag, as the Converted Hangar decision is stored, so the inflater, tree, officers and audit read the same plan.

The assignment uses the fleet's seed and is deterministic.

## What the slot drives

- Weapons: the slot's main group is the ship's focus family, replacing the stock variant's (`NpcWeaponStep.focusFamiliesOf`). A slot palette lean goes first in `NpcPaletteBiases`, ahead of the faction focus lean. Job gap fillers are limited to the slot's complement. The slot's range band feeds the range spread rule.
- Damage needs: the armament rules read the slot's pressure, spike and finisher groups instead of the blanket rules. A beam slot counts sustained beam fire as its pressure. A ballistic brawler slot needs kinetic for pressure and HE for its finisher. A carrier slot counts its bombers. The phase flux budget and capacitors first on phase hulls stay.
- Burst: the slot's spike groups carry the burst want, so a beam slot with missile spike values missile and Antimatter Blaster volleys.
- Role and job: taken from the slot, so the tree's role focus and payoffs agree with the weapons.
- Tree: the slot's `tree_focus` joins the faction focus. Nodes for groups the slot doesn't mount stay out, which the spill measure tracks.
- Officers: masteries and skills from the slot's `officer_skills`.
- Safety Overrides and Converted Hangar: rolled per slot where the slot names them, instead of per fleet.
- Splashes: a splash keeps to the slot's main and complement groups.

## Plans for the three reference themes

Shares and tags are first guesses for review in the editor.

### diktat_gaze_battery

| Slot | Hulls | Share | Weapons | Range | Role / job | Tree and officers |
|---|---|---|---|---|---|---|
| beam_anchor | cruiser, capital with energy slots | 0.3-0.5 | beam; missile spike | long | artillery / anchor | beam, long_range, shield; gunnery_implants, energy_weapon_mastery |
| hil_brawler | destroyer, cruiser with energy slots | 0.15-0.3 | beam and non-beam energy | close | brawler / strike, Safety Overrides | beam, flux, close_range; energy_weapon_mastery, field_modulation |
| graviton_escort | frigate, destroyer | 0.2-0.35 | beam for pressure; missile spike | mid | support / escort | beam, missile, shield; missile_specialization, gunnery_implants |
| line_holder | any hull without energy slots | rest | ballistic; point defense | mid | bastion / line | shield, point_defense, armour; field_modulation |

The Diktat's hull pool carries few energy slots, so the editor's hull check will show how much of a gaze battery can be beam ships at all.

### league_coalition_carriers

| Slot | Hulls | Share | Weapons | Range | Role / job | Tree and officers |
|---|---|---|---|---|---|---|
| carrier | bays | 0.35-0.55 | strikecraft (bombers and fighters); point defense | long | carrier / pure_carrier | strikecraft, fleet_support; helmsmanship, combat_endurance |
| strike_carrier | bays and missile slots | 0.1-0.25 | strikecraft; Pilum and other missile spike | long | missile / support | strikecraft, missile; missile_specialization |
| line_holder | shield, cruiser or destroyer (Monitor, Eagle, Champion) | 0.2-0.35 | ballistic; point defense | mid | bastion / line | shield, point_defense; field_modulation, point_defense |
| picket | frigate | rest | ballistic or energy; missile | mid | skirmisher / escort | mobility, point_defense; helmsmanship |

### luddic_faithful_bulwark

| Slot | Hulls | Share | Weapons | Range | Role / job | Tree and officers |
|---|---|---|---|---|---|---|
| ballistic_anchor | capital, cruiser (Invictus, Dominator, Eradicator) | 0.35-0.55 | ballistic; missile spike | mid | bastion / anchor | armour, hull, ballistic; impact_mitigation, ballistic_mastery |
| armoured_escort | destroyer, frigate | 0.25-0.45 | ballistic | mid | bastion / line | armour, hull, combat_readiness; damage_control, polarized_armor |
| missile_support | any with missile slots | 0-0.2 | missile; ballistic | mid | missile / support | missile, ammo; missile_specialization |
| carrier | bays (Shepherd, Mora) | rest | strikecraft; point defense | long | carrier / pure_carrier | strikecraft, hull; combat_endurance |

## Plans for the other themes

One line per theme: its slots, main group first. Full rows go into the CSV and get reviewed in the editor.

- hegemony_siege_line: ballistic artillery anchors (long), HE breaker cruisers (mid, ballistic with missile spike), armoured line destroyers, carrier support.
- hegemony_breacher_gunline: kinetic and HE brawlers on Safety Overrides (close, ballistic), burst skirmisher frigates (close, ballistic with missile spike), armoured anchors.
- tritachyon_phase_ambush: phase strikers (energy burst, Antimatter Blasters, close), phase support (beam and missile), shield line holders.
- tritachyon_pulse_skirmish: non-beam energy skirmishers on Safety Overrides (close), beam escorts (mid), energy anchors (mid).
- luddic_knight_lance: ballistic lancers (close, mobility, burst), armoured anchors, missile support.
- path_martyr_host: Safety Overrides ballistic brawlers (close, HE), missile fireships, d-mod tanks.
- diktat_honor_guard: ballistic and missile support line (long), shield anchors, missile escorts.
- pirate_raider_pack: ballistic brawlers (close, burst), missile raiders (spike), carrier support.
- pirate_straggler_hunt: missile hunters (strike), fast ballistic skirmishers, a mobile anchor.
- league_picket_line: long-range ballistic and energy artillery, shield line holders, sensor escorts.
- remnant_line_ordo: energy and beam artillery (long), shield anchors, point defense escorts.
- remnant_hunter_fragment: EMP and energy skirmishers (close), beam support.
- omega_rift_incursion: phase and energy strikers, energy brawlers.
- derelict_mothership_swarm: drone carriers, point defense line holders.

## Faction default plans

Unthemed fleets get a broader plan with more slots and wider shares, so variety between unthemed fleets stays high:

- hegemony_default: ballistic line (mid), ballistic artillery (long), armoured anchors, carrier support.
- tritachyon_default: energy anchors (mid), beam artillery (long), phase strikers, energy skirmishers.
- luddic_church_default: ballistic anchors, armoured escorts, missile support, carriers.
- luddic_path_default: Safety Overrides brawlers, missile fireships.
- sindrian_diktat_default and lions_guard_default: ballistic and missile line, shield anchors, missile escorts.
- persean_default: ballistic line, carriers, missile support.
- pirates_default: brawlers, missile raiders, skirmishers.
- independent_default: a ballistic line, a missile line, carriers and energy ships, each a whole-ship plan, so a mixed fleet still has dedicated ships.
- remnant_default, omega_default, derelict_default: from their themes.

## Editor page

The editor's NPC plans page shows what each plan in `npc_build_plans.csv` produces, so a plan can be judged by its fleets rather than its numbers. It is read-only: plans are edited by hand in the CSV and the page reloads them.

### Overview

One card per plan, named as the game names the fleet (the theme's fleet name, or "Hegemony default"), with its factions and warning count, and a faction filter above the cards. Each slot is one full-width bar coloured by its main group, filled solid up to its minimum share of the fleet's DP and lighter up to its maximum, with the rest slot taking what the others leave. The text inside the bar reads as the kind of ship it is ("Beam anchor, 30-50%: cruisers and capitals, long range, beams with missiles. Fits Champion, Conquest, Odyssey +2"), with its warnings at the end in short words and the full sentences on hover.

### Plan detail

The same bars at the top, then the fleet generator, then one card per slot: short lines for what the bar leaves out (damage jobs, tree role and focus, officer skills, Safety Overrides and Converted Hangar chances), the slot's note cut to one line with the rest on hover (the first row's note documents the file and isn't shown), its fitting hulls as chips with their size, mount share and slots on hover, and its factions' known weapons and wings per group, counted when the list is long. Every id shows by its display name.

Checks shown as warnings:

- no known hull qualifies for a slot;
- a slot's main group has no known weapon in the faction;
- the minimum shares add up to more than 1, or the maximum shares to less;
- a slot's damage jobs or tree focus name a group it doesn't mount;
- unknown ids and bad values.

Left for later: a slot takes every hull another slot needs; the weapons a slot's palette lean favours (step 5); tree focus as the notables and keystones it reaches first.

### Sample fleet

A fleet built by the real pipeline for a chosen faction, fleet type (the theme's fleet types, or vanilla's for a default plan), fleet points, quality, level and seed, with a reroll button, beside its vanilla autofit twin from the same roster. A themed plan forces its theme; a default plan builds with no theme. Per fleet: theme realisation, concentration and the DP split by weapon group. The ships are grouped by the slot the pipeline stored on them (the twin's by the slot of the matching ship of ours), each group under a bar showing its share of the fleet's DP against the plan's, and how many of its ships fight with the slot's main group. Per ship: hull and DP, role and job, weapons with ranges, point defence, wings, the notables and keystones it took with its small nodes counted by tag (the full list one click away), officer skills, and dedication, amplification, spill, range fit and officer fit.

Each slot card can also build up to three example ships from different hulls fitting that slot, chosen by the same seed, with its own reroll. They are built as ships stored in that slot under the plan's theme, faction, fleet type, quality and level, so the pipeline picks their role, job, weapons, tree, officer skills, Safety Overrides and Converted Hangar from the slot as it does in the campaign.

The requests run in the editor's describe helper (`server/describe.ts`, `exiledsector.tools.EditorDescribeServer`) on `NpcPaperFleets` with the test kit's vanilla data, through `EditorSampleFleets` and `NpcSampleFleets`. The first one loads the vanilla data in a few seconds; later ones take one to three. Render tests run in jsdom, like the other pages.

## Measures

The cohesion report's build plans section becomes this plan's scoreboard:

- theme realisation: the share of fleet DP on ships whose plan matches their slot, against the vanilla twin;
- fleet concentration;
- per ship dedication with complement, amplification and spill;
- officer fit and range coherence.

The paper combat power columns stay as a sanity check against the power targets in `npc_fleet_pipeline.md`.

## Order of work

1. The fixture fix that gives paper carriers their wings, so carrier plans can be measured.
2. Done. `npc_build_plans.csv` holds a first-guess plan for every theme and a `<faction>_default` for every vanilla faction. `NpcBuildPlans` (`exiledsector-skill-tree`, `skills/npc/plan`) loads and checks it at startup; `NpcBuildPlansTest` and `NpcBuildPlanDataTest` cover the loader and the shipped rows, `ModEditorDataTest` pins the loader to the editor and the editor saves the file byte for byte.
3. Partly done. The NPC plans page is a read-only evaluation page: overview cards with one bar per slot and a faction filter, and the plan detail with the slot cards, fitting hulls and known weapons and wings from the describe helper (`EditorBuildPlanFacts`). Its checks cover every warning listed above except "a slot takes every hull another slot needs", plus unknown ids and bad values. Left for later: the weapons in palette lean order rather than all known ones (needs step 5), and tree focus shown as the notables and keystones it reaches first.
4. Done. The plan step: `NpcFleetPlan` (`skills/npc/plan`) picks the rolled theme's plan, else `<faction>_default`, else none, when the weapon step starts, and assigns every combat member a slot with `NpcPlanSlotAssignment` seeded from the fleet. The weapon step stores plan and slot on each fitted variant as an `exiledSector_npcPlanSlot:<plan>:<slot>` tag (`NpcShipSlot`), which the armament rules, flux baseline, audit, tree and officers read. A ship without the tag (old saves, fleets without a plan) keeps the old behaviour.
5. Done. Weapons follow the slot: the slot's main group is the focus family (`NpcPlanSlot.focusFamilies`; a carrier slot keeps a gunship's own focus), `NpcSlotLean` leads the palette biases, job gap fillers come only from the complement, and the range anchor stays inside the slot's range band. Swaps, splashes and variety picks may not add guns outside the slot's groups, and the armament repair swaps such guns for in-slot ones where a mount allows; point defence is exempt.
6. Done. `NpcArmamentRules.forSlot` reads the slot's pressure and finisher groups instead of the blanket damage mix (`NpcSlotArmament`): a beam slot counts beam fire as pressure, a carrier's wings count as its pressure and bombers as its finisher, and a slot without a finisher needs no armour cracking. The burst lean counts only the slot's spike groups.
7. Done. Role and job come from the slot and the audit's role, point defence and range band repairs leave slotted ships alone. The slot's `tree_focus` replaces the theme's beside the faction focus, its `officer_skills` replace the theme's in the officer repick, and its Safety Overrides and Converted Hangar chances replace the fleet-wide rolls (never both on one ship; the tree takes Safety Overrides only when the slot put it on). The theme's `roles`, `weapon_bias`, `tree_focus` and `officer_skills` columns stay in `npc_fleet_themes.csv`: the doctrine roll, the commander's skills, the theme lean of unslotted ships and the cohesion report's theme ask still read them.
8. Done. The editor page's sample fleet and per-slot example ships.
9. Retune plan shares and tags against the cohesion measures, then check power.

## Decisions taken for steps 4 to 7

Each is the simplest choice and sits in one place, so it can change later:

- Slot strictness: every non-point-defence mount comes from the main and complement groups where the faction knows a weapon that fits it; a mount nothing in the slot's groups fits keeps what autofit and the job's gaps give it (`NpcArmamentRules.keepsSlotGroups`, `NpcArmamentRepair.repairSlotGroups`).
- Unthemed vanilla fleets take their faction's default plan (`NpcFleetPlan.planFor`).
- Slot shares are fixed min-max bounds, not rolled per fleet (`NpcPlanSlotAssignment`).
- With a plan, Safety Overrides and Converted Hangar come only from the slot's chances; unplanned fleets keep the fleet-wide rolls (`NpcWeaponStep.planFit`).
- Built-in weapons outside a slot's groups count in every measure but are never fought (mounts the fit can't change are skipped).
- Modded factions get no plan and keep today's behaviour until someone writes `<faction>_default` rows for them.
