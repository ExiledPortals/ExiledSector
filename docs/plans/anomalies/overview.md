# Anomalies: overview

An anomaly is anything a star chart system holds beyond its ordinary layout, fleets and POIs: a black hole, a magnetic storm, a Spatial Breach, a supply convoy. Anomalies merged the earlier chart expansions (events and mechanics on top of the fleets and POIs, like league content in Path of Exile maps) and phenomena (gameplay-changing terrain) into one concept (decided 2026-10-26). Each anomaly with its own design has a plan in this folder:

| Anomaly | Plan | Fights it adds |
|---|---|---|
| Relay Network (built) | `../completed/anomalies/relay_network.md` | none, escalates the systems it leads to |
| Excavation Sites (built) | `../completed/anomalies/excavation_sites.md` | one optional per open shaft, frigates and destroyers only; collapsed shafts are a marine raid |
| Faction Skirmish (built) | `../completed/anomalies/faction_skirmish_rework.md` | two officers' flagship fleets, both hostile |
| Listening Post (built) | `../completed/anomalies/listening_post.md` | zero if you get in unseen, one if the alarm goes up |
| Derelict Forge (built) | `../completed/anomalies/derelict_forge.md` | one, a Guardian and its drones guarding the forge |
| Storm Front (built) | `../completed/anomalies/storm_front.md` | none, changes the fights the chart already has |
| Spatial Breach (built) | `../completed/anomalies/spatial_breach.md` | none |
| Supply Convoy (built) | `../completed/anomalies/supply_convoy.md` | zero or one, sized by where you strike; a raid if it delivers |
| Anomalous Debris (built) | `../completed/anomalies/anomalous_debris.md` | optional, one per dormant fleet |
| Remnant Nexus and Domain-era Mothership (built) | `../completed/anomalies/biome_stations.md` | the station, plus the few fleets it keeps launching until it dies |
| Coronal Hypershunt (built) | `../completed/anomalies/coronal_hypershunt.md` | one, the Omega fleet guarding the hypershunt |
| Minefield | `minefield.md` | none, mines strewn across the fights the chart already has |
| Fear the Reaper | `fear_the_reaper.md` | none, refits the chart's fleets with tracking Reapers |
| Mirrored Space | `mirrored_ranges.md` | none, mirrors weapon ranges in the fights the chart already has |
| Scrap Armada | `scrap_armada.md` | none, gives the chart's fleets 5 d-mods and derelict crews |
| Sleeper Habitat (built) | `../completed/anomalies/sleeper_habitat.md` | none, the player wakes one of three sleeper officers |
| Fire Ship Hangar (needs Secrets of the Frontier) | `fire_ship_hangar.md` | none, adds a capturable objective launching Dram fire ships to the fights the chart already has |
| Abyssal Shipyard, Research Complex and Storm (built, Abyssal Rift only) | `../completed/anomalies/abyssal_rift.md` | one each for the Shipyard and the Research Complex, their guards; none for the Storm |

Black Hole, Neutron Star, Dense Nebula, Magnetic Storm and Stellar Flares are built and described in `../completed/atlas.md` (Regions, layouts and anomalies). An anomaly can roll on its own `atlas_anomaly_chances.csv` row instead of the shared anomaly chance. The Remnant Nexus and Domain-era Mothership never roll: a `biomes` column places each in exactly one system of every pocket of its biome (`../completed/anomalies/biome_stations.md`), and they are the one exception to "no anomaly spawns waves", kept to two or three fleets at a time.

## Fights

Combat readiness makes back-to-back fleet battles miserable, so each anomaly keeps its own fights small: it adds pressure through the campaign layer (days, fuel, supplies, sensor profile, terrain, decisions), replaces a fight, or raises the stakes of a fight the chart already has. No anomaly spawns waves. A system can hold any number of anomalies, and fleets an anomaly adds may go past the chart's fleet limit, so stacking anomalies is how a system gets harder.

## How an anomaly plugs in

Each anomaly is one class behind `ChartAnomaly` (package `exiledsector.charts.anomaly`, with the `ChartAnomalies` registry; an anomaly with several classes gets a subpackage, such as `anomaly.breach` and `anomaly.skirmish`) and one row in `data/config/exiledSector/chart_anomalies.csv` (`id,weight,min_tier,max_tier,requires_mod,icon,insertable,excludes,effects,biomes,opening_chance,note`). An anomaly implements only the role interfaces it needs (`StarRule`, `LayoutShaper`, `ContentPlacer`, `RunParticipant`, `LootShaper`, `AtlasRule`), and `ChartAnomalies.with` hands out each role's anomalies in registry order. Generation runs in three stages:

1. Star: `primaryStar()` or `systemType()` replaces the star or the system type before layout (Black Hole, Neutron Star, Dense Nebula). These are locked to the atlas cell and can never be inserted.
2. Shape: `shape(AnomalyLayoutSite)` adds terrain right after layout (Magnetic Storm, Stellar Flares).
3. Content: `adjustPlan` may change the content plan first and `forcesStationBoss` asks for a station boss (Faction Skirmish); `generate(AnomalyContentSite)` places entities and fleets after the sites and fleets (Spatial Breach, the Black Hole's derelicts, the Neutron Star's research station). `AnomalyContentSite.addSite` places a `chart_poi.csv` site on a clear orbit with chart loot. Run state lives in `ChartRunState`, and `ChartRunCloser` removes it with the run tag, so the chart leaves no save trace.

Run hooks let an anomaly join the shared run code without that code naming it: `dialogFor` and `battleFor` (asked in registry order by `ChartCampaignPlugin`, so an earlier anomaly claims a shared target first), `checkRun` on the run's one-second timer, `fleetGone`, `clearFrom` when the chart's effects leave a fleet, and `loadData`, `loadItems` and `preloadTextures` at game load. Loot hooks: `fleetItems` replaces a chart fleet's item roll, `extraFleetLoot` adds to it, `holdsBackBossUnique` withholds the guaranteed boss unique, `holdsPlayerBattle` with `battleLootMult` and `touchBattleLoot` change the loot of a battle fought inside the anomaly, and `siteChances` scales a salvage site's item chances.

Atlas hooks have defaults: `atlasWeight` leans the node roll from the node's traits, and `fitsAt` says whether the anomaly can exist at a node at all. `atlasLines`, `confirmLines` and `entryChoices` add the anomaly's own tooltip lines, confirm lines and entry choices; `joinRunNode` stores what the run needs on the `AtlasRunNode` (its per-anomaly data map holds the Faction Skirmish fight and both officers), and `runCompleted` and `runClosed` act on the atlas when the run ends (the skirmish settling its fight, the relay chain moving on). `runFactionIds` lists run-only factions the anomaly dresses through `RunFactionDress`. Rewards go through the loot framework (`ChartLoot`, `ChartRewards`) so chart loot modifiers apply to them.

`effects` lists chart lines the anomaly adds to the run, such as a loot quantity bonus.

`excludes` lists anomalies that must never share a system with this one, for pairs that would interact badly. It works in both directions, and two star anomalies always exclude each other. Wherever two conflicting anomalies meet, the one already there wins: the node's own roll before inserted ones, and within one roll the lowest hash.

Every anomaly follows the Foiler mods compatibility rules in `../completed/atlas.md`: no combat nebula tiles, custom terrain on `BaseTerrain`, textures preloaded.

A run's anomalies are its atlas system's (rolled by the cell or inserted) plus the ones its chart rolls as it opens (decided 2026-11-10, `OpeningAnomalies`). Each anomaly with an `opening_chance` (0.08 for every common anomaly; none for star anomalies, the Coronal Hypershunt or the anomalies placed per biome) rolls it once per opening, from the chart's seed, within the system's cap, conflicts, biome weights and `insertVerdict`. A rolled anomaly joins only that run, never the atlas, and the player sees it only once inside; a rolled Faction Skirmish has the player stay out. Atlas Tree nodes are to raise these chances (`../completed/atlas_skill_tree.md`). The old `CHART_<ANOMALY>_CHANCE` lines in the unbuilt plans stay dropped. An anomaly's own tuning lines are chart effects, carried by an atlas source (an anomaly's `effects` column, an atlas node's effects or the Atlas Tree), and follow `docs/tooltip_wording.md`.

Players can insert anomalies into atlas systems (`../completed/atlas.md`, Anomalies) with Atlas Catalysts (`../completed/anomalies/atlas_catalysts.md`).

Excavation Sites, Anomalous Debris and the Spatial Breach also generate in the normal sector on a new game, always at tier 1, as a taste of Star Charts (built, `../completed/anomalies/sector_anomalies.md`).

## Build order

The atlas comes first. These steps sit inside `../completed/atlas.md`'s build order (its steps 2, 3c, 12 and 16).

1. [x] Anomaly framework: `ChartAnomaly`, `chart_anomalies.csv`, the per-node roll, run requests, tooltip line, run state and cleanup, with one test anomaly that places nothing (`ChartAnomaliesTest.PlacesNothing`), plus inserted anomalies (`../completed/atlas.md` step 17). The icon column feeds the atlas marker icons (`AtlasMapCanvas`); the unused intel column was removed.
2. [~] Anomalies one at a time, each to its own plan's build order. Built: Faction Skirmish, Relay Network, Supply Convoy, Anomalous Debris, Excavation Sites, Storm Front, Derelict Forge, Listening Post, the Remnant Nexus and Domain-era Mothership, and the Coronal Hypershunt.
