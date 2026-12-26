# NPC build cohesion

Status: built except tuning (step 7) and the theme tag gap fills, which wait for review. The `npc_node_tags.csv`, `npc_roles.csv`, `npc_personality_focus.csv`, `npc_synergies.csv` and `star_chart_npc_focus.csv` rows are drafts.

NPC skill trees should have a direction. A build picks a role from its ship, commits to a payoff node in that role, and then prefers the nodes that feed what it already took. Builds don't need to be optimal; they need a reason for their nodes, so a levelled NPC fights like a ship someone built rather than a pile of individually sensible picks.

## Where the builder is today

`NpcSkillTreeBuilder` places chart grants and faction volume grants, converts removable hull mods into their equivalent nodes (freed OP buys extra nodes), then loops: it draws a batch of notable and keystone goals weighted by relevance × tier, walks to the cheapest affordable one, re-searches and repeats, and fills with the nearest small node when no goal is affordable. `NpcRelevance` scores a node by summing its tags' weights. The weights come from the ship (fitted weapon kinds, shield type, armour, bays, phase, permanent hull mods) and are multiplied by the faction and ship system focus CSVs.

What stops builds from cohering:

- Weights never change during a build. A shield notable doesn't make the next shield notable likelier, so builds spread across every theme the ship fits.
- The cheapest goal goes first, so builds sprawl around the root and rarely reach far keystones.
- Goals are weighted by tier (keystone 4, notable 3), but tier says little about direction: many notables define a build more than a keystone does.
- Paths and fillers pick by distance alone. With 60 nodes on a tree of about 1000, a large share of the budget is travel that ignores the build.
- Summing tags favours nodes with many tags over a node squarely on theme.
- Weapon kinds count by presence, so one small missile rack earns the same missile focus as a ballistic main battery.
- Links tags can't see are invisible. `sensors` falls back to its `logistics` parent weight (0.15), so a combat NPC never spends on Sensor Strength, even when League Picket Targeting turns it into range.
- Integrated nodes are picked at random, not from what the build is about.
- Theme tags mostly say which stat a node touches, not which build it serves. 35 of the 234 notables and keystones carry only generic tags (`damage`, `mobility`, `flux`, `hull`, `range`, `weapon`); damage types are barely tagged (`kinetic` 2, `high_explosive` 4, `fragmentation` 2); `range` doesn't say long or short; the charge nodes (Knight's Charge, Freebooter's Charge, Carina Charge, Merite Lunge, Pather's Prow) share nothing beyond `mobility` or `hull`.

## The shape of a build

A build has three parts, and the budget splits roughly between them (placeholder shares):

- A defensive core, about a quarter: shield or armour, whichever the ship is. Hull mod conversion usually covers most of it already.
- The direction, about two thirds: the payoff and everything that feeds it.
- Leftovers: whatever is cheap and useful on the way.

The randomness stays. Which role, which payoff, which route and which secondary nodes all vary, so two NPCs on the same hull still differ.

## Roles

A small set of broad roles, defined in `data/config/exiledSector/npc_roles.csv`. A role only points the build in a direction; it doesn't list a build.

Starting set: brawler, artillery, skirmisher, missile, carrier, bastion, phase striker, support. Each row has:

- `focus`: theme tag and NPC tag weights in the existing `tag:weight` format, parsed like `NpcFocus`. A negative weight (down to -1) makes the role avoid nodes with that tag: carriers and phase strikers avoid `close_range`, carriers and missile ships lean slightly away from `long_range`. Every other role, brawler included, weights `long_range` on top of the ship's own range weight.
- `fit`: how well the role suits a ship, from a small fixed vocabulary of ship facts: weapon OP share by kind, shield type, armour class, fighter bays, phase, flagship. The vocabulary lives in code; the CSV only names facts and weights.
- `payoffs` (optional): notables or keystones that anchor the role well beyond what its tags imply.

Choosing a role: score each role's fit against the ship, multiply by faction and ship system focus as today, and pick one weighted at random. Large budgets (placeholder: 40+ nodes) may add a minor second role at a fraction of its weight. A ship no role fits builds as today.

Weapon share replaces presence. `ShipProfile` gains the fitted OP per weapon kind, built-in weapons included, and the relevance map uses that share instead of a flat 3.

## NPC node tags

