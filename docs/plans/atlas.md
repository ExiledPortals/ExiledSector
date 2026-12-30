# Outer Reaches

> Open · Three Bastions award fragments. Design the final encounter and possible world events.

The Atlas is playable. The two unfinished parts of the original plan are the encounter after the Bastions and additional ways for events in the world to add anomalies to the map.

## The three Bastions

The [special sites table](../../data/config/exiledSector/atlas_specials.csv) places three Bastions at fixed bearings 25 cells from the Gateway. Each requires a chart of at least tier 15. `AtlasProgress.opened` spends the attempt when the run opens. Completing the objective earns one key fragment through `AtlasSpecial.Kind.onCompleted`. `AtlasState` stores the count, but collecting all three currently unlocks no encounter.

The original proposal puts the final encounter at the Gateway. Before implementing it, decide what happens to a save that has already spent a Bastion attempt without winning. Under the current rules, that player cannot earn three fragments. Decide whether the encounter can be retried, when to spend fragments, and what the victory grants.

- [ ] Define access from the Gateway and from the colony-free Atlas, including how players see progress and failure.
- [ ] Specify the encounter, its entry costs, reward and return path.
- [ ] Check saves with zero to three fragments, a failed Bastion, a reload at entry and a failed encounter. An interrupted entry must not double-charge or grant the reward twice.

## World events and anomalies

The [anomaly registry](../../data/config/exiledSector/chart_anomalies.csv) and [opening rules](anomalies/overview.md) already support generation, catalysts and run-only rolls. Relay Network chains move across cells. Officer conflicts create Faction Skirmishes, and Holdouts depend on territory. These features are live. The open design question is whether a spreading Spatial Breach, a travelling Supply Convoy or another event should also change neighbouring systems.

- [ ] Choose a source, destination rule, lifetime and player warning. Decide whether the source can reach cells in fog or cells the player cannot yet reach.
- [ ] Use `AtlasAnomalies.canInsert` and the existing record operations. Keep a moving event's record id and check the destination before moving it. The current run must keep the anomalies it opened with.
- [ ] Verify the map, tooltip and opening agree after movement, a save and reload, and success or failure at the destination. Include conflicts, a full system and a missing optional mod.

## Implementation references

- [Atlas state and generation](../../exiledsector-star-charts/src/main/java/exiledsector/charts/atlas) keep the cell seed separate from the chart seed. Changing a world event should not reroll the map. `AtlasAnomalies.effective` combines generated, recorded and derived anomalies. `AtlasOpening.openedRunNode` then adds catalysts and the chart's opening rolls.
- `AtlasProgress` awards one Atlas point on first completion. [Tier caps](../../data/config/exiledSector/star_chart_tiers.csv) hold excess points until progression releases them. [Remaining Atlas Tree ideas](atlas_tree_nodes.md) concern additional branches.
- [Anomaly harness coverage](anomaly_harness_tests.md) tracks what can currently be exercised in the game. Free chart injection cannot verify persistent changes to an Atlas cell.
