# Exiled Sector: mechanics

How some mechanics work when they don't behave the way you'd expect and the game doesn't explain them. Numbers are
placeholders and may change.

Rule for anyone editing this file: it is for players, not developers. Add a section only for something a player would
notice in play, find confusing and come looking for, and that tooltips don't already explain. Write plain prose in
in-game terms, with no class names, file paths, data files or code. Keep each section to one or two short paragraphs,
and describe only what is built.

## Skill tree

### How bonuses stack

Percent bonuses come in two kinds, and the wording tells you which. Increased and reduced bonuses to the same stat add
together before they apply, so 20% increased damage from one node and 20% from another give 40%. More and less bonuses
multiply with that total and with each other, so two nodes with 20% more damage give 44% more, and two nodes with 30%
less damage taken give 51% less.

Weapon bonuses add up across every group a weapon belongs to: an all weapons bonus, an energy weapons bonus and a beam
weapons bonus all add together on a beam. Weapon flux cost is the exception: every flux cost bonus is a less bonus, so
they multiply across groups, and 10% less and 10% less give 19% less rather than 20%. Damage type bonuses, such as increased kinetic damage, are
separate from weapon damage bonuses and multiply with them.

### Affinity

Low Tech, Midline and High Tech affinity do nothing on their own. They grant bonuses in whole steps: each bonus needs a
full step of 5, 10, 15 or 20 affinity, and anything between steps counts for nothing.

Effects that change affinity apply in a fixed order. First increased Low Tech affinity, then the bonus to your highest
affinity for each s-mod, then raising your lowest affinity to match your highest, and last the exchanges that move your
other two affinities into one. An exchange therefore takes the raised values with it.

### Diminishing returns

Bonuses to armor, hull, flux capacity, flux dissipation, top speed and weapon range, and reductions to ship system
cooldown, from the tree and hull items weaken once their total passes a threshold: past it, only half of each further bonus counts by default. Thresholds are a
percent of the hull's base value, and flat bonuses count as the percent they add, so +100 armor on a hull with 500
base armor counts as 20%.

Drawbacks lower the total first and are never reduced themselves. Temporary nodes and vanilla hull mods placed by nodes
aren't reduced either. The thresholds and the kept share are LunaLib settings.

### Auras

Auras, the effects that reach other ships in battle, reserve part of the ship's flux capacity. Each aura reserves its
share once, however many nodes or items grant it, and the share comes off the ship's final flux capacity, after every
bonus to it.

Flux reservation efficiency divides each share instead of subtracting from it: 100% increased efficiency halves every
share, and 300% leaves a quarter. Reduced efficiency multiplies instead: 100% reduced efficiency doubles every share.
Effects that only widen or strengthen an aura reserve nothing on their own. Most auras also reach fighters and drones,
friendly or hostile. Armor repairs, gravitational drag, entropy arcs, the d-mod aura and the extra damage against
disabled enemies affect only ships.

### Modules

Ships with modules, and stations, pass their tree's flux capacity, flux dissipation, hull, armor, weapon damage, weapon
range, damage type and critical strike bonuses, and the same bonuses for strikecraft, on to every module in full, while
everything else stays with the parent. A node with a drawback that wouldn't pass on, such as Freebooter's
Charge's shield damage taken, passes nothing at all, though drawbacks to the ship's speed and maneuverability don't
count, since modules don't move on their own. Effects that add a flat amount that grows with hull size, such as Flux Coil
Adjunct's flux capacity, use the module's own size, and a hullmod the parent's tree already provides is taken off a
module that has it installed, refunding its OP. Socketed subroutines pass on each of their lines from that list, whatever
their other lines do. Hull items pass on everything instead: every line of the parent's hull
items, drawbacks included, and the affinity bonuses they add reach every module in full, apart from auras and a few
effects that don't work on modules, such as venting speed. A ship docked into another ship's module slot, such as Arma Armatura's
core units, keeps its own tree and hull items instead.

With the Module Skill Trees setting on, each module of your ships has its own tree instead of a share of its parent's.
A module always has its parent's level, and so the same free nodes, but pays for further nodes with its own ordnance
points at its own hull size's cost. Other fleets' modules still share their parent's tree. With the Module Hull
Items setting on, each module holds its own hull items, opened from its tab in the refit screen, and no longer gets its
parent's; switching it off returns them to Hull Item Storage. An aura item placed on a module projects its aura from that
module and reserves that module's flux.

### Refunded nodes

A node that copies a vanilla hull mod puts the real hull mod on the ship, so other mods see it. A removable hull mod
that conflicts with it is taken off. Some modded ships carry hidden built-in hull mods that remove it instead, and then
the node can't work: it is refunded along with any nodes that depended on it, as a respec would.

