# NPC fleet pipeline

Superseded in part by `modular_hull_sockets.md`: wormhole anchors now sit only in Stable Locations. NPC trees no longer socket faction anchors at all, since the faction volume placement this plan replaced (`NpcFactionVolume`) is gone in favour of volume grants.

Status: steps 1 to 22 are built (step 19 without the market boost); placeholders stay open to tuning as the `power` column and magnitudes change. Follows `npc_build_cohesion.md`, whose roles, NPC node tags, momentum, weighted paths and fleet doctrine stay.

Levelled NPC fleets should be hard to fight and readable from a distance. A fleet is built top down: its doctrine and, for an elite fleet, its elite plan decide each ship's job, the job decides the weapons, the weapons decide the tree, and the officers amplify what the tree built. For NPCs the tree replaces hull mods. How strictly a fleet follows all this becomes a difficulty dial.

Hulls stay vanilla: they are picked before any listener runs, and faction ship choice already follows doctrine.

## Order

1. Fleet doctrine and elite plan, at spawn.
2. Ship roles, Safety Overrides decision, elite ship modifiers and personality.
3. Weapons: vanilla autofit through our own inflater, with weapon and wing splashes and a role bias, and no hull mods.
4. Faction volume grants from the fitted weapons, then the tree, read from the weapons and the grants.
5. Flux balance: vents and capacitors, removing or downsizing weapons and adding nodes until the ship's flux works.
6. Officers.
7. Fleet audit and repair.

Steps 1 and 2 run when the fleet spawns, so an elite fleet carries its plan's name before the player sees it. Steps 3 to 7 run when the fleet inflates. Each step reads only the steps above it.

## Where the builder is today

48 builds on the real tree (950 nodes), six fixture ships at 25 and 60 nodes, with and without the Hegemony volume:

- Travel is most of the build. At 25 nodes a build takes one payoff, 2 to 4 other notables or keystones and 18 to 21 path nodes; at 60 nodes about 12 goals and 48 path nodes. NPC ships follow the player's fleet, so a fleet early in a campaign gets only 1 to 4 real choices.
- Travel near the roots is mostly affinity. A ballistic frigate spent 15 of 25 nodes on Low Tech Affinity, a battleship 22 of 60 on High Tech Affinity. Affinity does nothing alone; it only feeds nodes that scale with it, which these builds rarely took. A path node only counts through a cheaper step cost (0.7 on theme against 1), so three Ballistic Weapon Damage nodes barely beat three affinity nodes.
- Goals pull apart. A midline cruiser with 60% ballistic, 30% energy and 10% missile mounts took Modular Bolt Coherer (energy) as its payoff, then Ballistic Rangefinder, Dedicated Targeting Core and Missile Autoloader: four goals across three weapon groups. A goal's value is its score over its travel, squared, so a weak goal next door beats a strong one six nodes away, and a 10% missile share still counts.
- Goals favour vanilla hull mod equivalents. The battleship's 60-node goals were ITU, Advanced Optics (on 10% beams), Ballistic Rangefinder, Particle Accelerator, Stiff Mounts, four shield notables, Omni conversion, Expanded Magazines, Blast Doors and Heavy Armor: a well-fitted vanilla ship rather than one stacked into its guns.
- Role choice is loose. A ballistic frigate and a ballistic battleship rolled support; artillery's payoffs include Modular Bolt Coherer, so a ballistic artillery ship can anchor on an energy notable.

Weapons are a closed list. Vanilla autofit draws only from a faction's known weapons, so another mod's weapon reaches a faction only when that mod patches the faction file by hand: IX Revival's Daythorn Mono APB is tagged for autofit but Tri-Tachyon never fields it, while Emergent Threats and Unthemed Weapons Collection add their own weapons to Tri-Tachyon by hand.

## Weapon role profiles

Every stage that judges a weapon reads one role profile computed from the weapon itself, so modded weapons fit in without hand tables. DynaSector hand-set seven role flags on each of 464 weapon rows and never picked a weapon without a row; this replaces that table with arithmetic over data the game already loads.

The inputs are the spec and the game's own derived stats, which exist at runtime for every loaded weapon: `getDerivedStats()` (DPS, sustained DPS, burst damage, flux per second, damage per shot), range, ammo and regeneration, beam or projectile, damage type, EMP and AI hints. Each axis is a percentile among all loaded weapons of the same size, so a weapon pack that runs hotter than vanilla doesn't skew the scale.

Autofit tags are never an input. The audit of the 30 enabled content mods (502 fittable mod weapons) shows why:

- Tags name a damage role, not a family, even in vanilla (the Kinetic Blaster is tagged kinetic, the Mjolnir energy). The family comes from the spec's weapon type, with composite and hybrid weapons mapped to their nearest family, and beam against projectile from the spec class: 28 of 90 mod beams have no beam tag, and some projectiles carry one.
- Point defense comes from the PD hint: 15 of 73 mod weapons with the hint have no pd tag, and upper-case or misspelt tags (`PD4`, `energ7`, `utlity15`) are silently ignored by the game.
- Range comes from the range column, not LR and SR, which mods apply loosely (SR at 900 range, LR at 250, either on missiles).
- Missile-like behaviour comes from ammo, guidance and the DO_NOT_AIM hint, since homing lasers and composite launchers carry missile or utility tags.

| Axis | Computed from |
|---|---|
| Burst | Damage per shot, or burst damage against DPS; limited ammo without regeneration raises it |
| Sustain | Sustained DPS against peak DPS, no ammo limit, flux per damage |
| Shield pressure | Kinetic damage, hard flux, damage over flux |
| Armour cracking | High explosive, or high damage per shot |
| Disable | EMP against damage |
| Point defense | PD and ANTI_FTR hints, turn rate, fragmentation |
| Range | Maximum range |
| Strike | STRIKE hint, damage per shot against large ships |

Samples from vanilla: the Antimatter Blaster (1200 per shot, 14 shots without regeneration, 400 range) scores high on burst and armour cracking, and the Harpoon (750 per shot, limited ammo) high on armour cracking but only middling on burst, since burst counts the whole volley and torpedoes, Sabots and Annihilators deliver bigger ones; the Sabot scores burst and shield pressure; the Graviton Beam scores sustain and shield pressure with little damage.

Three small mergeable tables are the only hand data:

- Jobs by axes: the profile each job wants (placeholder):
  - line and anchor: shield pressure, armour cracking, some burst, some point defense;
  - escort: sustain, point defense and anti-fighter cover, no burst;
  - artillery: range and sustain;
  - strike and distraction: burst and armour cracking;
  - pure carrier: point defense and survival.
- Axes to tree tags: which theme and NPC tags serve each axis (`burst`, `sustained_fire`, `flux_pressure`, `anti_fighter`, `ammo`, `missile`, damage types and so on).
- Weapon overrides: weapons whose scripts do what their stats can't show (on-hit effects, chain lightning, unusual charge mechanics). The tagging audit of the enabled mods sizes this list.

The profiles feed every stage: the focus and supplements in the tree, the weapon step's palette order, how well a splash fits a faction, which weapon flux balance removes first, and the fleet audit's coverage. The fit facts below read the same profiles.

## NPC grants

Several stages give NPC ships effects that aren't allocated on their tree: the auras and base critical strikes of buildarounds, faction volume nodes, and Star Charts' fleet-wide modifiers, enemy aura ships and elite ships. Today only Star Charts does this, in `ChartEnemyShipEffects`, `ChartEnemyAuras` and `ChartEliteShips`. That code becomes a shared NPC grant source used by every domain:

- One effect source in core, since it needs only core's effect sources, granted nodes and item definitions. It reads a fleet's grants from fleet memory: fleet-wide and per member, as granted nodes (`GrantedNodes.withoutTree`), plain effects, aura hull items at their middle roll, and the chosen-notables boost elite ships get.
- Each domain writes its grants through it: Star Charts its chart modifiers, aura ships and elite ships as today; the skill tree domain the buildarounds' auras and critical strikes and the faction volume grants. Grants carry their domain, so a switched-off domain's grants stop applying, as content hooks do.
- One way to show them: the ship's X view lists each grant under its source name (the chart, the elite fleet, the faction volume), and nothing is allocated on the tree, so nothing has to be refunded when the player recovers the ship. Grants come from the source fleet's memory, so a recovered ship loses them on its own.
- Grants are stored with the fleet's seed, so reinflation and save loads rebuild the same ships. Built: `NpcSplashAutofitTest` checks respawned fleets and fleets fitted one member at a time against the fleet fitted whole. Chart fleets' existing memory keys are read on load and rewritten in the shared form.

## 1. Doctrine and elite plan

