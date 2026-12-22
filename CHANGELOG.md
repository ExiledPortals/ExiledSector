# Exiled Sector Changelog

Version 0.15.7 (2026-12-21)

Save compatible.

- Fixed AFAP's startup snapshot failing on every launch when Exiled Sector is enabled.

Version 0.15.6 (2026-12-18)

Save compatible.

- Fixed saves sometimes failing to load when they contain Star Chart enemy fleets.

Version 0.15.5 (2026-12-13)

Save compatible.

- Unique items now have their own Unique modifier slot, and everything a unique does is shown as Unique lines. Inhibitors and Immutable Nanoswarm no longer affect uniques, as they always shouldn't have.
- The remaining armor and hull damage reductions are now less multipliers that compound with other sources. This removes the possibility of achieving no damage taken by stacking the effect.
- Repeated copies of the same reduction now compound instead of adding past 100%. This includes the damage taken, overload duration, ship system cooldown, ECM penalty and weapon malfunction scars.
- EMP damage reduction from Exo-Tech Grid Splice, Salvaged Abyssal Grid, Fortress Lattice and the Grounded prefix now compounds as less EMP damage taken. This gives more room for EMP builds to flourish.
- Planning a skill tree template on a new ship no longer loses the plan and the auto-allocate setting on the next load.
- Fighter bays granted by the skill tree, such as Converted Hangar's, no longer lose their wings when a save loads.
- Loading a save over a running game now behaves like loading after a restart, instead of rebuilding ships from the running game's skill trees and hull items.
- Ctrl+Shift+Click a hull item in the refit Items tab to open the crafting bench with that item selected.
- The hull items screen now lets you select a ship's modules like the vanilla refit screen (only matters when you've switched on the mode that allows modules to have their own hull items).
- New LunaLib setting to make the market Crafting Bench tab open the full-screen bench.
- The market crafting bench now allows opening with the transponder off.
- Cruisers and capitals no longer appear on the deployment screen in shaft fights. This is an invasive change, please let me know if anything breaks.
- Grand Entrance and Kindred Shunt now phase a ship's modules along with it. Looked pretty dumb without.
- Ships given Concord Shift by the Half-Remembered Song now leave Sierra's phase afterimages.
- Fixed some blueprint icons.
- Cargo with many items no longer slows down when market updates re-sort it.

Version 0.15.4 (2026-12-11)

Save compatible.

- New unique armor hull item.
- Atlas Skill Points are now limited by Star Chart tier: tiers 1-5 allow up to 33, tiers 6-10 up to 66, and tiers 11-15 all 100.
- Damage taken reductions are capped at 80% per stat.
- Situational damage taken reductions and all weapon flux cost reductions now apply as their own multipliers instead of adding together.
- Ship system cooldown reductions now have diminishing returns and stop at 75%.
- Multipliers from triggered effects now stack per node like stat multipliers, and reductions stop at 100%. This covers Sacrifice, Rise from the Ashes, Unstable Shields, Heartless armor, EMP and fragmentation damage, flux level weapon damage and flux cost, Hardlight Focus, Plasma Aggregator and Superconducting Conduits.
- Phase-Folded Magazine no longer reloads missiles and refunds each weapon at most once per refire. Oops.
- Phase Anchor now matches vanilla's 1.5x phased boost.
- Increased Vent Rate halved to 10%, bringing the Resistant Flux Conduits wheel to vanilla's 25%.
- Have We Done This Before? now gives 0.5% less damage taken per hit (0.75% integrated), up to 20%.
- Hypatia-Pattern Warpfield now gives 5% energy weapon damage and 15% energy weapon rate of fire (10% and 20% integrated).
- Star Chart elite notables now boost only stat effects, and the boost is halved to 50%.
- The Empty Shell Axion now grants +3 to one affinity per small node in its radius instead of every affinity. The affinity is picked when it drops and a Tuning Nanoswarm can change it.
- Synergy weapon reload speed now multiplies on top of the ship's ammo regeneration.
- Emergency Venting now cuts overloads after the ship's other overload time changes, and never makes an overload longer.
- Star Chart battles and interdictions no longer change reputation.
- Star Chart stations stay hostile whatever your standing with their faction.
- Every Star Chart fleet now joins nearby fights as readily as other fleets, not just bosses.
- NPC ships now pick Defensive Targeting Array based on how far their fighter wings roam.
- The skill tree can now use schematics and node item costs from a docked colony's storage, taking from fleet cargo first.
- Disassembling marked items in the storage view no longer asks for confirmation. The disassembly button lights up while active and marked items get a red frame.
- The market crafting bench's nanoswarm ring now matches the large bench's order.
- The crafting bench storage picker now shows the item actually selected, and stays open when the bench refuses an item.
- The Wormhole Tech Blueprint can no longer be used while Star Charts are switched off.
- Inhibitor tooltips now say they protect against the next modification of any kind. This is a tooltip change only, they already behaved this way.
- Less stutter when NPC fleets spawn, plus smaller performance improvements to tooltips, anomaly records and visuals.

Version 0.15.3 (2026-12-10)

Save compatible.

- Docked markets now have a Crafting Bench submarket.
- Added four critical strike wheels off the outer core ring.
- New Split Optics notable next to Split Chamber.
- Changed Thermo-Accelerator to be more interesting and less broken.
- Machine Precision now gives 1% increased weapon range for every 20 High Tech Affinity and 2% increased autofire target leading accuracy for every 5.
- Doctrine Archive and chaotic copy picks are frozen on the item, so mod updates no longer rotate them (oops).
- A Doctrine Archive can give several nodes the same notable or keystone. This might have some broken outcomes - please let me know if you find any.
- Stacked reductions can no longer push phase cloak costs or crew losses below zero, or deployment points below 1.
- NPC skill trees generate faster and only for fleets your sensors can see. This reduces campaign stutter.
- Made some wheel position changes on the tree to make sure each jewel socket has enough nodes and a keystone to replace.

Version 0.15.2 (2026-12-07)

Save compatible.

- Elite NPC fleets: Endgame factions and bounty fleets (in proportion to their difficulty) get bigger trees, a tree on more ships and stronger node bonuses. The boosts are LunaLib settings.
- Elite ships can go past your node cap, up to a Node Cap Bonus above your ships' node limit (25% by default, a LunaLib setting). Elite ships you recover are capped to your tree size limit.
- The X fleet inspection shows elite fleet detail.
- Modules now get their parent's hull items at full effect, including modules with their own skill tree, and also get their drawbacks.
- New Module Hull Items setting: each module holds its own hull items from its refit tab. Switching it off returns them to storage. Ships docked into a module slot, such as Arma Armatura core units, keep their own hull items.
- A parent's aura hull items don't propagate to its modules. An aura hull item placed on a module with Module Hull Items switched on works specifically on that module.
- The Hull Items button on a module tab switches to the parent ship when in share mode.
- With Module Skill Trees on, the Skill Tree button on a module tab opens that module's own tree.
- Star Chart drawbacks and battle rules now apply to player modules and their fighters, and enemy chart modules and their fighters get chart effects. This was an oversight in the original design.
- Ships projecting an aura show a pulsing glow in the aura's colour and a ring at the aura's radius in combat. A LunaLib setting hides the rings, and an unbound hotkey shows or hides all aura visuals while in combat to avoid clutter.
- Auras now work in the simulator.
- Added four strikecraft related unique hull items.
- Launch Assembly can roll strikecraft crit chance and multi modifiers.
- Hardlight Focus tooltips show a Fitted beams table with each fitted beam's range cut and damage bonus.
- Renamed the Engine Room hull item socket to Engines and Flight Deck to Hangars.
- Aura node blueprints have proper icons.
- The crafting confirmation is shorter.
- Removed the Crafting Bench button from the inventory and market screens.
- Improved star chart closing code to avoid stuttering.
- Opening a dialog with an NPC fleet builds only that fleet's skill trees straight away.
- Fixed a crash when changing a Socket Items filter while a filter dropdown was open (hopefully).

Version 0.15.1 (2026-12-05)

Save compatible.

- Hid the Kesteven, Tania, IX Battlegroup, Melodic and Dustkeeper volumes until you find one of their anchors. Existing saves that already hold one of their anchors, or have nodes allocated in them, open those volumes on load.
- Cold Reserve Banks is now locked behind a node blueprint, like the other flux reservation notables.
- Shortened the node blueprint tooltip to vanilla's "Right-click to learn".

Version 0.15.0 (2026-12-05)

Save compatible.