Theme tags stay broad because players read them in F1. The builder gets a second, NPC-only tag layer for what theme tags can't say: which build a node serves.

- They live in `data/config/exiledSector/npc_node_tags.csv`: `type` (skill type id) and `tags` in the `tag:weight` format. A separate file keeps `skill_types.json` and the editor untouched and lets other mods merge rows.
- They add to theme tags. A node scores on both; a node without a row scores on its theme tags alone, so new nodes and other mods' volumes still work. A missing row only makes the builder less clever about that node.
- Rows are sparse: only where theme tags can't express the direction. The first pass covers the generic-only notables and keystones, the charge nodes and the range nodes.
- The vocabulary is fixed in code, and a test fails on an unknown tag or a skill type id that doesn't exist. Renamed types go through the existing rename CSVs.
- Vocabulary: `close_range`, `long_range`, `burst`, `sustained_fire`, `flux_pressure`, `anti_fighter`, `tank`.
- Tags describe the trade-off a node asks for or the situation it serves, not the stat it raises. Flat damage nodes get none; speed nodes count as mobility through their theme tags, not as close range; point defense counts as `anti_fighter`; flux dissipation counts as sustained fire, flux capacity as burst and tank.
- Weights run from -1 to 1. A negative weight marks a node that works against the tag. Unstable Injector, which only trades range for speed, is `long_range:-1`; Safety Overrides and the other range cuts are `long_range:-0.5`, so builds around them still often take range. At -1 the tag is ruled out, so a build never takes that node together with a notable or keystone carrying the tag, in either order or on the same path; a small node with an opposed tag scores a tenth. Weaker negatives only lower the score.
- The `never` column takes `true` or a list of ship facts: Safety Overrides and Unstable Injector are never taken by ships with fighter bays. Facts come from `npc_roles.csv` and from the fit facts surveyed from the ship's weapons; facts joined by `+` must all hold. A `never` fact only says the fit has no weapons the node acts on, and never rules out a node that adds damage.
- The `first` column takes a list of ship facts; a ship with any of them takes the node right after its payoff, if the node suits its identity and lies within its direction allowance, at most two such nodes per build. Unified Targeting Core is taken first by carriers whose wings are not mostly bombers (`non_bomber_wings`: at most half the fitted wings are bombers), since range barely helps their strikecraft but their guns still want it.
- Defensive Targeting Array pins wings to their ship, which only suits battle carriers that charge in with bombers for extra burst. Carriers whose wings mostly stay by the ship anyway (`escort_wings`: Xyphos, Sarissa, Terminator, mining drones) never take it, so those wings stay free to escort other ships, and neither do carriers whose wings are mostly not bombers (`non_bomber_wings`, including bays with no wings fitted). It is no carrier payoff. Built in `NpcWeaponShare.escortWingShare` and `NpcRoleFact.ESCORT_WINGS`/`NON_BOMBER_WINGS`.

What goes where: a fact a player would also want stays a theme tag. If Anti Armor Ammunition only works with kinetic damage, `kinetic` belongs in its theme tags, so the damage-type gaps are filled there. A judgement about build intent (how close a node wants the ship, burst against sustained fire) goes in the NPC file.

## Combat priorities

What players rate in vanilla, which the builder now follows:

- Range is close to a default. Every gun ship weights `range` and `long_range` by hull size (placeholder frigate 1.2, destroyer 1.8, cruiser 2.5, capital 3), scaled by how much of its armament is guns and down for fighter bays, never below 0.5. Roles and personalities add to it, so most non-carrier builds take a range notable or keystone; Unstable Injector builds skip it through the opposition rule.
- Mobility and peak time matter most on small hulls and fall with size (placeholder mobility 1.6 to 0.5, peak time 1.2 to 0.6); stations barely weigh mobility.
- Defence follows the hull. Shield nodes are worthless without a shield; shieldless hulls weight armour, hull and `tank`; phase ships want flux capacity.
- Damage type leans the build: the kinetic share of the guns raises `flux_pressure`, the high explosive share raises `burst`.
- A ship's personality is a focus source from `npc_personality_focus.csv`. It comes from the captain's personality (timid counts as cautious); without an officer, automated ships are reckless and the rest follow their faction's doctrine aggression (1 cautious, 2 steady, 3 aggressive, 4 aggressive or reckless, 5 reckless). Cautious and steady ships lean hard into range and away from close range, so they almost never take Safety Overrides; aggressive and reckless ones lean into close range and brawler but still lean toward range. The flagship's personality also leans the fleet doctrine roll.