The conflict is remembered for every save, so from then on the node can't be taken on any ship with that hull mod.

### Unidentified nodes

Some nodes stay unidentified until you learn their blueprint. Most nodes that copy a vanilla hull mod need that hull mod's
blueprint. A few others, such as Rationing and the three tech Masteries, need a node blueprint, which turns up wherever
hull mod blueprints do: salvage, and military and black markets. Right-click either kind to learn it for every ship.

A node allocated before its blueprint became required keeps working, but once removed it can't be taken again until
the blueprint is learned.

## Weapons

### Ballistic counts as energy

With this effect, ballistic weapons get every energy weapon bonus from Exiled Sector nodes and hull items, and energy
weapon effects such as Disintegration and refractions work with them too. Energy bonuses from vanilla skills, hull mods
and other mods don't reach ballistic weapons.

### Lion's Gaze

A beam hitting an enemy ship splits to more targets: the nearest enemy ships, not fighters, within half the beam's
range of the impact. The damage is shared evenly between all of them, so the original target takes less, and its EMP
shrinks with it. Integrated Lion's Gaze lets the nearest few split targets take full damage instead of a share.

Each split is a real beam fired by an invisible drone, so the weapon's own effects and your on-hit bonuses apply to it.
A few modded weapons that break when copied use simpler splits without their special effects.

### Critical strikes

Ships have no critical strike chance until something grants it. Every "+N% to" source adds up first, and "increased"
then scales that total, so increased chance does nothing on its own. Each hit rolls separately, and lucky chance rolls
twice and keeps the better result. A critical strike deals 10% extra damage, raised by critical strike multiplier. The
extra damage doesn't make the hit stronger against armor: armor blocks the same share of a critical strike as of a
normal hit.

Burst beams roll once per burst. Continuous beams roll once every 3 seconds: a critical strike starts at twice the
extra damage and fades to nothing over those 3 seconds, which adds up to the same extra damage as a normal critical
strike.

## Items

### Drops

Battle drops scale with the deployment points of the enemy ships you destroy, and past about 3000 DP in one battle
extra DP adds less. Harder battles, by vanilla's battle difficulty, drop up to three times as much, though crafting
items ignore difficulty. Fleets outside Star Charts drop half of what a tier 1 chart fleet does at level 1, rising to
the same at the level cap, though ciphers and the weapon and defence inhibitors only drop in charts. Enemy ships with
skill trees make hull items more likely to have two modifiers.

A hull item that drops has one or two modifiers, never more, so rare items only come from crafting. Unique items are
the exception. Secrets of the Frontier's scripted story fights drop no Exiled Sector loot.

### Unique items after updates

A unique hull item follows its current definition. When an update adds a modifier to a unique, the copies you already
have roll it on load, and they lose modifiers the update took out. Your existing rolls stay the same.

A hull item with a targeting effect picks one other section of the ship as its target. The Extended Warranty Contract
doubles the targeted item's effects, drawbacks included.

### Wormhole anchors

Anchors only drop once you have the Janus Device, unless the LunaLib setting allows them earlier; the Hyper-Nav Beacon
and Omega anchors don't wait for it. An anchor to a story-locked volume only drops once that volume is open:

- Nightcross, Kesteven, Tania, IX Battlegroup, Melodic and Dustkeeper each stay hidden until you find one of their anchors.
- Omega opens on your first win against an Omega fleet, or when you get an Omega anchor, such as the one in the shielded cache at Alpha Site.
- Explorarium opens on your first win against a Domain-era survey mothership.
- The battles against the Singularity and the Existential Threat each add their volume's anchor to the loot, once per save.

The Omega anchor drops from every won battle against Omega fleets. Beating a vanilla deserter
bounty's flagship adds that faction's anchor. If a faction is missing, or Nexerelin has eliminated it, its anchor turns
up in salvage and tech mining sites instead.

## Star Charts

### Starting Star Charts

The Wormhole Tech Blueprint is in the Mothballed Equipment Cache in Limbo. If that cache is already opened or missing,
the blueprint goes straight to your cargo once you have the Janus Device. Right-click it to learn the Wormhole Gateway,
which you build on a colony, and every chart tier opens.

With Vaults of Knowledge, the blueprint is the cost of the gateway research instead. The gateway opens tiers up to 5,
the Gateway Array research upgrades it to tier 10 and the Gateway Nexus to every tier, and your first tier 5 and tier
10 clears each give the next upgrade item. With the No Colony Requirement setting, using the blueprint gives you an
ability that opens wormholes anywhere outside a chart, with every tier open.