Each fleet already rolls a doctrine role (`NpcFleetDoctrine`). An elite fleet also rolls an elite plan (`npc_elite_plans.csv`, see `npc_build_plans.md` for who is elite and how a plan is picked): a siege line, a raider pack, a gaze battery, a daggerstorm, and so on. Fleets that aren't elite roll no plan and follow their faction's vanilla data.

- The plan renames an ordinary fleet, so the player can read it on the campaign map before contact. In the shipped data only bosses and bounties roll plans, so this applies only when a market faction is marked elite. Names are keyed by plan, go through the i18n catalogues, and are drafted with the starsector-prose skill for approval. Fleets with their own identity (Star Chart bosses, bounties, named fleets) keep their name.
- The plan is stored in fleet memory with the fleet's seed, so inflation and later reinflation build the same fleet.
- A plan leans every later step through its slots (`npc_build_plans.md`) and its fleet-wide columns: role weights, the weapon bias, tree focus, officer skills, weapon weights and the splash chance. Weapon weights lean the palette by weight, add weapons the faction doesn't know within the splash stops and tier cap, and keep out weapons weighted 0 (`inflate/NpcPlanWeapons`, `inflate/NpcPlanWeaponLean`). The weapon bias leans unslotted ships' palettes toward the plan's strongest tags (`inflate/NpcElitePlanLean`).
- No plan belongs to a faction. A plan sits on the tech line, from 0 (low tech) to 100 (high tech), and every market faction within reach of it (placeholder 20) can roll it, all of a faction's plans equally often. Every plan needs a tech. Market factions are the factions Nexerelin lists as playable (its `mod_factions.csv` and each faction's `playableFaction`, true unless set false), plus those marked in `npc_faction_tech.csv`, which marks the vanilla market factions, the mercenaries and the Lion's Guard and can mark any faction in or out (`faction/NexerelinMarketFactions`). Every other faction rolls none. A faction sits at the mean tech of its known combat hulls, weighted by hull size (frigate 1 to capital 4), with low tech at 0, midline at 50 and high tech at 100. A skin counts as its base hull, and a hull of another design type as the vanilla design type it is closest to by mount types, shield efficiency, phase, armour and speed (`faction/NpcHullTech`, `faction/NpcFactionTech`). `npc_faction_tech.csv` overrides a faction's position, edited on the editor's Faction tech page.
- A plan swaps ships for other hulls its faction knows until each slot has its share, and never swaps the flagship.

A plan is only worth a name when it changes the fleet enough to see: it should move roles, weapons, trees and officers the same way.

## 2. Ship roles

Each ship gets a job from its plan slot's Ship Build, or from its hull and the doctrine: anchor, line, support, escort or distraction for the fleet, and a tree role (`npc_roles.csv`) for its build. The flagship takes the doctrine role at full weight; escorts lean toward complements as today.

### Safety Overrides decision

Decided here, before weapons. A ship in an elite plan slot is a Safety Overrides build only when its slot's buildaround requires Safety Overrides (`npc_build_plans.md`), and a slotted ship takes Converted Hangar the same way. Any other ship is a Safety Overrides build when its variant carries Safety Overrides, when most stock variants of its hull carry it, or when it rolls brawler under a personality that allows it. Never with fighter bays, never on capitals, never on artillery, support or escort roles. A Safety Overrides build skips the targeting core and fights at close range; every other ship never takes Safety Overrides.