- Skill tree more and less multipliers now compound like Starsector's own instead of adding together: two nodes with 20% more give 44% more and two with 30% less give 51% less, so stacked reductions can no longer reach 100% less. Modules, NPC tree scaling and stat breakdowns compound the same way.
- Modules now share their parent's tree in full instead of half, limited to flux capacity, flux dissipation, hull, armor, weapon damage, weapon range, damage type and critical strike bonuses, plus the same bonuses for strikecraft the modules launch. Flat effects such as Heavy Armor's armor scale to the module's hull size.
- A node with a drawback outside those stats, other than to speed or maneuverability, passes nothing to modules.
- New Module Skill Trees setting: each module of your ships gets its own tree, using its parent's level and paying for nodes from its own ordnance points. Open it by clicking the ship at the bottom of the skill tree screen.
- The skill tree opens from any module tab in the refit screen and shows the parent ship's tree. A ship docked as a module, such as an Arma Armatura core unit, still opens its own tree.
- The ship parts figure on the skill tree now shows each part's weapons, and docked ships appear in it as parts that open their own tree.
- Removed the 80% aura reservation cap: auras can reserve up to 100% of flux capacity or fragment swarm size. Anything that would push a ship past 100% is refused. A ship that still ends up over 100% disables its most recently added auras and shows a warning until it is back under.
- Reworked corruption: corruption implicits on hull items and subroutines come in three tiers (70%, 25% and 5% chance, with tiers 2 and 3 at 1.5x and 2x the values).
- Hull items can roll new tier 2 and tier 3 corruption implicits for flux reservation efficiency, aura area and effect, d-mod effects and critical strikes, and no longer roll other parts' own implicits.
- Every Derelict Forge can twice corrupt a corrupted hull item or subroutine. This may destroy it, give it two corruption implicits, stretch its value ranges, or turn a unique into a rare or a rare into a unique.
- The Contraband Modspec Cache now drops uncorrupted with one node, and corrupting or twice corrupting it can add another.
- The Corrupted Nanoswarm is now called the Unshackled Nanoswarm.
- Added a new unique Tri-Tachyon hull item.
- Added several new star chart modifiers.
- Unique planetary conditions from phase-displaced planets now spawn on random planets within systems instead of being randomly added to planets after they were transported from the outer reaches.
- Phased planet supply traits now also add their output to other modded mining, farming and aquaculture industries.
- Drastically improved Doctrine Archive modifiers and replacement nodes.
- Fragment Swarm is now a keystone in the Threat doctrine archive, so it is always offered. New Threat notables: Splinter Strikes, Saturated Swarm and Hive Covenant. Fragment nodes now ignore a Shrouded hull's shroud.
- Adaptive Drone Bay and Adaptive Gravity Drive are added to the AI Subsystem Integration wheel.
- Defender Flare Bays gain 20% increased damage to missiles and fighters.
- New node blueprints unlock Rationing, Telemetry Uplink, the three tech Masteries, Thermal Dispersal Field, Tuned Projector Housings, Reactor Signal Tuning and Field Coil Array. They are found in hull mod salvage and in military and black markets.
- Every MoreHullMods node now matches MoreHullMods exactly: integrated nodes give MoreHullMods' S-mod effect, these nodes no longer share with modules, and Emergency Venting System can no longer be integrated.
- A tree wormhole pair now counts as one node toward the node limit instead of two.
- Ctrl-clicking a Subroutine Socket displays each free Wormhole Anchor you can socket. Socket Items gains a Type filter that hides Wormhole Anchors by default to keep clutter out of that menu.
- In template mode, Ctrl-Shift-click now properly removes a planned node and every planned node that depends on it.
- The item picker can take a socket or section item off a ship in storage and put it on the selected ship, while you are docked where that ship is stored.
- New Autopilot by Default setting: the player ship starts each battle on autopilot, and again after you take command of another ship. I am a terrible pilot, and play this game like an autobattler. Don't judge me.
- The X fleet inspection is now a fleet overview: doctrine, ship roles, main themes, levels against your fleet, and a grid of ships you can click to open their skill tree in the codex. This stops large fleets from freezing the game (oops).
- Beams on ships with Lion's Gaze or a Prismatic hull item reach their target instantly. Split beams fired at a target inside a station's shield or hull no longer fire back out through the station. This is technically a DPS buff (more time on target).
- Entropy projector arcs and the Phase Coils, Temporal Shell, Drone Bay, Flight Command and Gravity Drive nodes now look like their Emergent Threats originals.
- Spent an absurd amount of time reviewing and re-writing flavour text on all player-facing text.
- The crafting bench no longer shows a line at the top describing what a crafting item just did.
- Updated for the 0.98.5a versions of other mods: Secrets of the Frontier's hack penetration, Breachwarp refreshes and wisp immunity, new Ace Carrier Core and Political Officer conflicts.
- Hull item socket lines now target hulls whose files were renamed. The shield line points at the shield centre, the Engine Room line at the widest engine flame and the Flight Deck line at the launch bay nearest the hull centre. Some lines will still point randomly in the centre.
- Hold the Line's integrated bonus no longer reads as a downside.
- Fixed twinned station guards dropping the twin's Star Charts.
- Fixed a catalyst and an Atlas search together highlighting nodes that match only one of them.
- Fixed confirm dialogs losing their action and hover tooltips drawing over them.
- Fixed chart storage and the atlas anomaly panel losing their scroll position.
- Fixed keyboard panning moving the skill tree while typing in the socket item search.
- Fixed the over-reserved warning staying on screen after the skill tree closes.
- Fixed station nodes, free wormhole ends and granted nodes counting toward fleet power for hulls with free nodes.

Version 0.14.0 (2026-12-01)

Save compatible.

- Added the IX Battlegroup, Melodic and Dustkeeper volumes, and three new Nightcross wheels.
- Reworked the Stargazer notables into stardust hull mods that cost a Stardust Core.
- Added 25 unique hull items and 3 unique subroutines for you to discover.
- Added Auras as a concept. Many existing effects that behaved like auras are now treated as such, and have a flux capacity reservation cost. Auras can be made more powerful with Aura Effect, Reservation Efficiency and increased Aura Area of Effect.
- Added aura wheels that share stats with nearby allies or make flux reservation cheaper.
- Added critical strikes. Weapons have no base critical strike chance; nodes and hull items grant it, and a critical strike deals 10% extra damage by default. The extra damage from a critical strike does not factor into armour damage taken calculations. Burst beams roll once per burst and continuous beams every 3 seconds.
- Added critical strike hull item modifiers to the Remnant Expanse, and the Fire Control Suite implicit is now +3-5% critical strike chance.
- Reworked the Tri-Tachyon, Luddic and Remnant Doctrine Archives. The Remnant one is now the Shackled Refit Core.
- Moved several biome and hull item modifiers to other biomes or parts. Relay-linked and Enduring are retired, and items carrying them now have Predictive and Stimmed instead.
- Retired Phoenix Ash Archive and P-Space Lattice, and Empty Shell Axion now grants +3 to every affinity per small node in radius.
- The Derelict Forge's Graft now adds a modifier from another chosen hull item type.
- Added tutorials for the skill tree, sockets, the Hull Items screen and the crafting bench. They can be replayed from the new ? button and switched off in settings.
- In the skill tree, Q and E cycle ships, X jumps to the next ship with unused points, and the fleet dropdown marks ships with unused points.
- Holding ALT on the skill tree shows arrows to nearby discovered volumes, and ALT-clicking on the arrow pans there.
- AI Subsystem Integration is now gated the way Emergent Threats gates it, and a Contraband Modspec Cache no longer rolls the AI subsystem nodes.
- Added a LunaLib slider for the integration hold time and an Arachnophobia Mode setting.
- Midnight sells Remnant wormhole anchors once she is Friendly.
- Simplified Accelerated Shields and reworked the Integrated Armor cluster.
- Equivalent Exchange Core now converts 50-150%.
- Hull item tooltips are cleaner, and many items got new art.
- NPC builds now have roles, combat priorities and more coherent paths, and generate faster without stalling the game.
- Added hull mod conflicts for Advanced Modifications and ScalarTech.
- Variants Lib no longer rebuilds Star Chart fleets.
- Industrial Evolution keeps the socketed items of ships it holds, and a lost ship's tree moves onto its recovered wreck.
- The Gateway Array research is in a new spot for Vaults of Knowledge 6.0.0.
- MagicLib's Paintjob button sits below the refit buttons.
- Fixed Listening Post pickets drifting off the depot after its vault is taken.
- Ion Bolter Rounds' arcs now scale with the target's shield pierce resistance.
- Coalition Flight Doctrine now follows later range changes.

