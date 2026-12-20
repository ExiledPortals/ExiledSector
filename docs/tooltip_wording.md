# Tooltip wording rules

Every modifier, effect and stat line the player reads follows these rules: skill tree nodes, hull items, subroutines, Star Charts, nanoswarm notices and settings tooltips. They are modelled on Path of Exile's modifier wording, adapted to Starsector. Node and item flavour descriptions follow the flavour rules below and don't carry numbers at all.

Before writing a line, find out how the value is combined in code. The wording is decided by what the value stacks with, not by how the effect is named or what the designer intended. Then check how vanilla words the same stat (skill and hullmod descriptions in `starfarer.api.zip` and `hull_mods.csv`) and use its terms, reshaped only where these rules require.

## Less is more

Write the shortest line that tells the player what happens. Don't over-explain anything, and when in doubt, cut it. This applies to every player-facing text, including flavour descriptions, settings tooltips and notices.

- Don't add a bracketed reminder of what a stat or category covers: "maneuverability", not "maneuverability (acceleration, deceleration and turn rate)".
- Don't name what is already on screen. A refusal says "Augmentation Nanoswarm can't modify a unique item", not "...a unique item like" followed by its name.
- State the rule, not the mechanism behind it: "can't be used while an inhibitor is on", not "reshapes every modifier, so it can't be used while an inhibitor is protecting one".
- Don't repeat what the UI already shows elsewhere, such as rarity, where an item is used, or the item's own name.
- Describe an outcome rather than listing every case when the cases don't help the player decide: "Corrupts a Star Chart, modifying it unpredictably."

## Flavour and effect lines

A skill type's `flavour` (grey text under the title) and a hull item's `description` are flavour and never state a mechanic. Every mechanic is a plain effect line. Most are generated from the type's skill effects. A vanilla hullmod node (`vanillaHullMod`) also shows that hullmod's own description with its values filled in. Anything else goes in the type's `effectText` list, one line each, written to these rules. An `integrated` block can have its own `effectText`, which replaces the type's on an integrated node.

## Flavour

For the voice of any flavour, description or dialog text, load the `starsector-prose` skill (`~/.claude/skills/starsector-prose/SKILL.md`). The rules below are what flavour must and mustn't contain.

- Don't restate the effect. Cut any sentence that only sums up the stat, such as "This ship hits cruisers and capital ships harder." A cost or change told as part of the hardware's story is fine: "The shield emitters were never built for that load." No numbers or number words like "twice", and no UI instructions like Ctrl-click; those are effect lines.
- The same text shows whether or not the node is allocated. Past tense is for how the crew learned something, never for the change itself.
- Nodes are the crew modifying their own ship. Never explain the Threat, Omega or the Dwellers.
- Small (normal-tier) nodes and wormhole nodes have no flavour.
- Flavour may refer to the player's people as vanilla does ("your science team", "your medics"), but gives no instructions.
- Terms: normal space or n-space, p-space, cycles, light-years, strike craft (not strikecraft), alpha, beta and gamma cores in lowercase, and the Remnant and Nexus by name. "The crew" is singular.
- On automated hulls a type's `flavourAutomated` replaces its flavour when the text mentions people. The ship's core learns only by cold observation (logs, recordings, wreck data) and has no feelings; physical work is done by "the refit crew" in dock.
- Text written by another mod's author, such as the Navarchy of Tania nodes, stays exactly as written. The deliberate jokes stay jokes: Crustacean Integration, Ludd's Light, At Any Cost and Back-Alley Cyber-Surgeon.

## Percentages: increased/reduced vs more/less

Use "increased" and "reduced" when the value is summed with every other source of the same stat before it is applied. Several 10% increased sources make 20% increased, applied once to the base.

Use "more" and "less" when the value is applied as its own multiplier on top of the stat's other sources. Two sources of 10% more make 1.1 x 1.1, and each multiplies everything else.

The skill tree's MULT effects (`desc.mult.*`) work this way: each node's magnitude multiplies with every other node's, as Starsector's own mult modifiers and Path of Exile's more/less modifiers do, even though one pooled modifier carries their product to the engine. One modifier whose value grows with a count ("more per X") is still a single multiplier. Star Chart sensor range sums its own sources first and applies the total as one multiplier on top of the stat's outside sources; that line is still "more" or "less".