## Synergy

A node's score depends on what the build already took, not only on the ship. Links between nodes come from three sources:

1. Shared tags, theme or NPC. Two nodes tagged `emp` feed each other. A link is weighted by how rare the shared tag is, so a shared `req_missile` or `emp` counts for far more than a shared `damage` (49 types), `mobility` (37) or `flux` (33); otherwise one damage node would raise 48 others.
2. Requirement tags. A node with `req_missile` pays off on missiles, so nodes tagged `missile` feed it. About 110 types carry a `req_` tag today.
3. A short hand-written list, `data/config/exiledSector/npc_synergies.csv` (`from`, `to`, `weight`), for links tags can't see: Sensor Strength into League Picket Targeting, EMP into Ion Spill, missile ammo into missile damage, and the like. Rows name skill types, so they hold across node instances. It stays short; tags do most of the work.

Momentum: each allocated node raises the weight of everything it links to (placeholder ×1.25 per link, capped at ×3), so a build sharpens as it grows. Themes the build hasn't touched by the halfway point drop to a fraction of their weight.

Scoring a node becomes its strongest tag weight plus a fraction (placeholder 0.25) of the rest, times its synergy multiplier. That stops multi-tag nodes winning by count.

## Faction volumes

Faction fleets should look like their faction. NPC trees stay in the core volume; a faction's volume reaches its ships as free NPC grants (`NpcVolumeGrants`), placed before the tree is built like chart grants, instead of through an anchor and a path into the volume.

- Each combat ship of a fleet whose faction has a volume is offered notables from that volume matched to its loadout, then the small nodes of their wheels, first wheel first. A notable that fits nothing on the ship isn't granted, so a ship can get fewer grants or none. Factions without a volume get none.
- Counts follow build quality and level (placeholder: low 1 notable and 2 small nodes, faction 2 and 3, elite from 2 and 3 at low level up to 5 and 6 at the level cap).
- The tree builds around the grants: they count as taken for synergies and fit facts, cost no nodes and don't count toward the identity's shares. They scale with the NPC bonus scale and compete for the elite notable boost like tree nodes.
- Other factions' volumes stay closed, and gated volume nodes (Omega before the Omega gate, Remnant before the Remnant gate) aren't granted.
- Nodes that do nothing for an NPC in battle are never granted: player-only nodes (Hybrid P-space Shrouding, Crustacean Integration, Waste Not, Feed the Forges) and campaign-only logistics notables (Ground Support, Running Dark, Haul the Prize, Strategic Fuel Reserve, League Requisitions, Kazeron Recovery Standards).
- NPCs never take Ludd's Light or At Any Cost for now. `npc_node_tags.csv` can mark a type as never taken by NPCs, and those two start there.

## Faction builds

What each volume can support, as a guide for the first `npc_node_tags.csv` rows, role payoffs and which volume notables a ship is granted. These aren't fixed builds; grants and scoring reach them. Each build adds its defensive core from the main tree.

