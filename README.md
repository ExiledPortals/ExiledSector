<p align="center"><img src="art/description/logo.png" alt="Exiled Sector"></p>

<p align="center"><i>Still sane, exile?</i></p>

<p align="center">
<a href="https://trilink.wispborne.com/open.html?mod=%7B%22url%22%3A%22https%3A%2F%2Fraw.githubusercontent.com%2FExiledPortals%2FExiledSector%2Fmain%2FExiledSector.version%22%2C%22id%22%3A%22exiledSector%22%2C%22version%22%3A%220.1.0%22%7D&dep=%7B%22url%22%3A%22https%3A%2F%2Fraw.githubusercontent.com%2FLazyWizard%2Flazylib%2Fmaster%2Fmod%2Flazylib.version%22%2C%22id%22%3A%22lw_lazylib%22%2C%22version%22%3A%223.0.0%22%7D&dep=%7B%22url%22%3A%22https%3A%2F%2Fraw.githubusercontent.com%2FMagicLibStarsector%2FMagicLib%2Fmaster%2Fmagiclib.version%22%2C%22id%22%3A%22MagicLib%22%2C%22version%22%3A%221.5.6%22%7D&dep=%7B%22url%22%3A%22https%3A%2F%2Fraw.githubusercontent.com%2FLukas22041%2FLunaLib%2Fmain%2FLunaLib.version%22%2C%22id%22%3A%22lunalib%22%2C%22version%22%3A%222.0.5%22%7D"><img src="https://trilink.wispborne.com/badges/install-badge.svg" alt="Install with TriOS"></a>
</p>

<p align="center"><b><a href="https://github.com/ExiledPortals/ExiledSector/releases/latest/download/ExiledSector.zip">Manual download</a></b> | <a href="https://github.com/ExiledPortals/ExiledSector">Source & Changelog (GitHub)</a></p>

[Roadmap](docs/plans/roadmap.md) · [Mechanics guide](docs/docs.md) · [Repository map](REPO_MAP.md) · [Contributing](AGENTS.md)

## Features

Exiled Sector adds three things: a skill tree for every ship, hull upgrades (basically equipment for ships), and an Atlas of the Outer Reaches: a procedurally generated endgame area full of anomalies and loot to explore. 

Each of them can be disabled in LunaLib settings if they're not to your taste.

<details>
<summary><h3>The skill tree</h3></summary>

Every ship in your fleet gets its own skill tree. There are 950 nodes across the full tree, including optional faction volumes.

You can spend ship OP on nodes, or you can level your ships up in combat. Each ship level grants you one point to spend on the tree. 

Modules on ships and stations share part of their parent tree's effects.

<details>
<summary>The skill tree</summary>

<img src="art/description/skill_tree.gif" alt="The skill tree">

</details>

The core volume of the tree contains mostly replicas of the vanilla hullmods. 

Wormhole Anchors, however, allow your ship to gain access to a variety of unique and powerful modifiers themed around both vanilla and modded factions. 

Anchors start dropping once you have the Janus Device (or earlier if you change that in the mod settings). Story-locked areas only drop their anchor once you've unlocked them. Explore the sector to find out how!

<details>
<summary>Travelling through a Wormhole Anchor</summary>

<img src="art/description/wormhole_anchor.gif" alt="Travelling through a Wormhole Anchor">

</details>

Every major faction has its own volume, with nodes that suit how that faction fights. The Hegemony gives you more armor, Tri-Tachyon gives you flux and sends you an invoice, and the Luddic Path would like your ship to explode, preferably next to someone else's.

<details>
<summary>Unique faction volume nodes</summary>

<img src="art/description/faction_volumes.png" alt="Faction volumes">

</details>

If you're running Random Assortment of Things, Nightcross Armory, Navarchy of Tania, Emergent Threats: IX Revival or LOST_SECTOR, they have volumes too.

<details>
<summary>Spoilers: volumes from other mods</summary>

<img src="art/description/mod_volumes.png" alt="Volumes from other mods">

</details>

</details>

<details>
<summary><h3>Hull upgrades</h3></summary>

Nobody has designed a new hull since the Collapse, and the Domain's blueprints are locked behind DRM older than your grandmother's grandmother. So your crew copies the good ideas they find on other people's ships and welds them onto yours.

Every ship starts with one Hull Upgrade point. Spend it on a section of the ship.

Find Refit Schematics (which start dropping once you reach level 15) that can increase the number of sections on your ship.

<details>
<summary>Unlocking a section</summary>

