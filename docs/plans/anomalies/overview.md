# Star Chart anomalies

> Open · 22 types are registered. Five encounter proposals remain.

Five anomaly ideas are still proposals. None has a row in [chart_anomalies.csv](../../../data/config/exiledSector/chart_anomalies.csv) or a registered implementation. The proposed names and numbers below are design notes.

| Proposal | What it would change |
|---|---|
| [Minefield](minefield.md) | Add neutral mines to battles inside a marked area. |
| [Fear the Reaper](fear_the_reaper.md) | Refit enemy missile slots with tracking Reapers. |
| [Mirrored Space](mirrored_ranges.md) | Transform the base range of non-missile weapons on both sides. |
| [Scrap Armada](scrap_armada.md) | Add d-mods and bonuses that depend on the actual number fitted. |
| [Fire Ship Hangar](fire_ship_hangar.md) | Use Secrets of the Frontier's tactical expansion to place a capturable hangar that launches explosive Drams. |

## What already ships

The table groups the 22 registered anomalies by how they enter a chart. A mod requirement or region rule can make an individual entry unavailable.

| Source | Anomalies |
|---|---|
| Star or system replacement | Black Hole, Neutron Star, Dense Nebula, Coronal Hypershunt |
| One landmark per qualifying biome pocket | Remnant Nexus, Domain-era Mothership, Abyssal Shipyard, Abyssal Research Complex |
| Officer and territory state | Faction Skirmish, Holdouts |
| Eligible for a roll when opening a chart | Magnetic Storm, Stellar Flares, Spatial Breach, Relay Network, Supply Convoy, Anomalous Debris, Excavation Sites, Storm Front, Derelict Forge, Depot (`listening_post`), Pre-Collapse Facility, Abyssal Storm |

Pre-Collapse Facility needs Vaults of Knowledge. The three Abyssal entries require Random Assortment of Things. The Nexus and Mothership can replenish patrols until destroyed. The five proposals above change existing battles without adding another campaign engagement.

[SectorAnomalies](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/anomaly/sector/SectorAnomalies.java) also supports Excavation Sites, Anomalous Debris and Spatial Breaches outside charts at tier 1. Their separate Star Charts settings default to **off**. Initial placement runs only for a new game. A later load removes disabled content. A collapsed breach can respawn in an eligible, previously unentered system.

## Atlas and opening rules

- [AtlasAnomalies](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/atlas/AtlasAnomalies.java) combines generated, inserted and derived anomalies. The cap is **nine** per system. `excludes` works in both directions, and two star replacements conflict. Spent systems keep their star and per-biome landmarks.
- `AtlasOpening.openedRunNode` starts with the cell's effective anomalies, adds active Atlas Catalyst choices and then asks [OpeningAnomalies](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/atlas/OpeningAnomalies.java) for run-only additions. It skips existing ids and regions with zero weight. A successful roll still has to fit, pass the insertion verdict and leave room under the cap.
- Twelve entries have a base `opening_chance` of 0.08. [Atlas Tree nodes](../atlas_tree_nodes.md) already raise nine of those chances. Faction Skirmish requires an officer conflict and never rolls at opening. Star replacements and per-biome landmarks cannot roll at opening.
- A world's ongoing events can affect future cells through [Atlas records](../atlas.md). Do not persist an opening-only roll as a change to the map.

## Adding an anomaly

Start with [ChartAnomaly and its role interfaces](../../../exiledsector-star-charts/src/main/java/exiledsector/charts/anomaly). Register an implementation in `ChartAnomalies` and a matching row in the CSV. Give multi-class anomalies their own package. Check which stages need to participate.

| Stage | Interface and responsibilities |
|---|---|
| Generation | `StarRule` selects the star or system type. `LayoutShaper` sets a planet minimum or adds terrain. `ContentPlacer` adjusts the plan and generates entities or fleets. |
| Running system | `RunParticipant` provides interactions, battle creation, intel, checks and cleanup. Use the host's `AnomalyRun` for state that also works in the sector. |
| Loot | `LootShaper` supplies fleet and boss loot, site chances, battle quantity and item shaping. Use `holdsPlayerBattle` and `engagementRecorded` for battles inside terrain. |
| Atlas | `AtlasRule` controls eligibility and insertion, the displayed lines and choices, data carried into a run, and completion or closure effects. |

Use `effects` for tuning lines supplied by the anomaly. A separate opening chance line needs a corresponding `ChartModifier` and tree type. Check [tooltip wording](../../tooltip_wording.md) and the [live harness plan](../anomaly_harness_tests.md) before adding a case.

Keep campaign terrain on `BaseTerrain` or `BaseTiledTerrain` where appropriate. Avoid relying on combat nebula tiles that Terrain FX replaces. Preload textures used in combat and test cleanup after both successful and abandoned runs.