| Faction | Builds |
|---|---|
| Hegemony | Siege line: Hold the Line, Domain-Pattern Laminate, Armor, Concussion Shells, Heavy Ballistics Integration; slow, heavily armoured ships with large ballistics.<br>Breacher gunline: Hullbreacher Rounds, Ballistic Weapon Damage, Ballistic Projectile Speed, Navy Heartbeat; fast ballistic destroyers and cruisers.<br>XIV torpedo line: XIV Torpedo Doctrine, Missile Top Speed, Missile Weapon Damage.<br>Escort screen: Flak Screen Doctrine, Point Defense Damage to Missiles and Fighters, Auxiliary Screen, Fragmentation Damage Resistance; a PD-heavy cruiser or capital guarding smaller ships. |
| Tri-Tachyon | Phase ambusher: Phase Ambush Doctrine, Phantom Wake, Phase Cloak Activation Cost, Phase Cloak Cooldown.<br>Pulse skirmisher: Refracting Projectiles, Non-Beam Energy Weapon Damage, Energy Weapon Fire Rate, Cease and Desist.<br>Ion disabler: Ion Cascade, EMP Damage, Cease and Desist.<br>Entangled carrier: Phase-Entangled Wings, Strikecraft Replacement, Strikecraft Speed.<br>Capture runner: TriPad Backdoor, Objective Capture Range; frigates sent for objectives. |
| Luddic Church | Knight lancer: Knight's Charge, Top Speed, Temporary Maneuverability; a fast close-range warship.<br>Martyr carrier: Martyr's Payload, Strikecraft Speed; carriers with bombers.<br>Faithful bulwark: Litany of the Fallen, More Hull, Armor, Increased Mass; crewed low-tech line ships. |
| Luddic Path | Zealot rammer: Pather's Prow, Increased Mass, More Hull, Knight's Charge.<br>Scarred host: Perseverance Through Faith, Sanctified Scars, Reduced D-Mod Effect; heavily d-modded fleets covering each other's armour.<br>Overload gamble: Rite of Mortification on shielded Safety Overrides ships, with a flux core. |
| Sindrian Diktat | Lion's Roar flagship: Lion's Roar, Executor's Decree; a capital that buffs the ships near it.<br>Honor guard escort: Honor Guard, Top Speed; escorts that keep the flagship's pace.<br>Shielded line: Sindrian Shielding, Energy Damage Resistance, More Hull, ECM Resistance.<br>Beam splitter: Lion's Gaze, Additional Beam Splits, Beam Weapon Damage. |
| Lion's Guard | Arsenal line: Lion's Guard Arsenal, Ballistic and Energy Weapon Range; medium energy ships firing from range, no missiles.<br>Decree vanguard: Executor's Decree, Lion's Roar, Sindrian Shielding.<br>Gaze battery: Lion's Gaze, Additional Beam Splits, Beam Weapon Damage. |
| Pirates | Frenzy pack: Blood in the Water, Cheap Shots, Damage to Helpless Ships.<br>Freebooter raider: Freebooter's Charge, Damage to Slower Ships, Maneuverability, Acceleration; glass cannons that close fast.<br>Straggler hunter: Pick Off The Stragglers, Cut and Run, Damage to Slower Ships.<br>Junker tank: Restriction Breeds Creativity, Reduced D-Mod Effect, Combat Readiness. |
| Persean League | Coalition carrier: Coalition Flight Doctrine, Joint Strike Package, Strikecraft Weapon Damage.<br>Picket artillery: League Picket Targeting, COMSEC Discipline, Sensor Strength, Increased Sensor Strength.<br>Compact shield wall: Shared Fate, Shared Damage Taken, Defensive Compact; support tanks holding objectives.<br>Reload gunline: League Reload Drill, Ammo Capacity; ammo-limited weapons. |
| Remnant | Precision line: Machine Precision, Beam or Non-Beam Energy Weapon Damage.<br>Adaptive hunter: Adaptive Munitions, Relay Protocols, Greater High Tech Affinity.<br>Ion spill: Ion Spill, EMP Damage, Beam or Non-Beam Energy Weapon Damage.<br>Self-repairing warden: Nanoforge Mending, Dormant Repair Cycle, Armor; Terrifying Presence on flagships.<br>Equilibrium: Equilibrium Protocol with balanced Affinity choices. |
| Omega | Rift lance: Rift Harmonics, Disintegration, Rift Explosion Damage.<br>Rift swarm carrier: Spark Rift, Strikecraft Weapon Range, Rift Explosion Damage.<br>Resonator missiles: Resonator Payload, highest Affinity raised.<br>Timeflow system: Temporal Exhaust, Ship System Cooldown. |
| Derelict | Drone mothership: Mothership Uplink, Autoforge Escorts, Strikecraft Weapon Damage, Strikecraft Armor.<br>Sentry racks: Sentry Reserve Racks, Missile Weapon Damage.<br>Flare screen: Defender Flare Bays, Point Defense Damage to Missiles and Fighters.<br>Vengeful swarm: Retaliatory Routines, Countless Cycles, Rugged Drone Frame, Reduced D-Mod Effect. |

Notes from the volumes:

- Auxiliary Screen, Honor Guard, Lion's Roar, Shared Fate, TriPad Backdoor and Defensive Compact are fleet jobs more than ship builds, so they belong to escort and support roles in fleet doctrine.
- Adaptive hunter and Equilibrium pull Remnant affinities in opposite directions; `npc_synergies.csv` needs a negative link between them so one build doesn't take both.
- The Diktat volume has no ballistic node while Diktat fleets are mostly ballistic, so their builds go through shields, the flagship and beams.