<img src="art/description/hull_upgrades.gif" alt="Unlocking a section">

</details>

Hull items come in common, rare and unique, and roll prefixes and suffixes the way the Karui ancestors intended.

<details>
<summary>Hull items</summary>

<img src="art/description/hull_items.gif" alt="Browsing and installing hull items">

</details>

Bad rolls? Take the item to the crafting bench and use nanoswarms on it to add, remove, reroll, reshape or freeze its modifiers. You can find nanoswarms or grow them from Nanite Feedstock. You can also corrupt an item and see what happens. Results may vary. Results will vary.

<details>
<summary>Nanoswarm types</summary>

<img src="art/description/crafting_nanoswarms.gif" alt="The nanoswarms">

</details>

<details>
<summary>Using nanoswarms</summary>

<img src="art/description/crafting_use.gif" alt="Using nanoswarms on a hull item">

</details>

Note: no Path of Building, but the codex should give you what you need.

Loot drops where you'd expect: research stations, orbital labs, derelicts and the wrecks of anyone who disagreed with you. The crew gets nothing, as is tradition.

<details>
<summary>LOOOOOOT</summary>

<img src="art/description/loot.gif" alt="Looting an equipment cache">

</details>

</details>

<details>
<summary><h3>Star charts</h3></summary>

Star Charts take you to systems outside the sector, cut off from hyperspace and full of fleets that weren't expecting visitors. Charts drop at tiers 1 through 15. Corrupting a tier 15 chart can take it to tier 16.

Use the Mobile Gateway ability to place a gateway beside your fleet in a star system. Visit it to open tier 1–5 charts without a colony or blueprint. For higher tiers, build a Wormhole Gateway at your colony or use the Outer Reach Atlas ability with No Colony Requirement enabled.

Both gateways open the Outer Reach Atlas, a map of the systems past the edge of the sector. That's where you craft charts and choose which system each one leads to.

If you don't want to build a colony, turn on No Colony Requirement in LunaLib settings and you can open the atlas from anywhere.

<details>
<summary>Opening the Outer Reach Atlas</summary>

<img src="art/description/atlas_open.gif" alt="Opening the Outer Reach Atlas">

</details>

Each atlas system has a faction and a biome. There are 22 anomaly types, including four that require other mods. Which ones you can encounter depends on the system and the mods you have installed. Atlas Catalysts only drop inside charts; turn them on and they add their anomalies to each chart you open.

Charts roll modifiers too, and the same nanoswarms work on them. The modifiers make fleets bigger and bosses nastier, and the rewards better. You asked for this (I think? Maybe it was me that asked for this).

<details>
<summary>Inspecting an atlas system</summary>

<img src="art/description/atlas_system.gif" alt="Inspecting an atlas system">

</details>

<details>
<summary>Crafting a Star Chart</summary>

<img src="art/description/atlas_chart_bench.gif" alt="Crafting a Star Chart">

</details>

Open the wormhole, fly in, kill whoever lives there and take everything that isn't bolted down. The chart is complete once the boss's flagship or station is destroyed. When the run ends the system is deleted, along with anything you forgot to pick up. No it will not bloat your save (I hope).

</details>

<details>
<summary><h3>The Atlas Skill Tree</h3></summary>

Every chart you complete gives you an Atlas skill point. Spend it on the Atlas Skill Tree to enhance and combine anomalies, greatly increasing their difficulty and reward.

<details>
<summary>The Atlas Tree</summary>

<img src="art/description/atlas_tree.gif" alt="The Atlas Tree">

</details>

</details>

<details>
<summary><h3>Officers</h3></summary>

The cat's out of the bag on wormholes. Every faction has worked out how to open one by now, but not even Galatia's brightest have figured out how to get them to point anywhere other than the Outer Reaches, just past the edge of the sector. 

Naturally, they all send officers out there to loot, colonise and climb over each other for power and influence.

Each officer holds a territory and has a rough estimate of power relative to their peers. Every turn they push on each other's borders, challenge each other for rank, and attempt to line their vaults with the treasures of the Outer Reaches.

Beat an officer and they drop everything they carry, lose a rank and lose their territory. They also learn from it. Each defeat leaves a scar matching how your fleet beat them: kite them and they come back faster, bury them in missiles and they come back with better point defence, hit them from behind and they learn to watch their back.

<details>
<summary>Atlas Officers</summary>

<img src="art/description/officers.gif" alt="Atlas Officers">

<img src="art/description/officer_board_legend.png" alt="The Officers board legend">

</details>

</details>

## Requirements