| Combined in code as | Positive | Negative |
|---|---|---|
| summed with the stat's other sources | 15% increased flux capacity | 15% reduced flux capacity |
| its own multiplier | 15% more flux capacity | 15% less flux capacity |

An effect's name follows the same split: `_PERCENT` for increased/reduced, `_MULT` for more/less (`FLUX_CAPACITY_PERCENT`, `FLUX_CAPACITY_MULT`), whether it goes through `StatMode` or its own listener. `SkillEffectDataTest` fails when a name and its tooltip disagree.

Never print a negative "increased" or "more". Flip the word instead: "10% reduced", not "-10% increased".

"Increased" and "reduced" describe the stat, not whether the change is good. A penalty to damage taken is "15% increased damage taken" in `<bad>` colour.

Don't use "higher", "lower", "larger", "shorter", "richer" or "bigger" for a percentage change. They hide whether the value is additive or multiplicative.

"N% faster" and "N% slower" are allowed only when the value divides a time, so the thing happens in 1/(1 + N%) of the time, as in Path of Exile's "Buffs expire 50% faster". A value that scales a rate directly uses the rules above: "15% more combat objective capture rate", "15% increased ship system charge regeneration".

A share of one quantity turned into another is "N% of X is Y" or "equal to N% of X": "25% of damage taken by shields is converted to soft flux", "raid strength equal to 10% of this ship's maximum crew capacity". Damage added as a share of a hit is "extra": "deal extra EMP damage equal to 10% of each hit's damage".

A DRM-unlocked weapon's "increased" lines join the ship's increases to the same stat for that weapon, so 20% increased damage on the weapon and 30% increased ballistic weapon damage on the ship make 50% increased. Its "less" lines are their own multiplier, and "+N to range" adds to the weapon's base range. A DRM-unlocked LPC's lines speak of "strikecraft" and apply to that wing's craft only; its engagement range increases join the carrier's increases the same way.

Per-stack and per-unit bonuses put the scaling after the stat with "for each" or "for every", never "per": "5% increased missile damage for each Heartless stack", "1% increased weapon damage for every su/s of current speed". Rates such as "per second" and "per deployment" stay.

## Flat values

A flat amount added to a stat is "+N to stat": "+250 to hull points", "+50 to sensor range". A flat reduction is "-N to stat".

A flat amount of percentage points added to a stat that is already a percentage is "+N% to stat": "+10% to maximum combat readiness", "+10% to enemy fleet quality". Don't write it as "10% increased", which would mean 10% of the current value. A percentage stat that is 0% until something grants it reads as vanilla writes it, without "+" or "to": "10% hard flux dissipation while shields are active", as on Field Modulation.

A count of extra things is "N additional things": "2 additional enemy fleets", "6 additional points of interest", "1 additional officer". Don't use "more" for counts, because "more" means multiplicative.

Don't use "Adds X to Y" for anything except a damage range added to each hit, where X is the low end and Y the high end. If we ever add flat damage, it reads "Adds 10 to 20 kinetic damage".

## Value ranges

The normal tooltip shows only the rolled value. The roll range, such as "(15-25)", appears only in the expanded F1 view.

Everything a unique item does is an explicit modifier, including what it grants beyond its rolled lines ("Allocates X", a doctrine archive's rewrite, an anchor's volume). The expanded view labels each one Unique, never prefix or suffix. Radius, limits and status such as inert stay outside the modifiers.

## Line order

Benefits come first and costs last. An aura's flux reservation comes after all of that aura's effect lines, never between two of them.

## Who the line applies to

By default a line applies to the ship that has the skill tree or the installed item, and the line names no subject: "15% increased armor".

Every other subject comes first in the line, in Starsector's lowercase style: "Your fleet has 20% less sensor range", "Enemy fleets have 2 additional officers", "Strikecraft launched from this ship take 10% less damage", "Enemy ships within 1000 su have...". A fleet-wide effect from a single ship always says so: "Ships in your fleet have..." or "Your fleet has...".

A Star Chart line that only applies inside the chart system ends with "in the system" or "while in the system". Item quantity lines say "found in the system", which covers salvage sites, caches and defeated fleets alike.