Version 0.13.1 (2026-11-24)

Save compatible.

- Added More HullMods support: all 21 of its hull mods are now notables, many with improved integrated effects.
- Added Low Tech, Midline and High Tech Mastery wheels
- Added Emergent Threats hull mod nodes on the outer rings: Field Repair Nanites, Modular Bolt Coherer, Attuned Emitter Diodes, Modular Fleet Override and Unified Targeting Core.
- Added the AI Subsystem Integration node, a research station orbiting the central star. Integrating it lets the ship pick one of Emergent Threats' 15 adaptive subsystems. On automated hulls it is free and doesn't count as an integration. NPCs get the subsystem Emergent Threats would give them.
- Added a new biome to the atlas, with 9 new hull item modifiers
- A hit can now have several damage types at once. Partial conversions, Ion Spill and Ion Cascade now move their share into the same hit instead of dealing a separate one. This makes partially converted damage possible without mechanically making it two separate hits. This is a fundamental change to the way Starsector handles damage, and may cause cross-mod issues. Please report anything if it comes up.
- All damage conversions now apply once, at the same time. Converted damage is never converted again and keeps none of its old type's bonuses. The original implementation was an oversight on my part.
- Once a chart's boss falls, the chart's other fleets gather where it died and hunt you together. Either run, jump out, or prepare for another big fight.
- Lowered the Sluggish, Anchoring and Phaselocked chart modifiers as they could get out of control with increased effect of chart modifier nodes on the atlas skill tree.
- The atlas map now has depth
- Added some more visual effects to the Atlas and the Skill Tree
- Atlas territories and biomes no longer show empty holes.
- Weapon effects with the same value now share one tooltip line.
- Downsides on integrated nodes now stay red.
- Safety Overrides now blocks active venting outright, as in vanilla.
- Nodes from other mods now credit their source mod and author in the F1 tooltip.
- The Hull Upgrades tab now shows your feedstock count, and the hull screen tab buttons no longer resize when switching tabs.
- Infused Feedstock stacks now play one loot alert instead of one per item (haha oops).
- Crowded bow and stern sockets moved over the ship's centre line, so their connectors stay clear.
- Added a warning that a pattern link breaks only when the linked ship is destroyed and not recovered.
- Atlas anomaly art now orbits the system centre, so it no longer passes through binary and trinary stars.
- Built against Starsector 0.98.5a-RC9, and still runs on 0.98a-RC8.

Version 0.13.0 (2026-11-22)

NOTE: Save compatible, but close any open wormholes to the Outer Reaches before updating!

- Added the Atlas Tree with notables for most anomalies. Farming strats are finally on the menu.
- Added the Phase Displacement Gate, a new structure that phases a planet from the Outer Reaches into the sector. Build it at your Gateway colony within range of a working coronal hypershunt and lock a surveyed Star Chart planet. A Phase Gate then opens in the Gateway system and the planet slowly phases through it. It's unlocked by the Displacement Theorem, dropped by tier 15 or higher Admirals.
- Added Atlas officers, who hold territories on the atlas, take turns, challenge each other, scavenge items and drop everything they carry when defeated. A new Officers board shows their ranks, links and sightings. Nobody tell Warner Bros.
- Atlas officers pick up scars from fighting that buff their whole fleet, and their flagships carry the d-mods and epithets to match.
- Faction Skirmishes are now battles between two Atlas officers on a territory border, and the chart counts as completed when both flagships are defeated.
- Each anomaly now has its own unique reward type.
- Crafting is greatly expanded with more inhibitors and the new infused feedstocks.
- Depots now hold prototype hull items, with a prototype implicit in place of the base's implicits.
- Atlas Catalysts are now save-wide toggles set in a system's zoomed-in view, and they add their anomalies to every chart opened from the atlas.
- Redeployment Orders, Assault Orders, Flagship Orders and Powerful Boss are removed.
- Woken comm relays offer three boss reward and scar pairs. They apply to the current system's boss.
- The atlas zooms into a tilted view of the focused Star Chart system for a nicer effect.
- Added an Outer Reach Atlas search bar.
- Black hole derelicts can drop hull items with an immutable modifier, Remnant Nexus drops have an overcharged modifier, items dropped in an open Spatial Breach can be warped, and Stellar Flares drop items with a lucky modifier.
- Dense Nebula now builds settling dust: each battle won there adds a stack that increases the boss's star charts.
- Each Star Chart prefix has its own rewards, and Fortified is removed.
- Removed the Asteroid Storm anomaly.
- Pirate holdouts now attack outside owners of Pirate Badlands systems.
- Pre-Collapse Facility guards drop items.
- Excavation sites drop only inhibitors.
- Chart loot is simpler: item quantity sums into one value, objectives give no separate rewards and bosses drop as bigger fleets.
- Corrupted charts carry enemy scaling and loot curves on past tier 15.
- A fully surveyed planet's own dialog now offers its Star Chart bolt-hole, and cleared ones can be phase locked.
- Every modifier and skill type has theme tags, shown in F1 tooltips, which weight modifier rolls and NPC focus.
- Added seven inhibitors that lower one theme tag's chance on the next modifier roll.
- Added Infused Crafting with threat, shroud and phase feedstocks and tagged crafts: reforges, rerolls, damage conversion and focused exchange. Nanoswarm biome crafts moved there.
- Added the Adaptive and Grafting Nanoswarms, and storm battle drops carry a biome modifier.
- Overhauled the Derelict Forge with fixed programs, feedstock costs and Biome Infusion.
- The crafting bench can use items in the docked market's storage.
- Crafting item tiers are now Common, Rare, Unique and Mythic, and crafting items drop from one pool shifted toward rarer ones by chart tier and item rarity. Treasure also raises crafting item rarity.
- Item rarity now turns hull item drops unique instead of adding extra uniques.
- Added hull item patterns, which clone one ship's normal hull items onto linked ships of the same hull type.
- The hull item codex has prefix and suffix columns plus biome and Engram tables.
- The Crew Quarters section is now Crew, with a crew cybernetics theme, and Reactor Regulator is now Reactor.
- Refit Schematics sell for 1,000 to 4,000 credits by tier instead of 25,000.
- The Threat and Shrouded volumes are retired into the Fabricator Seed and Shroud Graft archives. Saved anchors become the matching archive, and socketed ones are unsocketed.
- Added the Explorarium volume: eight derelict-drone notables around a survey mothership, unlocked by defeating one. The anchors drop from any drone fleet after the volume is unlocked.
- Repositioned ship skill tree nodes.
- The ship XP curve is steeper from level 35, and the difficulty XP bonus is off by default. You can change this config back if you'd like.
- Integrated Point Defense AI matches vanilla, and the base node gets 50% damage to missiles.
- Honor Guard's flagship speed bonus is capped by hull size.
- Adaptive Munitions now grants 40% less fragmentation damage.
- Secrets of the Frontier's Concord Shift ships can take phase nodes.
- Added a LunaLib setting that keeps Auto-allocate from spending ordnance points.
- Symbiotic Void Creatures hulls no longer get NPC skill trees.
- Shift+Backspace clears the skill tree text fields.
- Clicking a socket hides hull items the ship's crew can't use (to stop you wishing you could put automated-only hull items on your crewed ships).
- Fixed Phantom conflict reverts failing when the player fleet has no fleet data.
- Fixed an Esc press in the console also closing the window under it.
- Lower campaign and combat overhead.

Version 0.12.9 (2026-11-20)

Save compatible.

- Fixed a rare campaign crash (ConcurrentModificationException) while NPC fleets nearby were being levelled.

Version 0.12.8 (2026-11-16)

Save compatible.

- Esc in the codex no longer also closes the Crafting window, Hull Items or the Atlas behind it.

Version 0.12.7 (2026-11-13)

Save compatible.

- Removing skill tree nodes now returns ordnance points first, and free allocations only once no OP-obtained nodes remain, matching the order they are spent in.

Version 0.12.6 (2026-11-12)

Save compatible.

- Added support for Starsector 0.98.5a. 0.98a-RC8 still works.
- Recovery Shuttles now recovers 10/20/40/80 more pilots by hull size (15/30/60/120 when integrated), in place of less pilot casualties.
- Reinforced Bulkheads now also gives this ship 40-60% more hull and CR when recovered after battle.
- Makeshift Shield Generator no longer reduces top speed.
- Escort Package now reduces armor damage as well as shield damage, and works on every hull size.
- Safety Overrides now adds 40% more crew lost past peak performance time and doubles crew salaries.
- The new Recovery Shuttles, Reinforced Bulkheads and Safety Overrides campaign effects only work on 0.98.5a.

