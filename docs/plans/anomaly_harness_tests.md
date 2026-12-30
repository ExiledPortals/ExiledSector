# Live anomaly harness

> Open · A four-anomaly example ships. Build a grouped suite covering outcomes and Atlas changes.

The harness supports grouped cases, teardown, filters and seeded chart openings with injected Atlas Tree effects. The [example recording](../../tools/harness/examples/record-anomalies.json) uses four anomalies. The repository has no grouped anomaly suite yet. Most state checks, campaign battles and Atlas aftermath checks remain to be built.

The goal is to exercise the [22 registered anomalies](anomalies/overview.md) in a running game. Group cases by anomaly, reuse setup and combine numerical checks for the same run. Reserve separate cases for choices that change the outcome, such as waking the guards or completing a raid.

## What works now

| Capability | Current behaviour |
|---|---|
| Suites | [HarnessSuite](../../exiledsector-mod/src/main/java/exiledsector/harness/HarnessSuite.java) reads `groups`, per-group `setup` and `requiresMods`, and cases with ids, tags, steps and optional seeds. Missing mods skip their group. Each case has its own log cursor and ends with `expectNoErrors` on the normal path. |
| Isolation | [HarnessBaseline](../../exiledsector-mod/src/main/java/exiledsector/harness/HarnessBaseline.java) captures fleet location, transponder, members, variants, hull integrity, CR, cargo, ship records, Atlas state, item stores and a chart census. It does not snapshot the entire sector or rewind time. |
| Teardown | [SuiteSteps](../../exiledsector-mod/src/main/java/exiledsector/harness/SuiteSteps.java) leaves combat, dismisses dialogs, closes a live run, restores the baseline, resets first-failure logging and checks for a live run or census differences. A case failure jumps to teardown. A failed teardown stops the session. |
| Running a subset | [run-harness.ps1](../../tools/harness/run-harness.ps1) supports `-Group`, `-Case group/case`, `-Tag` and `-StartAfter`. It reports passes, failures and skips from `results.json`, and can resume after a teardown abort up to `-MaxRelaunches`. Each launch has its own results folder. |
| Forced runs | [OpenChartStep](../../exiledsector-mod/src/main/java/exiledsector/harness/OpenChartStep.java) accepts `seed`, `tier`, `anomalies`, `region`, `layout`, `anomalyData` and `atlasNodes`. It checks region, layout and node ids, then fails if any requested anomaly is missing on entry. Without an explicit seed, a suite case uses its seed, normally derived from its full id. |
| Campaign setup | [HarnessScenario](../../exiledsector-mod/src/main/java/exiledsector/harness/HarnessScenario.java) exposes `moveFleet`, `visitNearest`, `surveyPlanets`, `transponder`, `setMemory`, cargo and ship setup, `openRuleDialog` and `closeDialog`. `passDays` suppresses encounters while time advances. |
| Atlas and combat tools | The harness can grow and display the Atlas, advance officer turns, dress officers, drive simulator battles and record stats or damage. `defeatChartBoss` despawns bosses as destroyed by battle. That exercises objective completion but skips the real battle, combat plugins and loot flow. |

See the [harness guide](../../tools/harness/README.md) for the suite format and launch options. [record-anomalies.json](../../tools/harness/examples/record-anomalies.json) opens Spatial Breach, Supply Convoy, Excavation Sites and Depot in sequence. It demonstrates `heavy_breach_1`, `twin_shafts_1` and `needle_bores_1`. These are placed node ids from [atlas_tree.json](../../data/skilltrees/atlas_tree.json), distinct from type ids. The recording checks entry and logged errors but does not assert all the mechanics below.

## What to build next

1. **Add the first suite.** Convert the four recorded examples into independent cases with assertions and deterministic seeds. Add a forced opening for every other eligible anomaly. Use `requiresMods` for `aotd_vok` and `assortment_of_things`. Check behaviour in a full session and with individual cases selected.
2. **Inspect run state.** Add checks for staged anomaly state, the effective `ChartRunEffects.contextOf(run)`, entities and fleets by tag or memory, and before/after cargo including item flags and modifiers. Record observed values in the case result. Add precise setup for abilities, moving terrain and encounters during time skips.
3. **Drive interactions.** Read the current dialog after each selection because plugins can change. Identify options by data or visible text and record disabled reasons. Add support for loot screens, marine raids, recovery and closing encounters. Existing mouse and keyboard steps are useful for recordings but fragile for assertions.
4. **Fight campaign battles.** Use auto-resolution where the campaign outcome alone matters. For arena effects, add encounter selection, deployment, forced victory or loss, and a return to the campaign through pursuit, recovery and loot. Check engagement and objective callbacks separately. A simulator or fleet despawn cannot establish these results.
5. **Open a real Atlas cell.** `openChart` already forwards `AtlasTree.chartLinesOf` through `ChartRunActions.openBesidePlayer`. This bypasses real allocation and the persistent cell. Add explicit setup for a reachable cell, a chart in the store, allocated nodes, catalysts and officer state, then open through `openFromAtlas`. Check actual opening rolls and the Atlas after leaving. Use multiple runs for onward chains.
6. **Measure random effects.** For officer turns and variable loot, compare outcomes across fixed seed sets. Keep generation assertions deterministic where possible. Use ranges or presence checks for unseeded combat timing and loot. Extend baseline restoration if a case modifies relations, intel or memory outside the captured state.