- Starsector 0.98.5a-RC10
- [LazyLib](https://fractalsoftworks.com/forum/index.php?topic=5444.0)
- [MagicLib](https://fractalsoftworks.com/forum/index.php?topic=25868.0)
- [LunaLib](https://fractalsoftworks.com/forum/index.php?topic=25658.0)

Optional:

- Console Commands: adds a bunch of different useful commands.
- A healthy disregard for vanilla balance.

## Recommended mods

These performance upgrades are optional.

| Mod | What it does |
| --- | --- |
| [xCORE](https://github.com/mordzerat/xCORE) | Spreads ship and fighter AI and automatic weapon targeting across CPU cores for smoother large battles. |
| [Mikohime](https://github.com/GaiusCassiusL/Starsector_Mikohime-Unofficial-Java28-Configurator) | Runs Starsector on Java 28 with tuned settings. |
| [Fast Rendering (FR)](https://github.com/cyrrp/starsector-render) | Speeds up rendering, which xCORE leaves unchanged. |
| [VRAM Optimizer](https://github.com/DeCEll-1/VramOptimizer) | Reduces graphics memory use, especially with many mods installed. |

## Compatibility

> [!WARNING]
> Exiled Sector adds permanent hullmods to the ships in your fleet. It is not safe to remove after being used.

It should be safe to add to an existing save.

Nodes that copy a vanilla hullmod also put the real hullmod on the ship as a phantom. It costs no OP and does nothing by itself, but other mods that look for that hullmod will find it, so most mods should work with the tree without needing special support.

I have done specific compatibility checks for multiple mods at this stage, but with the ever-changing nature of the mod scene there may be incompatibilities. If you hit one, `starsector.log` will hopefully say so at startup, or by crashing you to desktop. Please send me that log if it does.

Some modded weapons break (often hilariously) when their beams get split, their shots chain or their shells pierce. Those weapons are listed in:

- `data/config/exiledSector/split_beam_effect_blocklist.csv`
- `data/config/exiledSector/energy_chain_blocklist.csv`
- `data/config/exiledSector/ballistic_pierce_blocklist.csv`

All three files merge across mods, so other mods can add their own weapons to them (and you can take weapons back out, at your own risk).

For mod authors: many nodes put a vanilla hull mod on the ship, such as Shield Conversion - Omni or Integrated Targeting Unit. If a hull mod in your mod removes or blocks vanilla hull mods, add it to `data/config/exiledSector/hullmod_conflicts.csv` in your mod. Put your hull mod id in the `hullmod` column, the vanilla ids it conflicts with in `conflicts` (separated by `;`), and whatever you like in `notes`. Ships with your hull mod will then never get those nodes, NPC ships included, and the node tooltips will show the conflict. The file merges across mods by the `hullmod` column, so your row replaces any row Exiled Sector has for the same hull mod.

```
hullmod,conflicts,notes
my_frontal_emitter,frontemitter; adaptiveshields; extendedshieldemitter,My Mod
```

## FAQ

<details>
<summary><b>How do I earn and spend points?</b></summary>

Nodes initially cost 1/2/3/5 unused ordnance points based on hull size (by default).

After each battle, every ship in your fleet gets XP based on the deployment points of the enemy ships destroyed or disabled, whether it was deployed or not. Harder fights give more XP. If you lose, you get half.

Each level makes the last node you allocated free and refunds any spent OP. If all your nodes are already free, the level is saved so your next node costs nothing.

New ships don't start from zero. A ship's level is never lower than your character level, so a ship you buy or recover at level 12 starts at level 12. Ships below your highest-level ship also get 10% more XP for each level they're behind, up to 4×. You can change both of these in LunaLib settings.

Ctrl-Shift-click an allocated node to remove it and every node that depends on it. Doing this on your starting node clears the whole tree and lets you pick a new start.

</details>

<details>
<summary><b>Do I have to build a tree for every ship?</b></summary>

Yes, but templates and the ctrl + shift + click save you most of the busywork. The skill tree screen's "Save" button saves a ship's nodes and the order you took them in. "Load" puts that plan on another ship. A ship with a different starting point first takes the shortest route to the template. If Auto-allocate is on, each level-up takes the next node in the template for you. Template mode lets you plan a template without spending points.

</details>

<details>
<summary><b>What's the difference between "increases" and "more"?</b></summary>

They're two different kinds of modifier, and they stack very differently. If you've played Path of Exile, it's a similar convention.

Starsector calculates a stat like this:

```java
modified = base + base * percentMod / 100 + flatMod;
modified *= mult;
```

| Tooltip wording | Kind | How it stacks |
|---|---|---|
| "10% **increased** / **reduced** flux capacity" | Percent | All percent bonuses on a stat are **added together** first, including those from vanilla hullmods and skills. |
| "**Increases** flux capacity by 600" | Flat | Added after percent bonuses, so percent bonuses don't scale it. This is different to Path of Exile. |
| "10% **more** / **less** flux capacity" | Multiplier | Applied last, to the total. The tree's multipliers are **added together** first (10% more + 10% more = 20% more; 15% more + 30% less = 15% less), and can't go past 100% less. They still multiply with multipliers from vanilla hullmods and skills. |

For example, with a base of 1000 flux capacity:

- Two "10% increased flux capacity" nodes give 1000 × (1 + 0.10 + 0.10) = **1200**.
- Two "10% more flux capacity" nodes give 1000 × (1 + 0.10 + 0.10) = **1200**, applied after everything else.
- "15% increased", "Increases by 600", a +10% hullmod and "20% more" together give (1000 + 250 + 600) × 1.2 = **2220**.

Numbers are green when they help your ship and orange when they hurt it.

</details>

<details>
<summary><b>How do NPC fleets get skill trees?</b></summary>

All fleets, enemies or allies, can have skill trees on their ships. Flagships, ships with officers and stations always get one, and other combat ships sometimes do.

Outside Star Charts, NPC trees grow with your fleet. LunaLib can cap them by fleet type (15 nodes for pirates, 25 for faction fleets and 35 for AI fleets), off by default. Star Chart fleets go by tier instead, from 26 nodes at tier 1 to 50 at tier 15. Each faction builds towards its own style, so the Hegemony goes for armor and Tri-Tachyon for flux.

You can tune all of this, or turn it off, on the **NPC Fleets** tab in LunaLib settings.

</details>

<details>
<summary><b>How do I unlock hidden nodes?</b></summary>

Hidden nodes show up as sensor ghosts until you unlock them.

Wormholes unlock when you get access to the Gate network, which is when you use the Janus Device at the end of the Galatia Academy story.

Wormholes come in pairs. Take one end and you get the other end for free, though it still counts toward your node limit. Removing either end removes both. Right-click any identified wormhole to jump the camera to the other end.

Hullmod nodes unlock when you learn the matching hullmod blueprint. Neural Interface also unlocks if you have the relevant Neural Link skill.

If you'd rather skip all of this, you can reveal hidden nodes or turn off each kind of unlock in LunaLib settings.

</details>

<details>
<summary><b>When do Hull Upgrades and Star Charts start?</b></summary>

Refit Schematics and unique hull items start dropping at level 15. You start with the Mobile Gateway ability for tier 1–5 Star Charts. For higher tiers, find the Wormhole Tech Blueprint in Limbo. With Vaults of Knowledge, upgrade your colony gateway to a Gateway Array for tiers 6–10 or a Gateway Nexus for all tiers.

</details>

<details>
<summary><b>How do Star Charts get harder?</b></summary>

Each tier has more fleets, bigger fleets, better ships, more and better officers, and ships further along their skill trees. Every chart also has a Star Chart Boss, either a large fleet or a station, which gets stronger each tier. Chart modifiers can make it harder again, by adding fleets, officers, elite skills or fleet quality, or by making the boss bigger or giving you two of them. Higher tiers drop more loot to make up for it, including a small chance of colony items from tier 6.

Some example tiers (the numbers are still being balanced):

| | Tier 1 | Tier 4 | Tier 10 | Tier 15 |
|---|---|---|---|---|
| Fleet size (each fleet) | 75 | 120 | 255 | 413 |
| Number of fleets | 4–6 | 6–8 | 10–12 | 13–14 |
| Fleet quality | 60 | 90 | 150 | 200 |
| Ship skill tree level | 26–29 | 31–34 | 40–43 | 47–50 |
| Extra officers (each fleet) | +0 | +2 | +6 | +10 |
| Extra elite skills (each officer) | +0 | +2 | +6 | +10 |
| Boss fleet size | 270 | 450 | 990 | 1650 |
| Colony item chance | 0 | 0 | 0.3% | 0.8% |

Anomalies add hazards and fleets of their own, like holdouts, convoys, depots and a Remnant Nexus, and those fleets grow with the tier too.

Atlas Officers inhabit various systems in the atlas. These slippery veterans gain "scars" when defeated granting them a bonus based on the way they lost the fight, which make the next time you encounter them more difficult.

From tier 11, chart modifiers can also give enemy ships notable nodes or cripple your own fleet, for example by banning a hull size, lowering your fleet's armor by 90% or turning off ship systems for your fleet only.

Battles outside charts drop charts up to tier 6, based on the strongest NPC ship you beat. To go higher you have to work your way up from inside the charts. Killing a chart's boss drops another chart of the same tier or up to two higher, and chart fleets and salvage drop charts from two tiers below to one above.

</details>

<details>
<summary><b>Can I update mid-run?</b></summary>

Check the [release notes](https://github.com/ExiledPortals/ExiledSector/releases) for save compatibility and back up your campaign before updating. When you update, LunaLib keeps your old values for any settings I've rebalanced, so reset the Exiled Sector settings to default in LunaLib to get the new ones. If you're not sure, load your save, have a look around and quit without saving.

</details>

<details>
<summary><b>How does this fit into the lore?</b></summary>

Your ship isn't gaining sentience and learning kung fu. The tree is you and your crew making lots of small changes to the ship over time, like rerouting conduits, tuning the flux grid to how the captain flies and patching the armor where it keeps getting hit. 

Vanilla hullmods are the same kind of thing, just in bigger steps. A hull that has survived a dozen campaigns shouldn't fly the same as one fresh off a Domain-era template, and a crew that has worked on the same ship for years knows all its quirks and how to get the most out of it.

I may also add a node that teaches your ship kung fu.

Exiled Sector is meant to replace vanilla hullmods. I didn't want to disable hullmods entirely, because that would make the mod parasitic and break the many mods that add their own. Instead, the mix of OP costs and levelling should make the tree the better choice most of the time. Every hullmod you install is 3–4 nodes you didn't take, so keep one when it does something unique (probably from another mod) that's worth it.

</details>

<details>
<summary><b>Why does every ship have its own tree, instead of one for my character?</b></summary>

There are already plenty of character skill overhauls, and I want Exiled Sector to play nicely with other mods, so I didn't want to build something that competes with Second-in-Command or the other overhauls.

A tree per ship also means that finding a cool new ship at any point in a playthrough gives you something new to build up.

One of the things I love most about Starsector is losing myself in designing a ship. Hullmods are the least flexible part of vanilla customisation, and I wanted to replace them with something more interesting.

</details>

<details>
<summary><b>What languages is Exiled Sector available in?</b></summary>

English and Simplified Chinese. It follows the game's language by default, or you can pick one in LunaLib settings.

The Chinese translation is a first draft written by an LLM, so if you speak Chinese and spot problems, please let me know. To add another language, see the [localisation guide](docs/i18n/README.md).

</details>

## Disclaimer

This mod is in development.

It is my first mod and my first foray into OpenGL/game development, and is by no means feature complete or bug free.

AI usage: I am a Java software engineer working in the regulatory sector where AI use is heavily restricted at this stage. I started this project as a way to educate myself on the capabilities of LLMs for clean, maintainable code, so that when people asked my opinion I can give an educated one. I still think giving inexperienced devs access to an LLM is like giving an 8 year old a powerdrill. Claude's Opus 5.5 was used for this project.

The art in the mod comes from starsector-core, royalty-free sources and other mods whose authors kindly gave permission (see Credits).

I am seeking any feedback, bug reports, node suggestions, or faction designs.

You can find me on various Starsector Discords or by direct message @portals_

## Credits

A big thank you to:

- Spectros, for his help and permission to create the Navarchy of Tania volume.
- Lukas04, for letting me build the Exo-Tech and Abyss volumes from Random Assortment of Things.
- YukiM, for the same in Nightcross Armory.
- Kissa Mies and SirHartley, for LOST_SECTOR.
- PureTilt, for letting me turn More HullMods' hull mods into nodes.
- vicegrip, for the same with Emergent Threats.
- vicegrip and Inventor Raccoon, for Emergent Threats: IX Revival, the mod behind the IX Battlegroup volume.
- Inventor Raccoon, for letting me build the Melodic and Dustkeeper volumes from Secrets of the Frontier.

The loot alert sounds are from Path of Exile and are copyright Grinding Gear Games. [CREDITS.md](CREDITS.md) lists every borrowed file, who made it and the terms it's used under.

## License

Exiled Sector is licensed under the [GNU General Public License v3.0](LICENSE). You can fork it, reuse it and change it, as long as your version stays open source under the same license. This only covers the source code. Art and sounds from other mods belong to their authors and aren't covered by the GPL, so ask them before reusing those files.