## Builder changes

The order becomes: grants (chart and faction volume), hull mod conversion, role choice, payoff, direction goals, leftovers, integration.

1. Grants and converted hull mods seed momentum. A chart-granted Torpedo Doctrine already counts as a committed missile node, and the role choice sees it.
2. Payoff first. After choosing the role, pick one notable or keystone from its payoffs, or from its highest-scoring reachable nodes, weighted by score, among those affordable within the direction's share. Path to it before anything else.
3. Goals by value per node. Replace cheapest-first with score ÷ marginal path cost, given what's allocated and already planned. Notables and keystones compete on score alone; the tier weights go. Goals on or near existing paths win, which keeps builds clustered toward the payoff.
4. Weighted paths. The tree search costs an off-theme node slightly more than an on-theme one (placeholder 1.0 against 0.7), so travel picks up the build's stats. `TreeSearch` needs a weighted mode; today it is breadth-first.
5. Leftovers and fillers use the same score, not distance alone.
6. Choice options pick by synergy first; root affinity becomes a bonus instead of an override.
7. The one-node faction volume taste is replaced by faction volume grants (above): the volume's notables and wheel nodes are granted to fit the loadout before the build, and the build then leans toward what they feed through the same synergies as any taken node.
8. `NpcIntegratedNodes` integrates the payoff and the most-linked core notables first, then the rest at random.

Legality is unchanged: eligibility, exclusive paths, the shield-invested rule and station waste all still gate every pick.

## Fleets

Each fleet rolls one doctrine role from its faction, chart and flagship. The flagship builds the doctrine role at full weight; escorts pick their own role with the doctrine as a bias, and some fraction (placeholder one in four) take the support role or a role that complements the doctrine (a screen near carriers, a bastion in front of artillery). Ships on the same hull can then end up with different jobs.

## Star Charts

Chart modifiers gain an optional `npc_focus` column on `star_chart_modifiers.csv`, in the same `tag:weight` format, added to the fleet's focus sources. Two uses:

- Leaning into what the enemy gets: enemy kinetic damage leans builds kinetic; a granted keystone already seeds momentum.
- Exploiting what the player gets: higher player shield upkeep leans builds into soft flux pressure, more armour damage taken leans HE, slower player ships or shorter player ranges lean range.

Atlas officers bias role choice from their intent (`atlas_officer_intents.csv`): push and challenge lean brawler, hold and defend lean bastion.

## Readability and tuning

- The NPC inspect dialog (`NpcBuildLabel`) shows the role name, so a player can read what a ship is built to do.
- A test-side cohesion report in `exiledsector-skill-tree` builds N trees per hull from fixture profiles with realistic weapon shares (`NpcArchetypes`) and reports how concentrated the tags are, the budget share on the direction versus travel, and how often the payoff is reached. Magnitudes get tuned against it, not by feel.
- The report also cycles the four personalities, prints the role mix for each, and fails on a rule break: a range cut together with a range notable or keystone, or Safety Overrides on a carrier or capital.

## Steps