## Proposed coverage by anomaly

These are acceptance checks to implement. Pair anomalies deliberately for cross-effects. A forced run alone does not establish that the Atlas would permit that combination.

| Group | Checks |
|---|---|
| Excavation Sites | Survey and clear an open shaft in a cavern battle, raid a collapsed shaft, then verify Twin Shafts clears each independently. Check Deeper Bores, ship size limits, Pitch Black, corruption with Anomalous Debris and Settling Dust inhibitor bonuses. |
| Dense Nebula | Win successive battles, check the Settling Dust cap, boss chart bonus, Dust Trails quantity and Long Settling fleet growth. Check Ionized Dust in Magnetic Storm and Storm Front without a nebula. |
| Supply Convoy | Follow delivery and raid the cache. Compare attacking, interdiction and Open Season. Check escorts arriving at excavation sites, the stellar route and CR loss, officer feedstock and pods in a breach. |
| Holdouts | Set up a region with a foreign officer in control. Verify patrols, hostility, restraint and intel. Compare a forced run with the actual Atlas condition. |
| Relay Network | Wake the buoy, relay and sensor array, choose rewards and check boss scars and drops. Test incomplete chains, onward stages, forked destinations, Extra Relay, Shared Broadcast and Full Array. |
| Depot | Compare silent infiltration and an alarm. Check purge timing, prototype offers, raids, pursuing pickets, fortified guards, stolen charts, officer duplicates and revealed lanes. |
| Faction Skirmish | Use declared pushes or challenges. Check wins by either side, an unresolved fight and player intervention. Inspect territory, renown, carried rewards, Spoils of War and next-turn intents. |
| Spatial Breach | Trigger growth, follow the moving field, check supply and fuel changes, warped caches and cleanup. Exercise Heavy Breach, Rift Magnetism, Hyperspace Bleed, Incursion, Rude Awakening and Rift Duel. |
| Anomalous Debris | Reveal and awaken dormant fleets. Check corruption costs and engram rewards, Double Dose, Silent Choir, Restless Sleepers and a field positioned at the breach core. |
| Storm Front | Check sensor penalties, path, storm strikes, battle loot and biome modifiers. Cover the held front, Remnant reinforcements, a black hole orbit, solar colouring and officer rewards. |
| Magnetic Storm | Verify field placement, crafting item bonuses, Ion Front with Storm Front, and Geomagnetic Surge with Stellar Flares. |
| Stellar Flares | Check flare activity, Solar Maximum timing and lucky modifiers on hull items. |
| Black Hole | Verify derelict placement, immutable rolls and Event Horizon's warped salvage. |
| Neutron Star | Check the pulsar beam, at least seven planets and a research station. Include entry and exit around the terrain. |
| Pre-Collapse Facility | With Vaults of Knowledge, beat guards, salvage the facility and check research databanks. |
| Derelict Forge | Check programs, feedstock consumed on success and remaining uses. Compare Graft to Biome Infusion in an eligible region. |
| Coronal Hypershunt | Check the blue supergiant, hypershunt placement, Omega defenders and weapon rewards. |
| Remnant Nexus | Check fleet launches and rebuilding, station defeat and overcharged hull items. |
| Domain-era Mothership | Check derelict patrols, losses, replacements and shutdown on defeat. |
| Abyssal Storm | In an Abyssal Rift, compare detected range inside and outside fog across a full storm cycle. |
| Abyssal Shipyard | Beat its guards and check that the same site cannot pay out twice. |
| Abyssal Research Complex | Check the infusion program, eligible item, feedstock charge and one-use limit. |

For Atlas officer cases also compare victory, defeat and challenge outcomes. Check scars, d-mods, reward transfers and Iron Grip directly. Use repeated turns for Trophy Refit and Scrapper's Fortune. Keep the [deferred Atlas Tree branches](atlas_tree_nodes.md) out of the suite until their node types exist.