Version 0.12.5 (2026-11-12)

Save compatible.

- Fixed the template buttons overlapping the Integrated Nodes button at 1280 screen width. The Save, Load and Rename buttons have shorter labels.
- Fixed the stat panel overlapping the current template's name above the template buttons.
- The level bar now shows unspent free allocations as "Level 5  (2 unused points)" instead of "Level 5 - +2 Free".
- Merite Lunge now grants 100% increased mass and 70% less maneuverability (was 50% and 35%). Integrated, it grants 150% increased mass instead of a smaller maneuverability penalty.

Version 0.12.4 (2026-11-10)

Save compatible.

- Added a LunaLib setting for how integration story point costs grow: Exponential (1, 2, 4, 8...), the new default; Additive (the old behaviour, where the nth integration costs n); or Static (2 each). Refunds follow the current setting.
- Increased EMP damage now also applies to weapons and arcs that deal only EMP damage, and Ion Cascade and Ion Spill now convert their EMP too.
- Ion Cascade and Ion Spill damage now lands where the hit struck, even after the target ship moves or turns.
- Clicking a hull item socket now hides hull items the ship's crew can't use.
- Headings in tooltip tables, the stat sheet and the chart window now use the larger title font.

Version 0.12.3 (2026-11-10)

Save compatible.

- Wormhole anchors of the same kind now stack into one tile in Item Storage, with a count; installed anchors keep their own tiles.
- Defeating a deserter bounty's flagship now always drops the wormhole anchor of the faction they deserted (once that anchor can be found at all).
- Open markets now stock wormhole anchors on half their restocks; military and Exo-Tech markets still stock them every time.
- Integrating a node or resetting integrations now updates the ship's stats and hull mods right away.
- "No longer grants" lines in integration tooltips now keep the colour of the line they remove, so a dropped downside stays red.

Version 0.12.2 (2026-11-09)

Save compatible.

- Integration previews and integrated tooltips now list only what changes, with the bonus in story point green.
- Integrated Hypatia-Pattern Warpfield also adds 5% energy weapon damage and rate of fire.
- The nodes bar shows template-planned nodes in brackets.
- Hovering the logistics schematic button highlights logistics nodes.
- Every number in skill tree tooltips is now highlighted.
- Hullmod exclusivity lists now show the node’s own hullmod and only those conflicting hullmods you know or your ship has (to avoid insanely long tooltips for Safety Overrides).
- The skill tree hullmod is renamed to Exiled Sector Modifications (it counts Hull Items too).

Version 0.12.1 (2026-11-09)

Save compatible.

- Skill tree templates now work on ships with any starting root.
- Wormhole, Wormhole Exit and Exoship nodes now say right-click to travel, not Ctrl-click.

Version 0.12.0 (2026-11-09)

Save compatible.

- Integrated nodes: similar to S-mods, you can now spend story points on a notable or keystone to integrate it more deeply into your ship. Doing so grants additional effects. This adds 304 new bonuses to the tree, many of which are unique.
- NPC ships integrate as many nodes as they have s-mods. Recovered hulls lose their integrations.
- Added the Deintegration Schematic, which clears every integration on a ship and refunds the story points spent.
- Skill tree templates can mark nodes for integration. Auto-allocate won't integrate them automatically.
- Module trees now apply when the ship is built, so refit module tabs show the share from the parent ship's tree.
- Travel through wormholes with right-click instead of ctrl-click. Ctrl-click now allocates a wormhole like any other node.
- Logistics nodes can be changed near a spaceport, not only while docked.
- NPC level caps are off by default and can be turned back on in LunaLib settings.
- Every faction's Wormhole Anchors are stocked at each of that faction's markets 100% of the time.
- Sensor Array Star Charts drop more Atlas Catalysts.
- Concussion Shells' disable chance now scale with the time between the weapon's shots, so rapid-fire weapons no longer keep a ship permanently disabled.
- Ion Cascade counts only the nearest disabled part and converts 30% of its EMP, that shit was crazy broken.
- Phantom Wake's fade burst pierces shields.
- Packed Capacitors and Efficient Vents are now Flux Coil Adjunct and Flux Distributor as they should always have been.
- Shield Arc Multiplier nodes behind omni-shield are removed, the integrated bonus covers their removal.
- Fixed ammo reload counting for skill tree effects.
- Node flavour text and skill tree layout edits.

Version 0.11.2 (2026-11-08)

Save compatible.

- Fixed a crash when opening the Intel screen or the map in hyperspace while a nebula Star Chart was open.

Version 0.11.1 (2026-11-08)

Save compatible.

- Skill tree templates are now shared across all your saves. They're stored in `saves/common/exiledSector_skillTreeTemplates.json.data`, and templates already in a save move there when you load it.
- The game re-reads the template file whenever you open the skill tree or the template list, so outside planners can edit templates while the game is running.

Version 0.11.0 (2026-11-08)

Save compatible.

- New Navarchy of Tania volume, active when the Navarchy of Tania mod is installed, with 7 new notables.
- Phantom Wake afterimages no longer count as ships for allies, enemies or targeting, cost no deployment points and can't take command.
- Rite of Mortification no longer chains overload hull costs.
- Litany of the Fallen on station modules now counts the station's crew.
- Rift Strike and Resonator Payload now trigger only from the ship's own weapons.
- Ion Spill no longer hits once the shield has moved off the impact point.
- Contraband Modspec Caches can no longer roll hidden, concealed or redacted nodes.
- Remnant stations in Star Charts no longer launch Nexerelin Remnant raids or AoTD: Virtue of Society Rogue AI attacks.
- Secrets of the Frontier's scripted story fights no longer drop Exiled Sector loot.
- DIY Planets bar quests no longer place their stations inside an open Star Chart.
- The Skill Tree and Hull Items refit hotkeys are now LunaLib keybinds.
- Compatibility checks updated for Second-in-Command 2.1.1, Nightcross 2.1.7, Navarchy of Tania 1.3.1 and GraphicsLib 1.12.2.
- Domain-Pattern Laminate's flavour text now covers shields and armour.

Version 0.10.13 (2026-11-07)

Save compatible.

- The skill tree gains 77 new nodes, 23 notables.
- A new redacted volume for you to discover.
- Several existing wheels are reworked, and Combat Vision and Optimised Lenses are retired. Sorry, you'll have to get your flat range bonuses elsewhere.
- Faction and mod volumes are drastically reshaped to be more interesting. In some cases this makes nodes a little further away.
- Section and crafting bench sockets have new visuals using proper vanilla FX.
- Item confirmations are reworded, and schematic confirmations show how many you hold.

Version 0.10.12 (2026-11-06)

Save compatible.

- Ctrl-Shift-click on a node that only a wormhole exit leads to now installs a spare Wormhole Anchor for that exit in the nearest Subroutine Socket on the way, allocating the socket first if needed.
- The Converted Hangar deployment cost increase now shows in red instead of green.
- Biome modifier descriptions now use vanilla wording and terms.
- The Logistics Schematic icon now fits its cargo cell instead of being drawn oversized.

Version 0.10.11 (2026-11-06)

Save compatible.

- Logistics notables and keystones are now capped at 2 per ship like vanilla, and you can only allocate or unallocate them while docked at a market with a spaceport or station (sorry, I know this felt like good qol but Alex designed it that way for a reason). Ships already over the cap keep their nodes.
- Added the Logistics Schematic, which raises one ship’s logistics cap by 1. It drops from battles and site finds like the Refit Schematics.
- Skill tree templates now remember wormhole anchors. Auto-allocate sockets a matching anchor from storage so later steps past the wormhole can follow.
- When a template step can only happen while docked, the level-up keeps its free allocation instead of refunding OP, and auto-allocation runs again when you next open a market.
- Battle loot and other loot rewards now move from cargo into storage once the loot screen closes.
- Fixed Converted Hangar not having a downside.
- Fixed High Scatter Amp not having vanilla’s +10% beam weapon damage.
- Reworked Empty Shell Axion.
- Star Chart fleets and bosses are 50% larger, and fleets of 50 or more ships use larger hulls instead.
- Allied fleets inside Star Charts no longer change faction reputation.
- With Ruthless Sector, impressive victories inside Star Charts no longer grant reputation.
- Large Tooltip Text now also enlarges crafting bench tooltips and the item details pane.
- Crafting item descriptions are now one highlighted line each, shown in white in cargo tooltips.
- Drastically improved the default font (matching vanilla).

