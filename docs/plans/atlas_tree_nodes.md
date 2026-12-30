# Atlas Tree

> Open · All 111 node types are placed. Ten anomaly branches are deferred.

The [Atlas Tree](../../data/skilltrees/atlas_tree.json) contains 320 nodes using all 111 [defined types](../../data/skilltrees/atlas_tree_types.json). The root, travel nodes, officer effects and existing anomaly branches are playable. The tree currently declares no volumes. The remaining design work concerns the ten anomalies below. Each anomaly already appears in the game. Its proposed dedicated nodes are on hold.

## Deferred branches

Numbers here are design suggestions. They do not change the shipped effects.

| Anomaly | Proposed nodes and open choices |
|---|---|
| Black Hole | Increase Atlas chance, add two derelicts or improve their immutable item chance. Locked Wreckage would give two immutable modifiers. Deep Wreckage would add a guard and double the chance. Lost Observatory would replace a wreck with a research station. Event Horizon already belongs to Spatial Breach. |
| Neutron Star | Increase Atlas chance, raise station item quantity by 20% or add a second research station. Keep the cover provided by the current seven-planet minimum. |
| Derelict Forge | Add an opening chance node. Recycled Stock would reduce both ordinary and infused feedstock costs by 20%. Overclocked Forge would grant another use. The forge already offers its programs without a random selection. |
| Pre-Collapse Facility | Add an opening chance node and 20% more databanks. Make the nodes conditional on Vaults of Knowledge. |
| Coronal Hypershunt | Increase its Atlas chance while retaining the minimum distance from the Gateway. Decide whether a guard or reward change would justify a larger branch. |
| Remnant Nexus | Increase the Remnant Expanse weight and station hull item quantity. Surge Cores would add one overcharged modifier and speed up fleet rebuilding by 50%. |
| Domain-era Mothership | Increase the Derelict Graveyard weight. No additional reward node has been chosen. |
| Abyssal Shipyard | Increase the Abyssal Rift weight. Share this node with the Research Complex if both branches go ahead. |
| Abyssal Storm | Increase the opening chance and add 10 percentage points to its existing 30% item quantity bonus. |
| Abyssal Research Complex | Increase the Abyssal Rift weight, reduce Abyssal Infusion's Nanite Feedstock cost by 20% or let the complex infuse one more item. |

The last three require Random Assortment of Things. Plan how a disabled mod affects visibility and existing allocations before adding those nodes.

## Choosing the right chance

- **Run opening.** [OpeningAnomalies](../../exiledsector-star-charts/src/main/java/exiledsector/charts/atlas/OpeningAnomalies.java) rolls only entries with a positive `opening_chance`. The existing nine opening chance types add eight percentage points per allocation to an 8% base. The system cap, conflict checks, region exclusions and insertion verdict still apply.
- **Atlas generation.** Black Hole, Neutron Star and Coronal Hypershunt replace the star. Use the existing `dense_nebula_atlas_chance` pattern for these. Its 8% increase scales the [Atlas roll](../../data/config/exiledSector/atlas_anomaly_chances.csv), including growth and cap. It does not add eight percentage points.
- **Biome generation.** The four landmarks with a `biomes` entry in [chart_anomalies.csv](../../data/config/exiledSector/chart_anomalies.csv) occupy a system in each qualifying pocket. A proposed biome chance node would change the [region weight](../../data/config/exiledSector/atlas_regions.csv) for future generation. Avoid creating another copy in a pocket that already has the landmark.

## Decisions before placement

1. Choose which branches to pursue and whether the storm branches or biome landmarks should share a volume. Account for the current routes from the Gateway and the point caps.
2. Check the existing [chart modifiers](../../exiledsector-star-charts/src/main/java/exiledsector/charts/effect/ChartModifier.java) before adding ids. For example, `CHART_FORGE_RUNS` and `CHART_FORGE_COST_PERCENT` already exist. Keep tree-only effects out of the ordinary chart roll pool.
3. Place any accepted types in the editor's Atlas Tree page. Check reachability and connections, then exercise opening, rewards and persistence with the [anomaly harness plan](anomaly_harness_tests.md).
4. Follow [tooltip wording](../tooltip_wording.md). Use `atlasTree.line.<EFFECT_ID>` for wording specific to the tree. Make the scope clear, especially the distinction between an Atlas roll and an effect in an opened chart.