## Categories

When a roll affects a whole category, name the category, not its members. "51% increased quantity of crafting items found in the system", not "nanoswarms, Inhibitors and Ciphers". The category names are fixed, so the same group is always called the same thing everywhere:

| Category | Covers |
|---|---|
| items | everything the player can pick up |
| crafting items | nanoswarms, Inhibitors and Ciphers |
| commodities | supplies, fuel, metals and every other vanilla commodity |
| hull items | everything a Modular Hull Socket holds: section items, subroutines and Doctrine Archives |
| Bridge items, Reactor items, ... | hull items of one section; a ship's Modular Hull Sockets hold at most one of each section |
| subroutines, Doctrine Archives | hull items of that type |
| colony items | vanilla colony items (nanoforges, synchrotrons, ...) |
| strikecraft | every craft launched from a bay: fighters, bombers, interceptors and support craft |
| DRM-unlocked weapons | weapons dropped as items with their own rolled modifiers |
| DRM-unlocked LPCs | strikecraft wing LPCs dropped as items with their own rolled modifiers |

"Fighter" only ever means the fighter wing role, never strikecraft in general, so the roles under strikecraft stay exact. Bays and wings are "strikecraft bays" and "strikecraft wings". Vanilla proper names such as Converted Fighter Bay keep their wording. Flavour uses vanilla's "strike craft" instead.

Several separate categories in one roll are listed: "hull items, subroutines and Star Charts", "weapons and strikecraft wings", "blueprints and modspecs".

## Banned words

Never write "loot" or "spoils" for things the player picks up. Use "items" with a category, and "salvage" for vanilla's post-battle salvage screen. "Rewards" is allowed, such as an Atlas officer's "rewards" to pick from. Item quantity is always "quantity of items found in the system" or "quantity of items dropped by Star Chart Bosses".

## Chances

A flat chance is "N% chance to X" or "N% chance for X". A change to an existing chance follows the percentage rules above: "15% increased chance for the system to contain a colony item".

## Conditions and scaling

Conditions go after the value and stat: "while phased", "while in the system", "for each Heartless stack", "for every su/s of current speed", "up to a maximum of N". Never open a line with a state ("While this ship is phased, enemy ships..."); a trigger may open it: "When this ship enters phase", "Whenever an enemy ship is destroyed", "Every 500 damage". A cap on a scaling value is always "up to a maximum of N", while a repair total keeps "up to N% of ... per deployment".

A value that depends on hull size is written as frigate/destroyer/cruiser/capital, as vanilla does: "3/6/9/12% increased flux capacity". Never add "based on hull size" or "depending on hull size"; the slashes already say it.

## Highlighting

The effect's own value is `<good>` or `<bad>`, by whether it helps the ship. Every other number in the line, such as a range, duration, cap, stack limit or threshold, is `<hl>`, as in vanilla hullmod descriptions. A line without a value may colour its key phrase instead: "split to 1 additional nearby enemy ship <good>at full damage</good>". On an integrated node only what integration changes or adds turns story point green; a "No longer grants" line keeps the colours of the line it removes.

## Capitalisation

Follow Starsector's own style. Stats and generic nouns are lowercase (flux capacity, sensor range, items, crafting items, points of interest). Proper names keep their capitals: Star Charts, Star Chart Bosses, Nanite Feedstock, Bridge items, Domain, hullmod and faction names.

## Spelling

Use Starsector's US spelling (armor, maneuver, stabilized, center, mold), and its terms: hullmod, point defense ("point-defense" before a noun), Ctrl-click and Ctrl-Shift-click, time flow, peak performance time, d-mod, damage taken by shields (not "shield damage taken"), flux level and hard flux level (not "N% flux"), "considered to be moving slowly", and "dissipates" for removing flux ("vent" is only active venting). The fragment swarm is lowercase; Fragment Swarm names only the hullmod. The opposite of allocate is unallocate. Lists take no Oxford comma: "top speed, flux dissipation and weapon rate of fire".

## Chinese

The same choice is made in `zh_CN.json`: 提高/降低 for increased/reduced, 提高/降低 ...（乘算） for more/less, 额外 for additional counts, and +N for flat values. See `docs/i18n/glossary-zh_CN.md`.