### The atlas

Killing a system's boss, its flagship or station, is the only way to complete it, and each completed system gives an
Atlas Skill Point. A run that ends without killing the boss uses up the system's anomalies, except star
anomalies, so the next run there is an ordinary system. Once the boss falls, the system's other fleets, apart from
those an anomaly brought, gather where it died and then hunt you down together, attacking you on sight along the way.

The Atlas Tree has three Atlases, each with its own nodes, and switching between them is free. A chart keeps the Atlas
you had selected when you opened it: the systems it reveals roll their anomalies with that Atlas, and the lanes of
visibility around it once completed come from that Atlas too. Switching later changes only the charts you open after,
and systems already on the atlas keep what they have.

### Atlas Skill Points

You can earn up to 100 Atlas Skill Points, but how many you can spend depends on the highest chart tier you have
completed: up to 33 until you complete a tier 6 chart, up to 66 until you complete a tier 11 chart, then all of them.
Points earned past that limit are held, not lost, and become usable the moment you complete a chart of the next band,
so systems cleared on low tiers still count toward the full 100.

### Rarity

A higher chart tier makes rarer crafting items a larger share of what its fleets, sites and bosses drop, without
changing how many drop. Increased rarity from a chart's modifiers works the same way and is as strong at every tier.
It also turns more of the hull items found anywhere in the system into unique ones, without adding any, and makes
unique subroutines more likely to drop.

The rarer a crafting item is, the more rarity helps it, so the extra share comes from the most common ones such as
Augmentation and Reshaping Nanoswarms. More rarity always helps: a rarer item never outdrops a more common one, but
the gap keeps narrowing however much rarity you stack.

### Biome modifiers

Each atlas biome has its own modifier for each hull item section, which drops only there. A non-unique hull item that
drops while you're in a chart of that biome has a 30% chance to get it, replacing a random modifier if that side is
full. Adaptive Reforge and Biome Graft in the Infused Crafting tray add them too, and an item holds at most two.

### Atlas officers

Factions hold territories in the atlas, each run from a command centre by a named officer. Officers have ranks, and
each answers to one officer of the rank above. The atlas takes a turn when you beat an officer, when an officer's
fleet beats you, and after four other chart bosses since the last turn. In a turn, officers push on borders and challenge their
superior or subordinate, and a more renowned officer swaps ranks with their superior. A beaten officer drops a rank,
loses their territory and waits for a new command centre, and a Lieutenant dies on a second loss and is replaced. If
you take a commission, that faction's officers hand their territories to other factions' officers.

Each officer carries items, and beating one drops everything they carry. They start again with one new item, and
gather more by scavenging and by taking the items of rivals they beat in challenges. Each defeat also gives them a scar matching how your fleet fought them, plus a d-mod on their flagship, up
to five. Scars make every ship in their fleet stronger and raise their flagship's level, and the scar they have most of names the officer's
epithet. An officer who loses a challenge to another gains a random scar.

## Chart anomalies

### Relay Network

A Relay Network places a Domain-era nav buoy, comm relay and sensor array. Each one syncs when you do what it listens
for: hold station slowly beside the nav buoy, keep your transponder on near the comm relay, or fire an Active Sensor
Burst near the sensor array. Restoring its power in its dialog, for supplies and heavy machinery, then wakes it. A woken
nav buoy or sensor array gives you vanilla's objective bonus, and each woken relay offers three choices of an item for the boss to drop and a scar for its fleet.

If all three relays wake, the network moves to a nearby system further from the Gateway when the run ends, stronger at
each stage, for up to three stages.

### Depot

A Depot is a station guarded by three to five pickets in a ring around it, each with extra sensor range. Being seen at
the edge of a picket's sensor range with your transponder off builds its suspicion by 25% a day, which drains 10% a day
once out of contact. Being identified, by coming closer or flying with your transponder on, starts that picket's
half-day report. Full suspicion, a report getting out, or a picket surviving a fight with you raises the alarm, which
never comes down.

After the alarm, the vault loses 20% of its loot a day, down to 25%, and the pickets fly back to guard the depot,
adding their loot to it. Taking the vault before the alarm reveals 3 lanes around the system in the atlas and lets you
choose its prototype hull item from three, instead of getting one.

### Sleeper Habitat

A Sleeper Habitat holds three officers in cryosleep, and you can revive one of them for free. The other two are lost once
you do. Each casket lists the officer skill its sleeper starts with, and the revived officer stays in your fleet after the run.

Sleeper officers are the only officers who learn Exiled Sector's officer skills, which they are offered alongside
vanilla's on every level-up until they know them all. They can reach one level higher and have one more elite skill than
other officers.