Version 0.10.10 (2026-11-05)

Save compatible.

- Fixed a crash when moving the mouse inside a Star Chart while another mod (such as Ashes of the Domain) is installed that handles campaign mouse input first.
- Fixed the same mouse input conflict on the Hull Items screen.

Version 0.10.9 (2026-11-05)

Save compatible.

- Added a Large Tooltip Text setting (LunaLib, off by default) that restores the larger tooltip sizes from before tooltips were matched to vanilla, for both skill tree and item tooltips.

Version 0.10.8 (2026-11-05)

Save compatible.

- New nodes in the Persean League and Sindrian Diktat volumes.
- Root Conduit now properly grants affinity per node on the allocated route from the root to its socket.
- Empty Shell Axion buffed, now grants affinity to every type per node, takes over only small nodes and has a larger radius.
- Level XP costs now keep growing up to the max level by default. It was way too easy to get to level 50. This sets the groundwork for chart modifiers that increase experience gained.
- Ordinary Star Chart fleets now avoid or shadow a stronger player fleet until nearby allies tip the odds. Bosses and their station guards still always engage. Everything in charts was far too aggressive.
- Excavation shaft fleets are now 80% the size of the chart boss. Better fights, better loot.
- Crafting item drops no longer scale with battle difficulty.
- Anomalous Debris fleets drop half as much loot.
- P-Space Lattice no longer drops until it gets a better design.

Version 0.10.7 (2026-11-05)

Save compatible, but finish or abandon any open Star Chart run with a Supply Convoy before updating.

- The crafting bench has a new Advanced Search for hull items. Build rows that each check one stat's total (implicits and explicits added together) against a minimum, a maximum or both. Rows go into groups: an And group needs every row to pass, a Count group needs any N of its rows. Type and rarity filters are included, and searches stay in effect after you close the pane. A help icon explains how it all works.
- New notables with their wheels in the Hegemony and Persean League volumes, plus node, icon and wording updates across the skill tree.
- Ctrl-Shift-click an unallocated node to allocate the shortest path to it.
- The skill tree can be panned with WASD or the arrow keys, and closed with the same shortcut that opens it.
- The Supply Convoy anomaly is now a single fleet with boss-style warships. Beating it drops normal chart fleet loot, and its cache holds 80% of its loot.
- Hull items now get a biome modifier 30% of the time, and items carrying one show a biome-coloured outline and arcs.
- Players below the unlock level are told when hull items start appearing.
- Tooltip text sizes now match vanilla.
- Fixed a crash when other mods' rules ran in Exiled Sector dialogs, such as Exotica Technologies with anomalous debris fleets.
- Fixed hulls with a phase defense slot but no phase cloak qualifying for phase nodes and the Phase Coil socket.
- Fixed the stat panel's projectile speed row ignoring all-projectile speed bonuses.
- Fixed speed-based shield damage reductions showing in the wrong colour in tooltips.
- Fixed new templates being named after the hull's (D) variant.

Version 0.10.6 (2026-11-04)

Save compatible.

- Wormhole anchors drop from won battles 50% more often.

Version 0.10.5 (2026-11-04)

Save compatible.

- Star Chart fleets and bosses are a quarter of their previous size, and vanilla no longer swaps chart fleets past 30 ships for fewer, larger hulls. This includes the Fortified and Warded modifiers and the anomaly and atlas size bonuses.
- Chart fleets drop loot four times as often per deployment point to match, so a chart's total rewards stay the same. Drops from fleets outside charts are unchanged.
- Live Munitions crew losses are tripled.
- Affinity options are now listed high tech, midline, low tech.
- Stat source tooltips now name Bulk Transport, Salvaging, Navigation, Containment Procedures, Makeshift Equipment and Coordinated Maneuvers instead of showing a raw modifier id.

Version 0.10.4 (2026-11-04)

Save compatible.

- Hull items dropped in Pirate Badlands, Remnant Expanse, Frozen Fringe, Furnace, Collapsed Reach, Derelict Graveyard, Threat Expanse and Storm Belt systems can now carry that region's own modifier for their part, as Abyssal Rift items already could.
- Region modifiers now drop on 10% of hull items from those systems.
- Expanded hull item tooltips list region modifiers under their region's name.
- Expanded hull item tooltips now mark which modifiers are prefixes and which are suffixes.
- The hull items panel has a new advanced search pane: filter stored items by modifier, with per-stat totals and a stat picker for each socket type.
- Fleets in Anomalous Debris no longer drop AI cores.
- Currency items are now called crafting items.
- The stat breakdown's "Flat Added" column is now called "Flat".
- Shorter Equivalent Exchange Core description.

Version 0.10.3 (2026-11-04)

Save compatible.

- Closing the Outer Reach Atlas opened from a colony's menu no longer leaves the dialog with no options.

Version 0.10.2 (2026-11-04)

Save compatible.

- The Abyssal Rift has new content: RAT's abyssal stations as salvage sites, the Abyssal Shipyard, the Abyssal Research Complex and the Abyssal Storm anomaly.
- Hull items dropped in the Abyssal Rift can get Rift-only modifiers.
- Entering a chart wormhole now costs fuel, more at higher tiers.
- Derelict Forge costs no longer scale with chart tier.
- Every vanilla faction volume has new affinity nodes, placeholder travel nodes for future wheels.
- The codex now shows station modules' skill trees.
- The atlas can be opened from the gateway colony's menu and remembers where it was last viewed.
- Hull item and catalyst descriptions have been reviewed.
- Various fixes and visual tweaks.

Version 0.10.1 (2026-11-03)

Save compatible.

- Hull item storage filters for status, rarity, type and sort are now dropdown menus, with a Reset filters button.
- Hull item search now matches words within a single line, so you can find a specific modifier. Quoted words match as one phrase, commas separate terms that must all match, and a number with a + (such as shield upkeep 20+) shows only lines of at least that value.
- Hull item storage can be sorted by newest, oldest or rarest.
- The item last crafted on the Crafting Bench is listed first and selected when the bench closes.
- Rebalanced Low Tech and Midline Affinity, and their tooltips now show the ship's current bonuses, with F1 listing each step.
- Stat breakdown tooltips now list every source in one table with flat, percent and multiplier columns.
- The Abyssal Rift atlas region is now available with Random Assortment of Things installed. Its systems are colossal photospheres with no planets or regular anomalies.
- Using the Outer Reach Atlas ability can no longer lock the game.

Version 0.10.0 (2026-11-03)

Save compatible, though expect some weirdness.

- Added the Outer Reach Atlas, a map of the systems beyond the sector where Star Charts are crafted and opened, with 20 atlas anomalies.
- Added Atlas Catalysts, which add anomalies to atlas systems.
- Every Star Chart tier now has a boss, either a fleet or a station, and a chart completes when the boss's flagship or station is destroyed.
- Added 40 Star Chart modifiers, including red-tier drawbacks and modifiers that grant skill tree nodes.
- The Wormhole Gateway is now unlocked with a Wormhole Tech Blueprint from Limbo, and wormhole anchors need the Janus Device unless a setting allows them earlier.
- Hull Upgrades are replaced by Refit Schematics, or by Star Chart progress if you choose that in the settings. Old Hull Upgrades become Standard Refit Schematics.
- Added an optional Master Schematics mode, off by default, that locks each ship's skill tree until a Master Schematic is used on it.
- Caps, Vents, Hull and Logistics nodes now give Low Tech, High Tech or Midline affinity, which turns into hull, armor, flux and logistics bonuses. Roots grant affinity of their own.
- Station modules now share part of their parent ship's skill tree, set by the Module Share setting, and combat stations get skill trees of their own.
- Added another redacted volume.
- Added 29 unique hull items, many tied to factions, plus new unique subroutines and affinity related hull items. Hull items are now split between crewed and automated ships.
- Added Engrams and the Annulment Nanoswarm to crafting.
- The skill tree can now switch ships from the ship card, shows a full stat sheet, applies allocations instantly and marks nodes granted by socketed items.
- Nodes that conflict with a built-in, permanent or S-modded hull mod are now refunded.
- The skill tree, Hull Upgrades and Star Charts can each be switched off in the LunaLib settings, which are now split into tabs. Added a fixed NPC level mode.
- Many skill and node names changed. Allocated nodes carry over.

Version 0.9.12 (2026-10-30)

Save compatible.