1. Done. Weapon OP share in `NpcWeaponShare` (fitted OP per kind, built-ins included, read from the variant by `NpcFleetLeveller`), and the strongest-tag-plus-fraction score in `NpcRelevance`.
2. Done except the damage-type theme tag gap fills. `npc_node_tags.csv` read by `NpcNodeTags` (vocabulary in code, `never` column), checked by `NpcCohesionDataTest`. Ludd's Light and At Any Cost are marked never taken; chart grants can still place them. The rows are a draft for review.
3. Done. `NpcMomentum` (rarity-weighted shared tags, `req_` tags linked to their theme, NPC tags, halfway drop) and `NpcSynergies` for `npc_synergies.csv`; tested in `NpcMomentumTest`.
4. Done. `npc_roles.csv` read by `NpcRoles` into `NpcRole`, fit facts in `NpcRoleFact`; role choice and payoff first in `NpcSkillTreeBuilder`. The faction bonus and role lean were later replaced by faction volume grants in `NpcVolumeGrants`.
5. Done. `TreeSearch.weighted` (Dijkstra, tested in `TreeSearchWeightedTest`); goals, fillers and choice options all pick by score in `NpcSkillTreeBuilder`.
6. Done. `NpcSkillTreeBuilder` ranks payoff then notables and keystones by score; `NpcIntegratedNodes.mark` takes that order before the random rest.
7. Report built (`NpcCohesionReportTest`, prints a table per archetype); tuning not started. First numbers at 40 nodes: payoff reached in every build, about 30% of charged nodes on the role's tags, about half the notables and keystones sharing one tag.
8. Done. `NpcFleetDoctrine`, rolled per fleet in `NpcFleetLeveller`; tested in `NpcFleetDoctrineTest`.
9. Done. `ChartNpcFocus` with `star_chart_npc_focus.csv`, written to fleet memory by `ChartEnemyShipEffects` and read through `FleetDifficulty.npcFocus`; officer intent through `FleetDifficulty.commanderIntent` and `OfficerFleets.declaredIntentOf`.
10. Done. `NpcTreeTag` stores the role, `ShipTreeLookup` reads it, `NpcBuildLabel` names it (`npcRole.*` keys).
11. Done. Combat priorities: trade-off tags with negative weights and opposition (`NpcNodeTags`, `NpcMomentum.conflicts`, `NpcSkillTreeBuilder.hasInternalConflict`), `never` by ship fact, hull-size range, mobility and peak time weights, damage-type leans and shieldless defence in `NpcRelevance`, damage-type share in `NpcWeaponShare`, the skirmisher role replacing disabler, and personality from `NpcPersonalities` and `NpcFleetLeveller` read through `NpcFocus.ofPersonality`. `NpcCohesionDataTest` checks every node that cuts weapon range is tagged against `long_range`.
12. Done. Range on every non-carrier, non-missile role and on aggressive and reckless personalities; Safety Overrides and other range cuts soft at `long_range:-0.5`, Unstable Injector kept at -1 and dropped from the skirmisher payoffs; the `first` column (`NpcNodeTags.takenFirstBy`, `NpcSkillTreeBuilder.pursueFirstGoals`) with Unified Targeting Core on non-bomber carriers, the bomber wing share in `NpcWeaponShare` and `NpcRoleFact.NON_BOMBER_WINGS`; fixture archetypes with weapon shares in `NpcArchetypes`. `NpcCohesionDataTest` checks cruiser and capital carriers take Unified Targeting Core in nine builds out of ten.

Steps 1 to 6 are the core of the change and land together or in order. Steps 8 to 10 build on it independently.

## Where the build differs from this plan

- Weapon share lives in `NpcWeaponShare` and `NpcBuildRequest`, not `ShipProfile`, which only knows weapon kinds.
- Chart focus comes from a separate `star_chart_npc_focus.csv` keyed by fleet stat (raised or lowered), not an `npc_focus` column on `star_chart_modifiers.csv`, so every modifier that moves the same stat leans the same way.
- The officer intent bias reads the officer's declared intent for the current turn.
- Root affinity stays an override for affinity choices; synergy picks among the options that match the root.
- Faction volume nodes come as grants matched to the loadout instead of a faction bonus inside the tree.
- There is no explicit defensive core quota; hull mod conversion and the ship's own shield or armour weights cover it.
- The role multiplies scores as a focus source as well as adding to tag weights, so a role steers harder than the faction focus alone.
- Weapon share weighs fitted mounts by size (small 1, medium 2, large 4) rather than by fitted OP, and only PD-only weapons count as point defense.
- NPC builds ignore blueprint unlocks and only honour wormhole entrance locks, so they can take Unified Targeting Core and other blueprint nodes the player hasn't learned. A recovered ship keeps those nodes and shows them as allocated; the player can unallocate one but can't take it again until it is unlocked, like an unknown vanilla hull mod.
- Integration ranks every allocated notable and keystone by score after the payoff, so it is close to deterministic rather than core notables then random.

## Save compatibility

NPC trees are stored per member in fleet memory (`NpcTreeRecords`), so fleets already levelled keep their builds and new fleets use the new builder. The variant tag gains an optional trailing `role:` field; older tags without it decode as before.

## Open questions

- How many roles to start with, and whether bastion and brawler stay separate or become one role with a shield or armour core.
- Whether the minor second role is worth having at all, or only for capitals.
- How strong momentum should be before builds become predictable per hull.
- Which NPC tags the starting vocabulary really needs once the first rows are drafted.