Converted Hangar is decided next, at fit planning before the autofit, and only on ships that aren't Safety Overrides builds by their variant or their hull's stock variants. A ship without fighter bays of its own, in a fleet leaning toward strikecraft (the higher of its faction's strikecraft weight in `npc_faction_focus.csv` and its elite plan's strikecraft `tree_focus`), converts its hangar with a chance of `chance_per_lean` times how far that lean is above 1 (placeholders in `npc_converted_hangar.csv`: destroyers 0.1, cruisers and capitals 0.15, so a Persean League cruiser converts 7.5% of the time and a coalition carrier group's 15%). Vanilla's own rules hold: never on frigates, phase hulls, hulls losing more than 70% combat readiness per deployment, ships with a converted cargo bay, conflicting hull mods (`hullmod_conflicts.csv`), stations, multi-module ships, civilian or automated ships. A converted ship has a bay, so it never becomes a Safety Overrides brawler later. The hull mod and its wing go onto the variant when the autofit strips it, so the autofit fits weapons around the wing's ordnance points. The wing is capped by hull size (placeholders: destroyers 6, cruisers 10, capitals 15, which admits Talons, Wasps and Gladii on a destroyer and Broadswords, Claws, Thunders and Piranhas on a cruiser): the wing is drawn from the fleet's autofit wings, and one over the cap becomes the dearest wing under it with the same role the faction knows, else the dearest under it of any role, else the ship keeps its hangar. Vanilla's autofit leaves a bay the template has no wing for empty, which is why the wing is placed with the hull mod. Wing splashes keep a converted bay under the same cap, and a converted bay whose wing ends up over the cap or empty is removed with its hull mod. The tree then converts the hull mod into the Converted Hangar keystone first, as it does for any template hull mod with a node. The converted bay doesn't make the ship a carrier: the frame ignores it, so the guns stay the focus and the targeting core comes first, and strikecraft nodes count as a supplement capped at the supplement share. The decision is the `exiledSector_npcConvertedHangar` variant tag, shown in the identity as "converted hangar" and in the `pipelineFleet` report. Pure carriers and battlecarriers never take a node that removes all fighter bays (the Converted Fighter Bay keystones); a gunship with a token bay may.

### Elite ship modifiers

Some buildarounds give their ships modifiers that aren't on the tree, and the tree then builds around them. Which ships get them follows from the fleet's elite plan, slots and buildarounds, so a fleet without an elite plan has none. The ships are picked once, before the first ship is fitted (or at levelling when the fleet was never fitted), from the fleet's seed, and stored in fleet memory, so reinflation keeps the same ships. The modifiers go through the shared NPC grant source (see NPC grants), the one Star Charts uses for its enemy aura and elite ships. Players see them on the ship's X view, named by their source like any other effect.

- Auras: a buildaround sets how many auras its aura ships carry (`aura_count`, up to 3) and how many ships per fleet carry them (`aura_ships`, 1 when blank), the largest first. Other ships with the buildaround follow it without auras. The auras are rolled from the buildaround's own weighted list (`auras`), or from the elite plan's when it has none, and auras no other ship of the fleet carries come first, since equal auras don't stack. Each aura is an aura hull item's effects at its middle roll for the ship's hull size, as Star Charts grants them, so magnitudes and names come from the item. Each aura reserves flux capacity as the tree's auras do (`aura_reservation.csv`, 25% for most unique auras, 10% to 15% for a few), and an aura that would take the ship's granted reservation past a cap (placeholder 35%) is skipped, so a ship carries one heavy aura, a heavy and a light one, or up to three light ones. A buildaround that requires Safety Overrides can't have auras. A ship that already carries a Star Chart aura is passed over for the next one.
- Critical strikes: a buildaround sets a base critical strike chance (`critical_strike_chance`), which every one of its ships gets on all weapons, and their trees prioritise critical strike nodes. Their weapons are fitted as for any other ship; the modifier doesn't lean the weapon step.

Star Chart bosses have elite plans, so they get these ships too. Star Charts' own enemy aura and elite ship modifiers are separate and roll on top.

### Personality

A ship without its own officer starts from its faction's doctrine aggression, picked the way vanilla's personality picker does (1 cautious, 2 steady, 3 aggressive, 4 an even split of aggressive and reckless, 5 reckless; a missing faction or doctrine counts as steady). The role and range band then lean it at most one step along timid, cautious, steady, aggressive, reckless: artillery and backline ships one step more careful unless they hold a front job, line ships not at all, strike, distraction and close-band ships one step bolder. A reckless base stays reckless, a cautious or timid base never becomes reckless, and a Safety Overrides ship is at least aggressive. Fast factions stay as reckless as vanilla makes them, which is what keeps their boosted ships manageable. Officers with their own personality keep it, and the role choice leans toward roles that personality suits. Automated ships stay fearless or reckless. The personality is stored with the officer fit, so fleets an older save already levelled keep theirs.

## 3. Weapons

Our own fleet inflater subclasses vanilla's `DefaultFleetInflater`, which is itself the autofit's delegate, and is chosen through `CampaignPlugin.pickFleetInflater`. Vanilla keeps doing the fitting: category and level matching, the range guard that stops short guns replacing long ones, randomize mode, d-mods and s-mods. The subclass changes only what the autofit is offered.

### Hard armament rules

Three rules hold on every ship's final fit, not as leanings. The weapon step's palette and fit, then every later step that swaps weapons (splashes, the flux balance's refill, lightening and trimming, and the audit's swaps), rejects a pick that breaks one, and a repair pass after the autofit fixes what the autofit left. Done: `weapon/NpcArmamentRules`, `weapon/NpcWeaponRange`, `flux/NpcArmamentRepair`, `NpcFluxBalance.enforceArmamentRules` (called from `NpcWeaponStep.finishFits`), `NpcShipSplashes`, `NpcFluxLoop`, `NpcAuditSwapPlanner`.

- Range spread: a ship's anti-ship guns (not point defence, not missiles) sit within 200 range of each other (placeholder, `RANGE_SPREAD`). The anchor is the focus guns' mount-weighted range; ranges include the hull mods' range modifiers but not the tree. When no palette weapon fits a slot's window, the slot takes the closest-range candidate.
- Damage mix: line, anchor and strike ships carry at least one shield-pressure weapon and one armour-cracking weapon, judged by the role profiles' strong axes. Escorts, point defence screens and pure carriers are exempt.
- Main family: the focus family holds at least 60% of anti-ship mount weight (placeholder, `MAIN_FAMILY_MOUNT_SHARE`). Point defence and the guns filling a damage-mix gap don't count against it.

Copy caps: a ship mounts no more copies of a weapon than its `max_per_ship` in `npc_weapon_caps.csv` (the Graviton Beam 3). The repair pass swaps the copies past the cap for the best other gun first, emptying the mount when nothing else fits, and neither its later swaps nor the flux balance add copies past it. Done: `weapon/NpcWeaponCaps`.

### Other inflaters

- Better Variants is removed from the playthrough once the pipeline is in, since the pipeline does its job: elite fleets with a game plan, fits that make sense, and officers matched to them. Today it registers 11 vanilla factions with Variants Lib, which on fleet spawn swaps members to hand-written variants, installs an inflater that never autofits and replaces 40% of those fleets with its own themed fleets; Variants Lib does nothing for factions no mod registers. The pipeline doesn't need to cooperate with it. While both are installed during development, fleets Variants Lib already inflated skip the weapon step and splashes and still get everything after it.
- Nexerelin has no inflater of its own; it uses vanilla's for invasion, response, special forces and mercenary fleets, so our inflater reaches them.
- MagicLib, Secrets of the Frontier, NSP, Knights of Ludd, IndEvo, Nightcross, RAT, More Planetary Conditions, AotD and our own Star Charts set inflaters for their boss and special fleets. Fleets whose inflater isn't vanilla's or ours keep their weapons as built.

### Splashes

`getAvailableWeapons()` returns the ship's palette plus a few foreign weapons, so a Tri-Tachyon ship can carry a Daythorn. A splash still has to share an autofit category and level with the template weapon it replaces, so it lands where a comparable weapon was.

Everything is read from loaded data, not hand tables:

- A faction's weapon profile comes from the weapons it already knows: share by weapon type, damage type, beam against projectile, and typical tier.
- A foreign weapon's fit for a faction is its closeness to that profile and to the role profiles of the faction's own weapons, raised when stock variants of hulls the faction knows mount it, and when markets the faction or its allies own sell it.
- Never splashed: built-in-only weapons, zero rarity, weapons with the SYSTEM hint or tagged `restricted`, `no_drop`, `omega`, `threat` or `dweller`, and a short mergeable CSV for what slips through. `no_dealer` and `no_sell` don't stop a splash: they mean "not sold", and vanilla and many mods give such weapons to fleets on purpose (Lion's Guard fields the Kinetic Blaster).
- Autofit can only place a weapon through its category tag, so a splash candidate needs one, and one that agrees with its role profile: a beam tagged only kinetic, or a projectile tagged beam, would land in the wrong slots, so it stays with the factions that already know it. Only 21 of the 502 audited mod weapons have no category tag, 17 of them restricted, so this costs little.
- Splashes also give orphaned weapons a way into fleets: some mods tag weapons for factions that don't exist (`pirate` instead of `pirates` on 24 weapons, `remnants`, `mercenary`), so no faction knows them today.
- How often: a small table over vanilla fleet types (pirates, mercenaries and scavengers often, faction patrols rarely), and each elite plan sets its own splash chance in the editor (every plan at 30% for now), which replaces the table's rate; a table row at 0, such as automated ships, still stops splashes. Splash tier follows fleet quality. The rate counts only ships with room for a splash: a ship first checks that some slot can take a candidate, and only then rolls the chance on its own seed, so its splash depends on its own fit alone, however many ships are fitted together.
- Wings splash too, so carriers don't always fly their faction's own fighters. After the weapon splashes, a ship with a fighter bay it can refit rolls the same fleet rate again on its own seed, and on a hit one bay's wing becomes a wing its faction doesn't know, with the same role, a close OP cost (closer costs picked more often) and the same tier cap, when the OP allows it. Built-in wings never change. Never splashed: wings tagged `restricted`, `no_drop`, `omega`, `threat` or `dweller`, zero rarity, wings no faction knows, and a short mergeable CSV for what slips through. Automated wings (tagged `auto_fighter`, or every fighter needing no crew) splash only onto automated ships, except wings a mergeable whitelist names because crewed carriers fly them normally, like the Wasp and the Mining Drone; the stops above still apply to whitelisted wings. Built: `splash/NpcWingSplashPool`, `splash/NpcWingSplashes`, `splash/NpcAutomatedWings` and `inflate/NpcShipWingSplashes`, swapping through `NpcSlotSwap.swapWing`; exclusions in `npc_wing_splash_exclusions.csv`, the whitelist in `npc_wing_splash_automated_allowed.csv`.

### Role bias

The role and elite plan reorder the palette before the autofit picks: long-range candidates first for artillery and siege plans, short-range for Safety Overrides builds, point defense for escorts and screens, strike weapons for strike plans. Only splashes and an elite plan's weapon weights add weapons the palette didn't have.

The ship's main focus (see Focus and supplements under the tree) is chosen from the template's weapons before the fit, and its family goes first in the palette within each autofit category, so autofit swaps a minority weapon toward the focus where the template's category allows. In slots the template filled with another family, candidates that fill the job's gap go first, so those slots carry supplements rather than stray weapons. How hard this pushes follows build quality: low-quality fleets get no focus bias and keep the fit autofit leaves.

### Hull mods

The autofit is offered only the template's own removable hull mods, the main hull's and each module's kept apart, and the extras it would add by itself (Flux Coil Adjunct, Flux Distributor, armour mods with spare OP) are blocked, so it adds none of its own. Template s-mods count against the fleet's s-mod budget as in vanilla. After the fit, `NpcHullModConversion` turns the template's removable hull mods that have an equivalent node into nodes and frees their OP, as today. Hull mods with no node, mostly from other mods, stay on the ships whose variants carry them. Built-in and permanent hull mods stay.

### Symmetry

Splashes, swaps and removals act on mirrored slot pairs together, so a ship stays symmetric. A slot's partner is the slot of the same size and type at the mirrored position and angle, found from the hull's slots, not a hand table; a slot with no partner is free. Asymmetry is allowed on purpose for pirates, scavengers, the Luddic Path and a small chance for other fleets (placeholder one in twenty ships), which then treat each slot alone.

### Weapon diversity

Installing more mods should make NPC fleets more varied. Today it barely does: autofit draws only from a faction's known weapons, a mod's weapons reach a faction only when that mod edits the faction's file, and weapon-only mods rarely do, so their weapons appear in faction fleets only as rare splashes. The hard rules make each ship tidier, which narrows it further unless variety moves between ships and fleets. Four changes, all inside the weapon step and all still bound by the hard armament rules, so variety never produces a fit that breaks them:

- Kindred weapons. Each faction adopts foreign weapons that closely match its own weapon profile (the same closeness splashes use) as if it knew them, instead of only as splashes. A weapon-only mod's ballistics join the low-tech factions whose arsenals they resemble and its energy weapons the high-tech ones; a mod faction's vanilla-like weapons reach vanilla factions, and the other way round. The closeness a weapon needs and the share of picks kindred weapons may take are placeholders (closeness in the top quarter of foreign weapons, at most 30% of a fleet's picks). Markets the faction or its allies own that sell a weapon raise its closeness. The never-splashed exclusions apply. Built: `splash/NpcKindredWeapons` picks the closest quarter of the eligible foreign weapons at or above the splash closeness, held per faction in `NpcSplashPool`; `inflate/NpcKindredPalette` lists each one in a ship's palette with the chance vanilla would give it as one more known weapon of its category, size and tier (the tier's availability at the fleet's quality times two picks among the known weapons sharing that group), at most 30% of the palette's listings, and the audit and flux rebuild see them as known. A fleet whose splash table row is 0 (automated ships, Remnants, Omega, derelicts) adopts none; an empty table doesn't stop them. The 30% caps the palette, not the fitted mounts; the cohesion report measures the fitted share. Not built: the market boost, since market stock changes between inflations and would break same ship every time.
- Variety between ships. When several candidates for a slot score within a small margin of the best (placeholder 10%), the ship picks among them by its own seed instead of always taking the top one. Within a fleet, a weapon already fitted on ships of the same hull scores slightly lower (placeholder 10% per repeat), so two ships of one hull rarely carry the identical loadout. Built: `inflate/NpcShipVariety` runs after the autofit, before splashes. Mounts that took the same weapon for the same template weapon change together; the candidates are the palette's weapons sharing the autofit category the slot used, at most the higher of the template's and the fitted weapon's level, with the autofit's range, arc and size rules, affordable and keeping the hard armament rules, and the close ones score within 10% of the best level, keeping only those the ship's palette biases (role, focus and gap) rank highest, so variety never trades a weapon the ship leans toward for one it doesn't. The repeat penalty is taken to its limit and read from fleet order, so it needs no other ship's fit: the first ship of a hull picks a close weapon by the fleet's seed, and the k-th ship of that hull takes the k-th close weapon after it, so ships of one hull take turns whenever two or more are close.
- Splashes scale with the installed weapons. A fleet type's splash rate rises with the number of eligible foreign weapons loaded, so a heavily modded game shows more of them (placeholder: the table's rate at vanilla's count, rising to double at four times as many). Built: `NpcSplashRates.scaledByLoadedWeapons` with vanilla's 84 eligible weapons as a named constant, checked by `VanillaSplashPoolTest`.
- Outlier guard. A weapon far outside the loaded weapons' normal range (placeholder: damage per OP, range or burst above three times the highest vanilla weapon of its size) is never adopted as a kindred weapon or splashed; a faction that knows it natively still fields it. Every flagged weapon is listed in an outlier report (mod, weapon, the stat that flagged it and by how much, and what it was kept out of), run across the whole mod pool, so unfair exclusions can be found and released through a mergeable allow list. Built: `splash/NpcOutlierWeapons` holds the vanilla highest values per size, guns and missiles apart, as named constants (damage per OP is sustained damage per second for guns and beams and one engagement's damage for missiles; weapons costing no OP aren't measured on it), and `NpcSplashPool` leaves flagged weapons out of the foreign pool; the allow list is `npc_outlier_allow_list.csv`. `VanillaOutlierLimitsTest` recomputes the constants from the game data and checks no vanilla weapon a faction fields is flagged; `NpcOutlierReportTest` (opt-in, `-Dexiledsector.outlierReport=true`) writes `src/test/resources/npc/outlier_report.txt` across the whole mod pool.
- Same ship every time. Kindred weapons, close-score picks and repeat penalties read only the fleet's seed and loaded data, so reinflation and save loads rebuild the same ships.

The cohesion report measures it: distinct weapons per fleet and per faction, the share of picks from kindred weapons and splashes, and the share from mods, run once on vanilla data and once on the playthrough mod list's weapons, hulls and factions. Built: `NpcWeaponDiversity` in the cohesion and mod pool reports, with kindred weapons and variety as switchable rebuilt steps.

## 4. Tree

The builder reads the fitted weapons. Grants, hull mod conversion, role, payoff, goals and integration run as today, with these changes.

### Tree OP budget

A tree takes its free allocations from the ship's level first, which give most of its nodes, plus paid nodes up to a share of the OP freed by the hull mods it converts into their nodes (placeholder 60%, `NpcFreedOp.PAID_NODE_OP_SHARE`). OP left after weapons and kept hull mods never buys nodes, so the tree never takes OP the weapons or flux could use. The rest of the freed OP, and any of the share the tree doesn't spend, goes to vents and capacitors in the flux balance (section 5); a ship that skips the flux balance (another inflater, or its fit already settled) has its vents, then capacitors, cut or filled to the OP the tree leaves. Every later step reads the tree's cost from its record (paid nodes times the hull size's node cost): the flux balance's reserve, the imprint on reinflation and the audit's swap budget, so a reinflated ship gets the same reserve and the same fit. Done: `ship/NpcFreedOp`, `build/NpcNodeBudget`, `NpcFluxBalance.fitVentsAndCapacitorsAroundTree`.

### Faction volume grants

Faction volume nodes give a faction its build themes, and they now come as NPC grants matched to each ship's loadout instead of through the tree. Today a faction NPC socketed its faction's wormhole anchor and pathed into the volume (`NpcFactionVolume`); that goes. NPC trees stay in the core volume, and the volume reaches ships as granted nodes, through the same grant Star Charts uses to give enemy fleets a notable.

Before the tree is built, each ship of every faction fleet whose faction has a volume (`npc_faction_volumes.csv`) is offered up to 5 notables from that volume and up to 6 of its small nodes, all free. Star Chart fleets get them too, for the faction each fleet is drawn from, on top of their chart grants. Factions without a volume, modded factions included, get none; they aren't mapped to the nearest vanilla volume.