- Battles no longer stop at 25 hull item drops; big battles now drop everything they roll.
- Hull Upgrades from battles now come in a random hull size, the same as from salvage and tech mining, instead of following the hull sizes of the ships you defeated.

Version 0.9.11 (2026-10-24)

Save compatible.

- Fixed fighter wings disappearing from ships whose fighter bays come from skill tree nodes, which happened on the first save load after starting the game.

Version 0.9.10 (2026-10-23)

Save compatible.

- Star Chart enemy scaling is doubled at every tier: fleet size, warden size, officer levels, officers per fleet and fleet quality. Tier 15 is now 1100% fleet size, 200% quality, and 10 extra officers and officer levels.
- Fleet quality can now go past 100%, up to 300%. Every 50% of quality over 100% gives chart ships on average one S-mod.
- The per-fleet and warden size caps are doubled, so extra size still turns into extra fleet strength past them.
- Colony item chance from Star Charts is cut by 80% at every tier (tier 15 goes from 4% to 0.8%).

Version 0.9.9 (2026-10-23)

Save compatible.

- Coalition Flight Doctrine: fighters in each mixed group now fly at the group's average top speed, so mixed formations stay together.
- Coalition Flight Doctrine: fighter routing now runs only when fighters launch instead of on a timer, for less per-frame work in combat.
- Star Charts: Nexerelin autonomous colonies with a working Wormhole Gateway can now open wormholes.

Version 0.9.8 (2026-10-22)

Save compatible.

- Coalition Flight Doctrine now mixes drone wings with crewed wings of the same role.
- Coalition Flight Doctrine now gives every wing on the ship the engagement range of its longest-ranged wing, so borrowed fighters no longer hold back at a shorter wing's range.

Version 0.9.7 (2026-10-22)

Save compatible.

- Coalition Flight Doctrine no longer crashes combat when it copies a fighter wing whose hull mods expect the wing to have a carrier, such as VIC's wings.

Version 0.9.6 (2026-10-22)

Save compatible.

- Fixed running a refit simulation deleting fighter wings from bays added by skill tree nodes, such as Converted Hangar. This affected every ship in the fleet with node-added bays, not just the simulated one. Wings already lost are not restored.
- Ships with node-added fighter bays now launch their wings in simulations.

Version 0.9.5 (2026-10-22)

Save compatible.

- New LunaLib setting for the player level at which Hull Upgrades and hull items start dropping (default 15).
- New LunaLib setting for the player level at which unique Subroutines start dropping (default 15).
- New LunaLib switch to turn Star Charts off. While it's off, Star Charts and Ciphers stop dropping, the Wormhole Gateway can't be built or used, and the Crafting window hides its Star Charts mode.
- A Star Chart run that's already open plays out as normal when the switch is turned off. Charts you hold stay in storage and work again when you turn the switch back on.

Version 0.9.4 (2026-10-22)

Save compatible.

Wormhole anchors drop far less often from small fleets.
Won battles now have a 10% chance per 100 enemy deployment points defeated to drop an anchor of that faction, capped at 50% per battle. Before, every won fight had a flat 50% chance, so even a single pirate frigate could drop one.
Wormhole anchors now sell for 1% of their buying price instead of 5%.

Version 0.9.3 (2026-10-22)

Star Charts now drop much more often outside chart systems.
Won battles have a 20% chance per 100 enemy deployment points defeated, scaled by battle difficulty, with no minimum battle size. Bigger battles can drop several charts.
A colony's first tech mining find always gives a Star Chart, and each later month has a 20% chance.

Version 0.9.2 (2026-10-21)

Fix button covering credits.

Version 0.9.1 (2026-10-21)

Diminishing returns
- Skill tree and hull item bonuses to armor, hull, flux capacity, flux dissipation, top speed and weapon range now only partly count past a threshold. This applies to your ships and NPC ships alike.
- By default, half of any bonus past the threshold still counts. Thresholds are 50% of the hull's base value for armor, hull and flux, and 30% for top speed and weapon range. Flat bonuses count as the percent they add.
- Weapon range is measured separately for each weapon type, so stacking beam range doesn't cut your ballistic range.
- Every value can be changed under Diminishing Returns in the mod's LunaLib settings. Set the efficiency to 100 to turn it off.
- Ship tooltips now list which bonuses were reduced.

NPC builds
- NPC skill trees now follow their faction's style: Hegemony ships favour armour and ballistics, Tri-Tachyon flux and energy weapons, Pathers d-mods and speed, pirates speed and missiles, and so on.
- A ship's system also steers its build: a Damper hull leans into armour, Burn Drive into speed, carriers into fighters.
- Lightly armoured hulls rarely pick armour nodes.
- Factions from Random Assortment of Things, Nightcross Armory and LOST_SECTOR have their own styles too.

Loot alerts
- Drops now play Path of Exile loot filter sounds as they're revealed:
  - Rare items and regular nanoswarms share one sound.
  - Uniques and Tuning, Immutable and Replicator nanoswarms have their own.
  - Hull upgrades and Star Charts each get a distinct sound.
- A stack plays one sound per item. Skipping the reveal plays the remaining sounds in quick succession.
- The loot alert sounds are from Path of Exile and are copyright Grinding Gear Games.

Version 0.9.0 (2026-10-21)

- Added Star Charts. You craft them into wormholes that open temporary star systems full of hostile fleets, objectives and loot. Each chart has a tier, rolled modifiers, an inhabiting faction and its own fleet size and quality scaling.
- Added the Wormhole Gateway colony structure, which opens Star Charts.
- Star Chart loot is rolled per defeated fleet across four site categories, with warden spoils, drop type bonuses and one capped colony item roll per run.
- Added hull items, which slot into ship sections on a new Hull Items outfit screen. They have implicits plus prefix and suffix modifiers rolled from pools tied to each item type.
- Crafting materials are now animated nanoswarms, with several new ones. Corruption, mirroring and inhibitors work on both hull items and Star Charts.
- The modification bench is now its own Crafting window with new pixel art. You can open it from a new button on the inventory screen.
- Reworked subroutines. The old subroutines are gone and have been replaced by wormhole anchors, Doctrine Archives, the Contraband Modspec Cache and unique subroutines.
- Doctrine Archives rewrite a faction's nodes into that faction's doctrine. Tri-Tachyon, Luddic and Remnant archives come with new notables and icons.
- Added Random Assortment of Things areas: ExoTech, reached through a roaming Exoship with escorts, and the Abyss, unlocked by defeating the Singularity. RAT is now required for these areas.
- Added Nightcross and Stargazer areas, gated behind Nightcross progress.
- Added the Threat volume with fragment swarm nodes, the Kanta's Den Scrapdogs crew, and new faction notables and keystones such as Coalition Flight Doctrine, Phase-Entangled Wings and Martyr's Payload.
- Faction nodes across the tree have new names, descriptions and icons. Locked volumes stay hidden on the map until you discover them.
- Reworked the skill tree layout around evenly spaced highway rings, with wheels and keystones moved out onto them. The tree also zooms out further.
- Capital ships now cost 5 OP per node by default, and the other hull sizes now cost the same.
- Added template mode and a per-ship auto-allocate toggle. Each ship also remembers its tree camera for the session.
- NPC skill trees are now sized from your fleet's tree power and capped by faction category. Bounty and Star Chart fleets have their own level ranges.
- NPC ships can now carry faction wormhole anchors, and battles can drop hull items.
- Tooltips now use Path of Exile style wording. Added codex entries (F2) showing exact roll odds for hull items and subroutines.
- Added GraphicsLib combat effects (optional), more LunaLib settings, including a switch to turn Hull Upgrades off, and new console commands for testing and resetting ships.
- Saves from 0.8.0 lose their old subroutines when updated. Start a new game if you want a clean experience.

Version 0.8.0 (2026-10-11)

Hull Upgrades
- New Hull Upgrade items, one for each hull size. They drop from salvage, Tech Mining and battles once you reach character level 15.
- To install one, open a ship's skill tree, click the ship card to zoom in on the ship, and use the Hull Upgrades panel. Each upgrade is used up and gives the ship a point, up to 4 per ship.
- Spend points to unlock socket types around the ship: Bridge, Crew Quarters, Engine Room, Reactor, Armor Plating, Weapon Mount, Shield Generator, Phase Coil and Flight Deck. Shield Generator, Phase Coil and Flight Deck need a ship with shields, a phase cloak or fighter bays. Locking a socket again refunds its point.
- Each socket type has its own socketables, with their own modifiers and names. Unique specialists such as Fullerene Spool Integration and Vambrace Plating moved into the matching socket types.
- Skill tree sockets are now Subroutine Sockets and only take subroutines. Any other item socketed in one returns to Socket Storage when you load your save.
- From level 15, half of NPC flagships have 2 to 4 unlocked sockets. Destroying one has a 10% chance to drop a Hull Upgrade.

Balance
- Subroutine values are down about 15%. Socketables for the new socket types are at least 20% stronger than the matching subroutine modifiers.
- Disassembling a socketable now gives 3 parts for common and 5 for rare.

Socket Storage
- New filter chips for each socket type.
- Ctrl-clicking a Subroutine Socket now shows only subroutines.

New LunaLib settings
- Keep Socketable Parts and kernels in Socket Storage, where they take no cargo space (off by default).
- Average Modifier Rolls: new socketables roll every modifier at the middle of its range (off by default).
- Skill Tree Sounds: turn off every skill tree sound.

Fixes
- Energy chain and ballistic pierce drones now fire a single pellet from shotgun weapons instead of the whole salvo.
- Lion's Gaze beam splits no longer target fighters.
- When a hull mod that can't be removed strips a node's hull mod, as some Safety Overrides combinations do, that node is now refused on that ship. On your own ships it is removed and refunded.

Version 0.7.2 (2026-10-07)

- New subroutine rolls: kinetic, high-explosive and fragmentation damage taken; flat armor, hull and flux that scale with hull size; damage to each hull size.
- NPC skill tree bonuses now scale up to 3x with your fleet's average level once you reach character level 15. This is configurable in LunaLib.
- Your fleet now flies around the core of the skill tree. Click the ship card to follow your ship.
- Armor rebalance: subroutines no longer roll percent armor, Heavy Armor is now +30% and small armor nodes are lower. Damage-taken reductions are capped at 80%.
- Removed the per-d-mod damage roll. It was broken af.
- Fixed Transposition on uniques below their drop level.

Version 0.7.1 (2026-10-07)

Socket Modification workbench

- New Modify button in Socket Storage opens a workbench for crafting and modifying socketables.
- Synthesise new common subroutines from Socketable Parts.
- Three new kernels: Augmentation adds an effect, Recalibration rerolls values, and Transposition swaps a unique for another.

Socketables

- Destroying a socketable is now disassembling it into Socketable Parts.
- Disassembly mode breaks down several socketables at once.
- Parts and kernels drop wherever socketables do, and won battles drop parts
- New fighter-focused Management Domain Subroutine.

Ship levels

- New ships start at your character level instead of 0.
- Lower-level ships earn catch-up XP.

Version 0.7.0 (2026-10-06)

- The skill tree now has Modular Hull Sockets: empty sections in the ship that you allocate like any other node and then fill with a socketable. Ctrl+clicking a socket opens Socket Storage so you can pick what goes in it.
- Socket Storage is a new sidebar that holds every socketable you own. Socketables in your cargo move into it when you open it or install something. You can filter by rarity and grade, search by name, kind or tech level, and destroy items you don't want.
- The common socketables are Domain Subroutines in three grades. Military grade leans towards shields, flux and energy weapons, industrial towards missiles and a mix of flux, armor and shields, and consumer towards armor, speed and ballistics. Their mods are split into prefixes and suffixes.
- A common socketable rolls two mods, one prefix and one suffix. A rare one rolls three or four mods, split as evenly as possible between prefixes and suffixes. Each mod's value is a whole number inside its range, and F1 shows that range in brackets. The rolls and the name are fixed when the item is created.
- Unique socketables are something else entirely. You can find officers, research teams, raiding parties and other Domain relics. Uniques only start dropping once you reach level 15.
- Socketables turn up at salvage sites across the Sector, from derelict probes and survey ships to motherships, research and mining stations, orbital habitats, caches and wrecks. The bigger and more valuable the site, the better your odds, and some sites can hold a unique. Tech Mining can also find socketables.
- NPC flagships from non-player factions can carry socketables in their own sockets, and the odds grow as you level up. If you destroy or disable a flagship without recovering it, everything it carried drops in the loot. If you recover the ship, the socketable will remain in its tree.
- If you are lucky enough to have an NPC fleet spawn with a unique, a message tells you what it carries and, if you can identify the fleet, which fleet it is.
- A full pass fixed effects that didn't do what they said. Fighter armor and engagement range now work, Heavy Ballistics Integration now reduces weapon OP on your own ships, and maneuverability now covers acceleration, deceleration and turning the way vanilla does. Converted Hangar gives the Invictus its second bay, Converted Fighter Bay follows vanilla's built-in wing rule, and shield conversions can no longer be taken on phase ships. Death on Collision ignores asteroids and the ship's own modules. Fighter wings go back to cargo when the bay holding them is removed.
- The skill tree interface is smoother. Socket Storage and the template list unfold with a short hologram-style animation, the stats panel has a Show/Hide Stats button, and buttons fade in and out. Core UI sounds have been added, and textures load during the game's loading screen, so zooming out to the hyperspace map no longer stutters the first time.
- Ships lost in combat now have their skill trees cleaned up. Node refunds only go to ships you still own, and installed socketables can no longer be destroyed by accident.
- There's a fix for a refit screen crash when MagicLib's paintjob button is present. There are new console commands to grant XP to a single ship, every socketable type, or one copy of each unique.

Version 0.6.2 (2026-10-04)

exiledsectorgrantshipxp <ship name> [amount]

Version 0.6.1 (2026-10-04)

Added a LunaLib setting to turn off the refit Skill Tree button and use the old Additional Options entry instead.

Version 0.6.0 (2026-10-04)

New features

- Added a hyperspace map. If you keep scrolling out past the minimum zoom, the view glides out to a map of every region's main star.
- Added smart respec. Ctrl+Shift+click an allocated node to remove it and every node that depends on it, one at a time at auto-allocate's pace, farthest first, with the clicked node last. Doing this on the starting point clears the tree and returns you to the starting point choice. A click or Escape cancels a respec in progress. It does nothing if any node it would remove has its own removal condition.
- The starting root can now be chosen again. While it is the only allocated node, click it to undo the choice.
- Added Lost Sector themed areas to the skill tree (with permission). These new areas are optional, with direct ports of some Kesteven hullmods and some thematic designs of my own.
  - Auto shows it only when Lost Sector is installed, and On and Off in Lunalib override that.
  - Switching an area off removes its nodes from every ship and refunds their OP, banked allocations and item costs. The change applies on the next save load.
- The refit screen has a new Skill Tree button (hotkey K) one slot below Build In. With Ship Mastery System installed, it sits directly under the Mastery button. This replaces the old button to open the skill tree.
- The Exiled Sector Skill Tree hull mod is now visible in the refit screen.
  - Hovering it lists an aggregate of every bonus from the ship's allocated nodes, up to 25 lines plus a count of the rest.
  - Clicking its icon opens the skill tree.
- Nodes that copy a vanilla hull mod now place the real hull mod on the ship as a phantom.
  - The phantom is permanent, costs 0 OP and does nothing by itself, but other mods that check for that hull mod see it.
  - High Resolution Sensors and Phase Field are the exceptions.
  - Phantoms are hidden from the refit screen's installed hull mod lists and from ships' Codex related entries, and their tooltip names the node that provides them. They still appear as hullmods in some areas.
- Multipliers from the skill tree ("% more / % less") now add together instead of compounding.
  - For example, 2% + 2% more is now 4% more, and 15% more plus 30% less is 15% less. The total never goes past 100% less.
  - Temporary nodes still apply their own multiplier that can compound.
  - The X panel summary adds them the same way and hides multipliers that cancel out.
- Added drastically improved NPC fleet generation logic, introducing themed randomness to all NPC fleets.
- Node tooltips now show only the description, effects and temporary duration.
  - Press F1 in the skill tree to show or hide the rest: mutual exclusivity, hull requirements, hull sizes, item cost, deallocation warnings and the free-node note.

Compatibility

- Lost Sector (tested with 0.6.2d) is optional.
  - With it installed, the Kesteven and Frozen Heart areas appear, controlled by the Optional Areas setting.
  - Kesteven nodes place Lost Sector's own hull mods as phantoms.
  - On hulls with Augmented Systems, these nodes give the same extra bonuses as Lost Sector's hull mods. Volatile Flux Injector's high-flux penalties are halved, and Inertial Supercharger also raises projectile speed by its damage bonus.