- A notable is granted only when it fits the ship's loadout, judged from the weapon role profiles, the focus, the defence layer, fit facts and the notable's `never` and `first` rows: Lion's Gaze to a Diktat ship whose focus is beam, Ion Cascade to a Tri-Tachyon ship whose weapons score high on disable, League Sniper Training (energy weapon range per point of sensor strength) to a Persean League ship whose focus is energy. A ship with nothing that fits gets fewer grants or none; a Diktat ballistic ship gets shield and flagship notables, never Lion's Gaze.
- The faction builds in `npc_build_cohesion.md` lean the picks, so a ship's grants cluster into one of its faction's builds instead of a sample of the volume.
- The small nodes are taken from the wheels of the granted notables, the themed small nodes that lead into each one, first wheel first.
- How many grants a ship gets follows build quality and level (placeholder: pirates and low-level fleets 1 notable and 2 small nodes, faction fleets 2 and 3, uncapped fleets up to 5 and 6; Star Chart fleets read their quality from the chart as for the rest of the pipeline). Flagships and ships with anchor jobs take the fleet-job notables (Lion's Roar, Honor Guard, Shared Fate and the like) before others do.
- Hull legality applies as on the tree: hull size limits, conflicts with built-in hull mods, and locked wormholes such as Omega before the Omega gate opens.

The tree then builds around the grants. They count as taken for synergies (`npc_synergies.csv`), payoffs and fit facts, so a ship granted League Sniper Training values the sensor strength nodes on the core tree, since each point now adds energy weapon range, and a ship granted Lion's Gaze values beam damage and beam split nodes even more. Grants cost no nodes and don't count toward the identity's minimum shares.

Volume anchors stop riding on NPC ships, so they need another way to drop. The loot plan dropped a carried anchor in half of won fights; the battle loot roll takes that over and rolls the defeated faction's anchor at the same rate.

### Build identity

Before the payoff, each build fixes three things. Roles, the elite plan and personality lean them; randomness stays in which role, payoff and route a build takes, not in whether it has a direction.

#### Focus and supplements

Every ship has one main focus among five families: ballistic, non-beam energy, beam (offensive beams only), missile and strikecraft. Weapons of other families can stay on the ship as supplements that fill roles its job needs and the focus lacks; a builder mixing beam and non-beam nodes, or chasing every family it carries, gets a weaker ship.

The focus comes from the hull's own hints first, since they also decide how the AI flies it:

| Hull hints | Vanilla hulls | Focus |
|---|---|---|
| `CARRIER` | Astral, Heron, Condor, Gemini | Strikecraft; the guns are support and point defense |
| `CARRIER, COMBAT` | Legion, Mora, Drover | Battlecarrier: its gun family and strikecraft, both main |
| No `CARRIER`, with bays | Odyssey, Tempest | A gun family; the wings only feed the escort and roaming wing facts |
| No `CARRIER`, no bays | Most warships | The gun family carrying the most mount weight from `NpcWeaponShare` |

Mount or OP counts alone misread carriers: an Astral's six bays weigh 24 against 26 of guns, and the Astral Elite spends 80 OP on wings against 85 on Graviton Beams and Squalls, although its damage is its wings.

Hints hold for vanilla but not for modded hulls. Of 380 modded hulls with bays, 265 have no `CARRIER` hint, and many of those are carriers by design: Caymon's "Converted Carrier" and "Assault Battlecarrier" are hinted `COMBAT` only, as are DEX's "Automated Fleet Carrier", HTE's "Battlecarrier", NSP's "Supercarrier", Roider's "Light Carrier" and Tahlan's drone motherships. So the hull table reads:

- The real bay count of the fitted variant, never the CSV column: hull mods add bays (vanilla `colossus3` through Converted Hangar), and several `CARRIER` hulls list none.
- The hints of the hull spec as skins leave them, since some mods' base hulls get `CARRIER` only through a skin.
- A hull without `CARRIER` whose bays reach half its mount weight (a bay counting as a large mount) is read as a carrier anyway: a battlecarrier when its guns weigh at least as much as a third of the total, a pure carrier otherwise. A `CARRIER` hull with no real bays is read as a gunship.
- Stations and multi-module ships keep their bays on modules, which never carry `CARRIER`, even in vanilla. The parent's focus counts its modules' bays and mounts with its own.

The designation ("Carrier", "Battlecarrier") isn't read, since it's translated text.

Supplements come from roles, not families (see Weapon role profiles). The ship's focus profile is the mount-weighted sum of its focus weapons' role scores; its job (section 2) wants a profile; the gap is what the job wants and the focus doesn't give. A fitted non-focus weapon is a supplement when it fills part of the gap, and only that part counts:

- A beam line ship wants burst and armour cracking its beams don't give, so a Harpoon or an Antimatter Blaster both qualify, whichever its slots and faction offer.
- A missile boat wants sustained pressure between volleys, so a pulse laser or a mauler qualifies.
- An escort wants sustain, point defense and anti-fighter cover and no burst, so it has no burst gap: missiles aren't supplements there and it stays full sustain.
- Point defense counts wherever the job wants it, whatever its family.

Scoring by family and role:

- Nodes serving every weapon (flat damage, rate of fire, range, flux) count for every focus, and energy nodes count for both beam and non-beam, since energy is the parent category.
- Main-focus nodes count fully.
- Nodes serving a role a supplement fills count up to a small share of charged nodes (placeholder 15%): missile ammo and reload when the gap-filler is a Harpoon, energy flux efficiency when it's an Antimatter Blaster. Which tree tags serve which role is the role-to-tags table.
- Every other family's nodes score a fraction (placeholder ×0.2) and never supply a goal.
- Damage type leans within the focus as today. Damage types stay mixed: the line jobs want both shield pressure and armour cracking, so the focus never purifies kinetic against high explosive.

A battlecarrier is the one build with two main focuses; its minimum share splits between them (placeholder 30% each) instead of one 50% focus.

#### Defence layer and range band

The defence layer is shield, armour or phase; hull is never a defence layer. Phase ships defend with phase and armour together, weighted half each (placeholder 50/50). Shieldless ships take armour. Shielded ships take shield, or armour when they have heavy armour (the `HEAVY_ARMOUR` fact), weighted by how much of each they have and leaned by the role. Nodes on the chosen layer score as on identity; nodes on the other layers score a fraction (placeholder ×0.3). On a phase ship phase and armour nodes both count, each at its half weight, and shield nodes are off. Hull nodes are neither: they score as plain leftovers and never get the identity bonus.

The range band is long for most builds and close for Safety Overrides builds. It replaces the role's own range leaning for goals; personality still leans scores within it. On a battlecarrier the band applies to its guns, so the carrier role's lean away from long range doesn't starve them. Pure carriers have no band; their guns don't drive the build.

Each axis also has a minimum share of charged nodes (placeholder: main focus 50%, battlecarriers 30% per focus, layer 20%). The minimums are hard floors: while one is below its share, goals come only from the axes still short of theirs, and the weight of an unmet axis rises with every node spent elsewhere, so builds neither drift nor stack one tag to the exclusion of everything else. Done: `NpcIdentityShares.floorUnmet`, `NpcGoalPursuit`.

Shielded ships with strong armour and an average or weaker shield split the layer 50/50 like phase ships. Armour score is the hull's armour over the median of its hull size; shield score is the size's median shield efficiency over the hull's, times its arc over 180 (front) or 360 (omni), the arc share capped at 1. When the armour score is at least 1.0 and the shield score is from 0.6 to 1.0 the layer splits; a ship strong at both doesn't; otherwise the pick works as above (placeholders). Done: `identity/NpcLayerBalance`, `NpcBuildIdentity.layersFor`.

Phase-layer nodes score nothing on ships that can't phase, rather than the off-layer fraction. Done: `NpcNodeScoring`.

A node can name the defence layers it relies on in the `layers` column of `npc_node_tags.csv`: a build whose layers miss one never takes it, and it serves each layer it names. Unstable Shields names armour, since AI pilots now drop it between volleys and take those hits on armour: shield-only builds never take it, and shielded builds defending with armour favour it, helped by its synergies with the plain armour nodes. Done: `NpcNodeTags.layersOf`, `NpcBuildIdentity.lacksLayerFor`, `NpcBuildContext.neverTaken`.

### Targeting core first

Like vanilla, where ITU or DTC is on almost every warship, every gunship build that isn't a Safety Overrides build takes a targeting core first: Integrated Targeting Unit, Dedicated Targeting Core or Unified Targeting Core, whichever is reachable and allowed for the hull size, by score among them. It comes before the payoff, so small budgets still get it. Only the template's hull mods and a slot buildaround's required nodes come earlier (`build/NpcBuildaroundNodes`): every required node, however many, is taken before the targeting core and the ordinary goals, through its volume's anchor when it sits outside the core volume, even when it is a logistics or campaign-only node the tree would otherwise skip.

- A converted ITU or DTC already counts.
- Ships whose built-in hull mods conflict with all three skip it, as legality already does.
- Carriers, pure carriers and battlecarriers alike, take Unified Targeting Core first whatever their wings, for raising gun and fighter weapon range together, and never Integrated Targeting Unit or Dedicated Targeting Core, even when Unified Targeting Core is out of reach or not allowed for the hull size.
- Phase ships take one only when it's within a short reach (placeholder 3 nodes).
- If the nearest one costs more than a share of the budget (placeholder half), the build skips it and the payoff comes first.

This replaces the `first` row on Unified Targeting Core with a general step; the column stays for other nodes.

### Shield layer first

Shielded ships whose layer includes shield take shield-layer nodes right after the targeting core and any aura reservation, until the layer's share of the budget is met: Hardened Shields first when it's reachable and legal, then the other shield nodes, by score. Each pick, path included, is capped at the layer's share of the budget, so a Hardened Shields farther away gives way to a closer shield node instead of spending the nodes the payoff needs. Shield Shunt serves the armour layer and is left to its own design. Done: `build/NpcShieldLayerFirst`, the `SHIELD_LAYER` stage in `NpcTreeGeneration`, Hardened Shields serves the shield layer through its existing shield theme tag in `skill_types.json`, so it needs no NPC node tag.

### Building around elite modifiers

A ship with an elite modifier treats it as a fixed part of its identity, read before the payoff:

- Aura ships take flux reservation nodes first, after the targeting core, until the reserved share is back under a threshold (placeholder 15% of capacity), then score aura effect and aura area nodes as on identity. The tree's own aura nodes count toward the reservation like the granted ones, so an aura ship takes a tree aura only when its reservation can carry it.
- Critical strike ships score critical strike chance and multiplier nodes as on identity, and their scoped forms only for the ship's focus family (ballistic critical strike chance on a ballistic ship, not beam). Critical strike payoffs come ahead of the role's own payoffs when the role allows them. Critical strike nodes are found by their effects; if that proves awkward, a `critical` theme tag joins `theme_tags.csv`.

### Valuing routes, not goals

A goal's value becomes the score of the goal plus the scores of the new path nodes to it, over the path's cost, so a route through Ballistic Weapon Damage nodes to Ballistic Rangefinder beats a route through affinity to something nearer.

- Path node scores use the identity: off-focus and off-layer small nodes score their fraction.
- Affinity is worth what the build's affinity-scaled nodes get from it, counted in whole steps. Until the build has such a node, affinity small nodes score as plain travel.
- Fillers and leftovers pick by the same scores, so spare nodes deepen the focus.
- The squared sharpening stays, applied to the route value.

### Payoffs and roles

- Role payoffs are filtered by the main focus and defence layer: an artillery build on a ballistic ship can't anchor on Modular Bolt Coherer, a shield bastion can't anchor on Domain-Pattern Laminate.
- Role fit reads the identity. Support needs a real point defense share (placeholder 25%) before a gun ship can roll it.
- A role with no payoff left after filtering falls back to its highest-scoring reachable notable or keystone on identity.

### Power

`npc_node_tags.csv` gains a `power` column on notables and keystones, a coarse scale (placeholder 0.6 utility, 1 normal, 1.6 build-defining) that multiplies their score, so a notable that changes how a ship fights beats one that is a vanilla hull mod with a number raised. Empty means 1, so other mods' volumes still work. The cohesion data test checks every value is on the scale.

### Fit facts

The focus also reads how the weapons fire, from the same role profiles and spec data, so notables with fit-specific trade-offs go where they work: projectile share and slow projectiles (Particle Accelerator), weapons with spread (Stiff Mounts), low damage per shot (Anti-armor Ammunition), regenerating against limited ammo (Reloader, Missile Prefabricator), guided against unguided missiles (Torpedo Spec), and weapon flux against dissipation (Weapon Inhibitor, Flux Overdrive, Flux Generator). Mount-share thresholds as facts: ballistic and energy at least half, beams at least a third, missiles at least half, limited-ammo missiles, small turrets. They live in `NpcWeaponShare` and become `NpcRoleFact` entries for the `never` and `first` columns. Exploration Refit, which only costs CR in battle, becomes `never=true`.

### Fast hulls

A hull is fast when its base top speed is in the top quarter of its size among the loaded combat hulls (stations, modules, civilian hulls and fighters left out, D-hulls left out of the measure), worked out once per load. On a fast hull mobility nodes, found by the `mobility` theme tag or a raised top speed or maneuverability, score at a fraction (placeholder 0.3) wherever the builder scores nodes; a role's positive mobility focus is cut by the same fraction, roles led by mobility fit by that fraction, and volume grants whose first tag or effect is mobility are only taken once no other notable or wheel node fits. Slower hulls are unchanged. Lives in `ship/NpcFastHulls` and `scoring/NpcMobility`.

## 5. Flux balance

Autofit fills every slot, but a ship whose guns out-burn its dissipation by too much fights badly, and an empty or downsized mount is often the better fit. Flux is balanced after the tree, because nodes change dissipation, capacity and weapon flux cost, and the balance step can hand OP back to the tree.

The measure is the ship's sustained non-point-defense weapon flux per second over its dissipation, both read from the member's stats with the tree and vents applied (weapon spec sustained flux per second times the ship's flux cost modifier for that weapon type, dissipation from the stats after the tree hull mod applies). Missiles without flux cost and point defense don't count.

The target band follows the role and range band (placeholders): artillery and line ships up to 1.2, brawlers and strike ships up to 1.5, Safety Overrides builds up to 1.5 of their doubled dissipation, phase ships up to 1.0, battlecarriers' guns up to 1.0. A ship with Flux Generator keeps its guns within what its dissipation covers at the flux level the generator holds, after Flux Overdrive raises weapon flux costs at that level (at 50% held flux and Flux Overdrive's 30%, up to 1 ÷ 1.15), so firing never pushes it past the generator's floor. Pure carriers' guns are never lightened: they are support and point defense, and the ship fights through its wings. Their refills in step 6 keep to the battlecarriers' limit of 1.0, as do refills on a ship without dissipation. A single weapon group above two thirds of dissipation also counts as over.

The loop:

1. Fill vents, then capacitors, with the OP left after weapons, kept hull mods and the tree's node cost (at most the tree's share of the OP its converted hull mods freed, see Tree OP budget), also on pure carriers and ships without dissipation, which get only this step and the refill, in the ratio the role wants (placeholder: vents first to their cap, phase ships and aura ships with capacity still reserved capacitors first).
2. Measure. Within the band, stop.
3. Over the band: take the weapon pair contributing least to the job's wanted profile per unit of flux (off-focus weapons that fill no gap first, then supplements, then the focus; never point defense the job wants, never the last weapon of the focus) and downsize it to a cheaper weapon of the same autofit category in the palette, or empty it if there is none. Symmetric ships act on mirrored pairs.
4. The freed OP goes to vents and capacitors until they are full, then to the tree: if the ship's level allows more nodes than its OP did, the builder grows the extra nodes by the normal goal pursuit.
5. Repeat from 2, at most a few times (placeholder 6), and never below a floor of fitted mount weight (placeholder 60%).
6. Refill every empty mount, both those the loop emptied and those the fit left empty (the loop's own first, then the rest largest first), with the offered weapon of the highest standing and value that fits the slot, the OP left (taking capacitors back, then vents; phase and aura ships vents first) and the band. A mount ends empty only when no offered weapon fits; elite fleets never refill with a stray. Done: `NpcFluxLoop.refillEmptyMounts`.

The identity is fixed in step 4 and not recomputed here, so removals that take off-focus weapons only sharpen it. The tree never shrinks in this step. A ship still over its OP once its vents and capacitors are gone drops weapons, but keeps its last focus weapon, or its last weapon if it has no focus weapon, even if that leaves it over its OP.

## 6. Officers

Officers keep their level, skill count and elite count; their skills are re-picked from the build:

- Ballistic Mastery, Energy Weapon Mastery or Missile Specialization for the main focus, Point Defense for escorts and screens; strikecraft focus leans on the officer skills that help the ship survive while its wings fight.
- Field Modulation for shield and phase layers, Impact Mitigation and Polarized Plating for armour.
- Gunnery Implants for long-range ships, never with Energy Weapon Mastery on close-range energy builds.
- Target Analysis, Helmsmanship, Combat Endurance, Damage Control, Systems Expertise and Ordnance Expertise to fill out.

Elite slots go to the focus and layer skills first. Fleet commanders keep their fleet skills, leaned by the elite plan. AI-core officers, Atlas officers and other officers with their own skill rules keep them.

## 7. Fleet audit

After every ship is built, the fleet is checked as a whole:

- damage coverage, summed from the line ships' role profiles: shield pressure and armour cracking both present,
- point defense and anti-fighter cover in proportion to the fleet's size,
- every role the elite plan needs filled,
- line ships sharing a range band.

A failure swaps one ship's role or weapon bias and rebuilds that ship only, not the fleet. At most one or two repairs per fleet (placeholder 2). Among weapon swaps that repair a check equally, the planner takes the one closest in OP cost to the weapon it replaces, so a repair doesn't downgrade a ship to the cheapest weapon that passes (`NpcAuditSwapPlanner`).

## Build quality

How strictly a fleet follows its identity and power is a fleet-strength dial, read from the NPC level category and fleet difficulty. Focus purity is the main lever: a ship that mixes weapon families and the nodes for each is weaker than one that commits.

| Build quality | Weapons | Tree |
|---|---|---|
| LOW: pirates and low-level fleets | No focus bias; the fit stays as autofit leaves it, mixed families allowed; more low-tier splashes | Identity cuts at half strength (placeholder off-focus ×0.6), any fitted off-focus weapon counts as a supplement whether or not it fills a gap, no power column, lower sharpening |
| FACTION: faction fleets | The focus family first in the palette; gap-filling candidates first in other families' slots | Full identity and route scoring as above |
| UNCAPPED: Star Chart fleets, Atlas officers and elite fleets | As faction fleets, and flux balance removes off-focus weapons that fill no gap first | Supplement nodes only for roles that fill the job's gap, off-focus nodes never taken as goals, payoffs or fillers (a path may still cross one), power weighted most, higher sharpening |

Every elite fleet and every Star Chart fleet builds at UNCAPPED; other fleets build at LOW when they are low level, else at FACTION. Older saves' stored ELITE reads as UNCAPPED. Elite ship modifiers (section 2) come with the ship's buildaround.

Opponents then get harder because the builder plays better, not only because they have more nodes.

## Timing

Today trees can be grown before inflation by the time-budgeted sweep, and applied in `NpcFleetInflationListener`. In the pipeline the tree follows the weapons, so a fleet's weapons, tree, flux, officers and audit run together when it inflates, or the sweep inflates fleets itself through our inflater ahead of time. Themes and names stay at spawn. Reinflation reads the stored seed and theme and rebuilds the same fleet.

## Measuring it

`NpcCohesionReportTest` gains, per archetype and node count (15, 25, 40, 60):

- the share of charged nodes on the identity (focus, supplements, layer or band),
- the number of goals off the identity,
- the focus each carrier and battlecarrier archetype gets from its hints,
- the share of travel spent on affinity,
- how often a non-Safety Overrides build has a targeting core, and how often a Safety Overrides build has one (must be never),
- flux balance before and after the flux step, and the share of mount weight left fitted,
- for each archetype, which fitted weapons count as supplements and which gap each fills,
- for each faction archetype, the volume notables and small nodes granted, and which loadout fact chose each,
- for aura ships with 1, 2 and 3 auras, the reserved share before and after the tree; for critical strike ships, total critical strike chance and the share of charged nodes on critical strikes.

Fixture archetypes gain installed hull mods and real weapon loadouts from vanilla variants, so conversion and flux balance are part of the numbers. Placeholders are tuned against the report.

The paper fleet power behind the tuning comes from the opt-in cohesion noise run, one JVM per seed. A quick pass over seeds 1 to 5 shows whether a change moves anything:

```
mvn -q -pl exiledsector-skill-tree -am test -Dtest=NpcCohesionReportTest -Dsurefire.failIfNoSpecifiedTests=false -Dexiledsector.npcCohesion=true -Dexiledsector.paperSeeds=1-5 -Dexiledsector.paperJvms=4 -Dexiledsector.paperJvmHeap=4g
```

A change worth keeping is then confirmed over seeds 1 to 15, which also rewrites the checked-in report:

```
mvn -q -pl exiledsector-skill-tree -am test -Dtest=NpcCohesionReportTest -Dsurefire.failIfNoSpecifiedTests=false -Dexiledsector.npcCohesion=true -Dexiledsector.paperSeeds=1-15 -Dexiledsector.updateGolden=true -Dexiledsector.paperJvms=4 -Dexiledsector.paperJvmHeap=4g
```

Four JVMs with 4 GB each fit 28 threads and 32 GB; if a seed runs out of heap, use `-Dexiledsector.paperJvms=3 -Dexiledsector.paperJvmHeap=6g`. The report lands in `exiledsector-skill-tree/src/test/resources/npc/cohesion_noise_report.txt`, or `cohesion_report.txt` without a seed list. The comparison of the first five seeds against the full mean only shows when more than five seeds run.

`-Dexiledsector.cohesionSections=headline,speed` limits both reports to the named sections and skips the fleets only the others need, so a headline check doesn't rebuild every switched-off step. Without it every section runs. The sections are `headline` (power against vanilla autofit), `cohesion` (tree waste and job mix), `speed` (top speed gains and the fast quarter), `themes`, `steps` (each rule or part switched off and rebuilt), `op-share` and `node-count` (the two sweeps), `dividend` (transplanted trees and hull mods) and `diversity` (weapon diversity, armament rules and audit repairs). The noise run only reports `headline`, `steps`, `diversity` and `speed`.

The slow report suites in skill-tree tests stay out of the normal build: `NpcCohesionReportTest` in `skills/npc/build`, `NpcEliteModifierReportTest`, `VanillaSplashSampleTest` and the splash rate check in `NpcSplashAutofitTest` (300 fleets per fleet type through the real table) run only with `-Dexiledsector.npcReports=true`; the rest of `NpcSplashAutofitTest` runs in the normal build on smaller samples. The build rule checks the cohesion suite used to hold run in `NpcBuildRulesTest`, and the vanilla splash pool checks in `VanillaSplashPoolTest`, both in the normal build.

```
mvn -q -pl exiledsector-skill-tree -am test -Dtest=NpcCohesionReportTest,NpcEliteModifierReportTest,VanillaSplashSampleTest,NpcSplashAutofitTest -Dsurefire.failIfNoSpecifiedTests=false -Dexiledsector.npcReports=true
```

## Steps

1. Report metrics first, so every change is measured against today. Done: `NpcCohesionReportTest` and `NpcArchetypes` in skill-tree tests write `target/npc-cohesion-report.txt`.
2. Weapon role profiles: the axis percentiles from derived stats, the jobs table, the axes-to-tags table and the overrides file, with a test that prints every loaded weapon's profile for review. Done: `skills/npc/weapon/` (`NpcWeaponProfiles`, `NpcWeaponProfiler`, `NpcJobs`, `NpcAxisTags`, `NpcWeaponOverrides`, `NpcJobGap`, `NpcFittedSupplements`), data in `npc_jobs.csv`, `npc_axis_tags.csv` and `npc_weapon_overrides.csv`; review dump in `VanillaWeaponReviewDumpTest`.
3. Shared NPC grant source in core, with Star Charts' fleet modifiers, enemy aura ships and elite ships moved onto it and their saved memory keys read into the new form; X view listing by source. Done: core `exiledsector.skills.npc.grant` (`NpcGrants`, `NpcGrantWriter`, `NpcGrantSource`, origins and migrations registered by domains); Star Charts writes through it and migrates old keys on read (`ChartLegacyGrants`).
4. Build identity in a new `NpcBuildIdentity` (focus from hull hints, real bays and mounts, supplements from the job's gap, layer, band, minimum shares), and the focus and layer cuts in `NpcNodeScoring`. Done: `skills/npc/identity/` (`NpcBuildIdentity`, `NpcWeaponFamily`, `NpcDefenceLayer`, `NpcRangeBand`, `NpcSupplements`), `ship/NpcHullFrame`, `build/NpcIdentityShares`; per-ship jobs in `inflate/NpcShipJobs`; quality tiers in `level/NpcBuildQuality`.
5. Safety Overrides decision, targeting core first with the battlecarrier and pure carrier rules, replacing the Unified Targeting Core `first` row. Done: `identity/NpcSafetyOverrides`, `build/NpcTargetingCore`.
6. Route value in `NpcGoalPursuit` and the fillers, affinity scored by what affinity-scaled nodes read. Done: `build/NpcAffinityValue`, `build/NpcRouteScores`.
7. Payoff filtering and role fit from the identity. Done: `build/NpcGoalPursuit`, `build/NpcRoleChoice` (the fit role is the tree's primary role when allowed).
8. Faction volume grants: notables matched to the loadout, their wheels' small nodes, counts by quality, the tree reading grants as taken; `NpcFactionVolume` and the NPC anchor removed, and the defeated faction's anchor added to the battle loot roll. Done: `skills/npc/faction/NpcVolumeGrants` (picks, counts by quality and level, gates, `requires` axes from `npc_node_tags.csv`), written through `NpcGrants` under a volume origin that scales like tree nodes; every combat ship is offered grants, with or without a tree; the anchor already dropped from `FactionFleetDrops` at the same rate, so loot is unchanged.
9. Our fleet inflater: no hull mods offered, role, focus and gap bias on the palette, mirrored slot pairs. Done: `skills/npc/inflate/` (`NpcFleetInflater`, `NpcInflaterPlugin`, `NpcInflaterAdoption`, `NpcWeaponStep`, `NpcTemplateHullMods`, `NpcPaletteBiases`, `NpcFocusLean`, `NpcSymmetry`, `NpcSlotPairs`); `VariantsLibCompat` moved to core.
10. Flux balance loop, with downsizing and the extra nodes. Done: `skills/npc/flux/` (`NpcFluxBalance`, `NpcFluxLoop`, `NpcFluxMeter`, `NpcFluxImprint`, `NpcFluxSettling`); it runs after the tree and the officer fit from real stats (`NpcFleetLeveller.applyTreeAndSettleFlux`), and a reinflated ship balances the same way once its tree is reapplied, reading a stored per-ship imprint instead of measuring again, so it comes out the same. A balanced variant is tagged; an untagged one whose fit record was lost (a load wiped it, or another mod swapped the variant) rebuilds the record from the fitted ship. The bare baseline leaves out the tree hull mod and every hull mod the tree installed, and OP is priced after refreshing the variant's cached OP-cost stats. Spare OP is not turned into extra nodes, since a finished tree can't be extended cleanly; it goes into vents and capacitors.
11. Splashes: faction weapon and role profiles, exclusions, splash rates by fleet type. Done: `skills/npc/splash/` (`NpcSplashPool`, `NpcFactionWeaponProfile`, `NpcStockMounts`, `NpcAutofitRules`, `NpcSplashRates`) and `inflate/NpcShipSplashes`, placed after the autofit by the game's category, SR and missile arc rules on mirrored pairs; rates in `npc_splash_rates.csv`. Wing splashes, one bay per hit by role and OP cost closeness, are done in `splash/NpcWingSplashPool`, `splash/NpcWingSplashes` and `inflate/NpcShipWingSplashes`.
12. Themes and fleet names at spawn, stored with the seed; names drafted for approval. Done, since replaced by elite fleets: `skills/npc/elitefleet/`, `effects/NpcEliteFleetListener`, `npc_elite_plans.csv` (see `npc_build_plans.md` step 10); names approved.
13. Personality from role, officer skill re-pick. Done: `skills/npc/officer/` (`NpcOfficers`, `NpcOfficerFit(s)`, `NpcCaptainPersonality`, `NpcOfficerSkills`, `NpcCommanderSkills`); the fit is stored per member and re-applied on reinflation.
14. Fleet audit and repair, reading role coverage from the profiles. Done: `skills/npc/audit/` (`NpcFleetAudit` step machine, `NpcFleetAuditor`, the plan role, damage coverage, point defense, anti-fighter and range band checks, `NpcAuditSwapPlanner`), run from `NpcFleetLeveller` once every tree is built; repairs change a job, a role or stored slot swaps (`inflate/NpcSlotSwap`, reapplied on reinflation and protected from flux balance), and a repair is kept only if the regrown ship improves its check without breaking another, leaves every mount outside its swapped slots filled (weapon swaps) or fills at least as many mounts (job and role changes). Star Chart and all-automated fleets are not audited; older saves' inflated fleets are marked audited, and fleets an older save had already levelled are marked once on its first load to keep the vanilla inflater.
15. `power` column with values for every notable and keystone (a draft for review), and the build quality dial. Done: `power` in `npc_node_tags.csv` read by `NpcNodeTags`, weighted 0 / 0.5 / 1.5 by quality in `NpcNodeScoring` and `NpcVolumeGrants`; `level/NpcBuildQuality` holds the cuts, sharpening and shunning, and each fleet's quality is decided once (UNCAPPED for elite and chart fleets, since elite fleets replaced the roll at the elite share squared) and stored in fleet memory.
16. Fit facts and their `never` and `first` rows. Done: `weapon/NpcFitFactSurvey`, `weapon/NpcFireTraits`, `ship/NpcFitFacts`, `ship/NpcRoleFact`; rows in `npc_node_tags.csv`, at most two `first` goals per build inside the direction allowance.
17. Elite ship modifiers on the grant source: aura and critical strike ship selection stored with the seed, the doctrine-to-aura-item table, and the tree building around them (reservation first, critical strike nodes on identity). Done: `skills/npc/elite/` (`NpcEliteShips`, `NpcAuraReservation`, `NpcCriticalStrikeNodes`), `build/NpcReservationFirst`, crit payoff roles in the `critical_strike_payoffs` column of `npc_roles.csv`; flux balance fills capacitors first on ships whose auras reserve flux. The random picks and their aura table were later replaced by settings on buildarounds (`critical_strike_chance`, `aura_count`, `aura_ships` and `auras` in `npc_buildarounds.csv`, `auras` in `npc_elite_plans.csv`).
18. Tuning against the report. Done: the reports in skill-tree tests write to `target/`: `NpcCohesionReportTest` (identity, focus, layer, supplement, conversion, affinity and targeting core shares per archetype, node count and build quality; flux balance per quality in `npc-flux-balance-report.txt`; supplements and their gaps in `npc-supplement-report.txt`; volume grants per volume and quality), `NpcEliteModifierReportTest` (aura and critical strike ships at 15, 25, 40 and 60 nodes) and `VanillaSplashSampleTest` (the splash rate among ships with room against the table, and the share of ships with room, `npc-splash-rate-report.txt`). Tuned: identity pressure (1 per deficit node, cap 6), low-quality sharpening 1, elite power weight 1.5, reservation-first budget share 0.5, loadout-neutral volume grant weight 0.05; the splash table's rate now counts ships with room for a splash, checked before the ship rolls (`inflate/NpcShipSplashes`). The 50% focus minimum is out of reach on the core tree, which holds few nodes per weapon family, and two auras stay above the 15% threshold since the core tree has eight flux reservation nodes.
19. Weapon diversity: kindred weapons adopted by closeness to the faction's profile, close-score picks by the ship's seed, the repeat penalty within a fleet, splash rates scaled by the loaded foreign weapons, and the diversity measures in the cohesion report on vanilla and on the playthrough mod list (see Weapon diversity under the weapon step). Done except the market boost: `splash/NpcKindredWeapons`, `splash/NpcOutlierWeapons`, `inflate/NpcKindredPalette`, `inflate/NpcShipVariety`, `NpcSplashRates.scaledByLoadedWeapons`; measures in `NpcWeaponDiversity`.
20. Tuning after step 19, one change at a time, each checked over 15 seeds with the cohesion report (FACTION default target 1.3, UNCAPPED at 60 nodes target 2.0). Done, from FACTION default Hegemony 1.54, Tri-Tachyon 1.30, Luddic Church 1.62, Diktat 1.78, Persean League 1.70, independents 1.18, pirates 1.57: the shield layer's picks are capped at its share of the budget, path included (Tri-Tachyon's shield-first step 0.89 to 0.96, Tri-Tachyon 1.30 to 1.40); audit swaps keep near the replaced weapon's cost (the independents' audit step 0.95 to 1.00); themes (now elite plans) lean the palette through their weapon bias (power unchanged within noise, the theme fit table barely moves). Now FACTION default Hegemony 1.51, Tri-Tachyon 1.41, Luddic Church 1.64, Diktat 2.01, Persean League 1.74, independents 1.22, pirates 1.58; UNCAPPED 60 1.93, 1.67, 1.93, 2.64, 2.10, 1.73, 2.21. Tried and reverted: re-picking only part of an officer's skills below elite quality (a quarter at low, half at faction) brought Hegemony to 1.44, Luddic Church 1.55, Diktat 1.60 and pirates 1.53, but independents fell to 1.00 and the paper combat suite's seeds 1 to 5 put Tri-Tachyon (0.99) and independents (0.90) under vanilla autofit at FACTION, below their power with no re-pick at all (1.06 and 1.25), so a partial re-pick is weaker than none for them. Still open: Hegemony, Luddic Church, Diktat, Persean League and pirates over 1.3 at FACTION default; Diktat over 2.0 at UNCAPPED 60; Tri-Tachyon at 0.53 of the old implementation in the paper combat suite. The cohesion report lists audit repairs per faction by kind.
21. Fast factions: officerless personalities from the faction doctrine aggression with one step of role lean, mobility damped on fast hulls, and the speed section in the cohesion report (see Personality and Fast hulls). Done: `officer/NpcCaptainPersonality`, `officer/NpcOfficers`, `ship/NpcFastHulls`, `scoring/NpcMobility`; the paper fleets now read each faction's doctrine aggression, and the rebuilt steps gain `fast hulls`. Measured over 15 seeds with no tuning, FACTION default Hegemony 1.41, Tri-Tachyon 1.27, Luddic Church 1.70, Diktat 2.25, Persean League 1.68, independents 1.22, pirates 1.58; UNCAPPED 60 1.82, 1.61, 1.92, 2.73, 2.15, 1.51, 2.25. The fast hulls step is 1.00 to 1.01 except Diktat (1.18). Fast quarter thresholds on the playthrough mod list: frigates 155, destroyers 90, cruisers 80, capitals 50. Mean top speed gain is 3% to 7% for most factions, 15% for Luddic Church and 14% for pirates, whose fast quarter still gains 23% on average (45% of those ships over 25%). Ships without an officer now run reckless 41% (Luddic Church), 58% (Diktat) and 81% (pirates). The paper fleets don't model personality in combat, so personality only reaches these numbers through the tree's expected personality.
22. Converted Hangar as a build decision. Done: `identity/NpcConvertedHangar` (who, chance and wing cap from `npc_converted_hangar.csv`), decided in `NpcWeaponStep.planFit` and placed with its wing in `NpcFleetInflater.syncUIWithVariant` through `inflate/NpcConvertedHangarFit`, settled in `NpcWeaponStep.finishFits`, capped in `NpcShipWingSplashes`; the frame reads `NpcHullFrame.carrierBays`, the strikecraft supplement and the identity flag live in `NpcBuildIdentity`, and `NpcBuildContext` keeps carriers off nodes that remove all fighter bays.

Step 2 comes first because every later stage reads the profiles, and step 3 before anything that grants. Steps 4 to 8 change the tree builder and can land before the inflater; step 8 reads weapons as autofit leaves them until step 9 lands. Steps 9 and 10 depend on each other; 11 to 17 build on them independently. Step 17 only needs steps 3, 4 and 12, so it can land before the inflater too. Step 19 comes before any further tuning: it changes which weapons every ship carries, so power measured before it, or on vanilla data alone, doesn't reflect a modded game. The paper combat fixtures load the playthrough mod list's weapons, hulls and factions first, then step 19 lands, then tuning resumes on that data.

## Save compatibility

NPC trees are stored per member, so fleets already levelled keep their builds and new fleets use the pipeline. Ships levelled before step 8 keep their socketed anchor and volume nodes until they are rebuilt; recovery already strips both. The elite plan (under the old theme memory key), seed, build quality and all NPC grants live in fleet memory; older fleets without them read as without a plan and ungranted, a stored theme id that names no elite plan leaves its ships unslotted, and a stored ELITE quality reads as UNCAPPED. Chart fleets saved with the old enemy effect keys are read into the shared grant form on load. The variant tag's role field is unchanged.

## Open questions

- Whether ballistic against energy on hybrid and universal mounts should get the same focus push as beam against non-beam.
- Whether vanilla's autofit categories let a beam replace a pulse weapon at all, or the focus push on energy ships mostly happens through flux balance.
- Whether bastion and brawler fold into the defence layer once it exists.
- Whether shielded ships with heavy armour should ever pick armour, or always shield.
- How much randomness to keep at the top of the quality dial before builds per hull become predictable.
- Whether vanilla autofit keeps a template's hull mods when the delegate offers none, or the inflater has to offer the template's own mods.
- Whether beams that deal hard flux can be told apart from the spec, so the shield pressure axis reads them right.
- Whether elite ship modifiers raise loot as Star Chart elite ships raise item quantity.