- Second-in-Command changes:
  - It now sees the real Shield Shunt and Safety Overrides hull mods through their phantoms, so its own Redistribution and Enhanced Overrides bonuses apply.
  - The tree's "counts as" stand-in lines are gone.
  - It also sees Militarized Subsystems as installed.
- MagicLib: when another hull mod tries to strip one of a node's phantom hull mods through MagicLib, that hull mod is removed instead.
- Ship Mastery System and other mods that check for Safety Overrides now see it on ships with the node.
- The skill tree hull mod now applies after every other hull mod, including D-mods and Second-in-Command's controller, so crew-based effects see the final values.
- Split-beam and refraction drones now copy marker hull mods from the firing ship.
  - This makes ET-IX's Dawnstar and Daythorn beams, and the misfire checks of ET-IX and Emergent Threats beams, work on drones.
  - The list is in `data/config/exiledSector/drone_marker_hullmods.csv`, which merges across mods.
- The beam split and refraction blocklists were re-checked against the new drones.
  - The Repulser, the energy ball launcher and the Supernova now refract normally, so the refraction blocklist is empty.
  - Devastator, Whiplash, Limited Ammo, SBE, Fermion Decoupler, Electrolaser Pulse and Destiny Spear beams now split normally.
  - Six beam effects stay blocked.
- At startup, `starsector.log` gets a self-check line for Lost Sector, Second-in-Command and MagicLib. It says whether each mod is absent, at the tested version, at an untested version, or missing something Exiled Sector relies on.
- The mod no longer ships a copy of vanilla's Orbitron 20 bold font, which broke campaign UI text alongside font or localisation mods.

Bug fixes

- Fixed Refracting Projectiles crashing combat on some modded projectiles. Refracted shots also no longer appear on the shield they just hit, or break on special projectiles.
- Fixed Lion's Gaze split-beam drones staying in battle forever after the firing ship retreated or its wreck was removed.
- Fixed a crash on loading a save, caused by the tree changing hull mods during the game's OP-cost calculation.
- Fixed Fighter Replacement nodes speeding up fighter replacement rate decay instead of slowing it.
- Fixed Phase Anchor's emergency dive trying to trigger on ships without a phase cloak.
- Fixed XP not being awarded for auto-resolved pursuits.
- Fixed captured NPC ships losing their skill tree when another fight followed straight away.
- Fixed two one-way links in the tree. They now unlock from either end.
- Choice nodes whose chosen option no longer exists, or is no longer offered, are now removed and refunded on load. A skill type that fails to load no longer changes saves.
- Choice nodes are now checked against the restrictions of both the node and the chosen option, everywhere.
- Nodes removed from the tree, or from a switched-off area, now also refund their item cost.
- Tooltip tables now use the current root's accent colour instead of the colour they were first drawn with.
- Raised the limit on ships that can hold paid skill tree nodes at the same time from 1,000 to 10,000.

Version 0.5.0 (2026-10-01)

Features

- You can now save a ship's skill tree as a named template and load it onto any other ship with the same starting node. A loaded template shows its path as green connectors, and the Auto-allocate button fills it in for you in a few seconds, skipping any nodes that are blocked or cost items.
- Ships now earn more XP from harder fights, using the same difficulty rating vanilla shows before combat. It only ever adds XP, the post-battle report tells you how much, and you can adjust its strength and cap in LunaLib.
- Improved allocation animations
- If a future update removes nodes from the tree, your ships get back the OP and free allocations they spent on them. If a ship's starting root is removed, its tree is reset so you can pick a new one, and it keeps its level, XP and banked allocations. Hopefully this makes skill tree iterations not break your saves.

Bug fixes

- Nodes could end up costing no OP. The hidden hull mods that reserve OP for skill nodes leaked until they ran out, and after that new ships reserved nothing.
- A giant stretched ship hull could sometimes appear across the skill tree (the HOUND bug).
- Skills that add OP to every ship in the fleet only counted toward the flagship's skill tree budget. They now count for every ship.
- Nodes allocated on a ship you had just bought could give no bonuses and reserve no OP. Not 100% sure this is fixed yet.
- Pressing Escape in the search box closed the whole panel; now it just clears the search.

Version 0.4.2 (2026-09-30)

- attempt to fix skill tree nodes that could be allocated without costing OP. Add logging.
- Ship OP now counts fleet-wide skills that change ordnance points, including those from other mods, matching what the refit screen shows.
- Fixed a giant stretched ship hull sometimes being drawn across the skill tree (the HOUND bug). Also, the battle difficulty XP bonus no longer shows after fights that earned no XP, and the tooltip only mentions it when the bonus is turned on.

Version 0.4.1 (2026-09-30)

Save compatible with 0.4.0.

Fixes
- Ships bought from a market now work with the skill tree straight away. Opening the skill tree on a newly bought ship before leaving the market could leave nodes costing no ordnance points, or granting no bonuses. Nodes allocated on those ships now cost OP and apply their bonuses correctly.
- A broken skill tree data file no longer crashes the game or empties the tree. A bad skill type or node is now logged and skipped, and everything else still loads.

Changes
- Harder battles give more ship XP. Ship XP now gets the same battle difficulty bonus vanilla shows before combat ("Additional XP due to overall battle difficulty"), up to 6×. Easier battles never reduce XP. The post-battle report shows the bonus.
- Two new settings under LunaLib → Exiled Sector → Levelling:
  - XP Bonus from Battle Difficulty: 1 matches vanilla, 0 turns it off.
  - Max XP Multiplier from Battle Difficulty: caps the bonus.

Version 0.4.0 (2026-09-30)

New features
- Some nodes are now limited to certain hull sizes, like their vanilla hull mods.
- New split notables for things like Expanded Magazines.
- Balance changes to several nodes.
- Massive improvements to performance.

Bug fixes
- Fixed nodes allocated right after choosing a starting point cost no OP..
- Missile Autoloader and Neural Interface nodes now work in combat.
- Shared Fate and High Scatter Amp now work as described.
- Shield Shunt can no longer be taken on phase ships or unshielded ships.
- UI and tooltip fixes.

Version 0.3.0 (2026-09-29)

Features
- First draft Simplified Chinese (简体中文) translation of the whole mod. Node search also matches English names and ids, so you can still search while playing in Chinese.
- Other languages can now be added more easily.

Bug fixes
- Fixed a crash to desktop when opening the NPC Scaling tab in the LunaLib settings.
- Fixed the post-battle salvage bonus not dropping after the ship or node providing it was lost, sold or removed.
- Terrifying Presence's enemy accuracy penalty now shows in green, since it helps you.
- Very small numbers no longer display in scientific notation (e.g. 1.0E-4).

Version 0.2.0 (2026-09-28)

New features

- Choose your starting point: the first time you open a ship's skill tree, you pick where it starts: Low Tech, Midline or High Tech. The choice is permanent. The other two starting points can still be reached, but cost OP like any other node.
- NPC fleets now have skill trees: officers' ships, flagships and a share of other ships in every faction's fleets get their own trees, including your own faction's fleets and your allies. They scale with your character level.
- Nine NPC builds, three for each starting point, fitted to each ship. A shieldless hull never gets a shield build, carrier nodes only go on ships with fighter bays, and nodes a ship can't use are skipped.
- NPC ships trade hullmods for skill nodes: a hullmod that has a matching node is removed in favour of that node, and the OP it used buys extra nodes.
- New "NPC Scaling" tab in LunaLib settings
- Inspect NPC skill trees: press X (rebindable) during a fleet encounter, or while hovering over a fleet on the map. You'll see which ships have trees, along with their build, level, key nodes and combined bonuses.
- Skill tree summary in the Codex: press F2 on a ship's tooltip for an "Exiled Sector skill tree" entry with the same summary.
- Recovered NPC ships keep their skill tree as their own. They don't get Reinforced Bulkheads' near-guaranteed recovery, so levelled enemies aren't free loot.
- Zoom out twice as far on the skill tree screen.

Bug fixes

- Fixed a crash when playing alongside Second-in-Command.
- Notable nodes now dim like other nodes when unallocated when filtered out by search and while the tree fades in. They were always drawn at full brightness.
- Notable node rings and wormhole glows now render with the intended glow instead of looking flat.
- The breathing glow on nodes you can allocate is twice as bright, so available nodes are easier to spot.
- The solar corona and hyperspace storm resistance tooltip now correctly reads "X% less combat readiness loss", instead of describing its multiplier as a flat decrease.
- Removed a hullmod blueprint tooltip line meant to point to the matching skill node, which never actually appeared.

Version 0.1.0 (2026-09-28)

The first alpha release of ExiledSector.
