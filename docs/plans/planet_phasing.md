# Planet phasing

> Open · Gates and traits work. Add an editor panel and review proposed traits.

The Phase Displacement Gate, Displacement Theorem, survey and lock interaction, pull, arrival and seven extra traits are implemented. The open work is an editor panel and a set of optional trait ideas.

## Editor panel

The editor server exposes `phased-planet-traits` in [dataFiles.ts](../../tools/editor/server/dataFiles.ts). The [trait model](../../tools/editor/src/pages/items/model/phasedTraits.ts) already parses, validates and writes [phased_planet_traits.csv](../../data/config/exiledSector/phased_planet_traits.csv). It has round-trip tests and no editing panel.

- [ ] Add an editor view that uses this model for ids, condition ids, weights, region and anomaly multipliers, guarantees, exclusions and notes.
- [ ] Surface validation errors before saving. Check condition ids against the market condition table and make it clear which rules apply to an entire system.
- [ ] Round-trip existing data through the view without changing untouched rows. Check exclusions, zero weights, conflicting guarantees and optional regions.

## Possible traits

| Idea | Unresolved work |
|---|---|
| Time-Slipped Crust | Faster construction and upgrades near black holes. Find a reliable way to affect both project types before promising a bonus. |
| Domain Vault Strata | Have Tech Mining find hull items and Star Charts in former Domain territory. Define a loot hook and prevent duplicate rolls. |
| Fabricator Husks | Trade increased production for higher hazard in the Threat Expanse. Decide which industries benefit. |
| Smuggler Warrens | Improve access in the Pirate Badlands without switching the colony to free port status. Decide how this stacks with an actual free port. |
| Storm-Scoured Sky | Sometimes conceal a colony from raids or expeditions. Define which events can be affected and when detection is rolled. |
| Cryo-Locked Aquifers | The existing trait adds two units of volatiles from mining. Counting as a water source is still a proposal. |

Check how terraforming mods preserve or remove these conditions. Keep released condition ids loadable even if a trait is withdrawn.

## Shipped behaviour to preserve

[PhaseGateRules](../../exiledsector-star-charts/src/main/java/exiledsector/charts/phasing/PhaseGateRules.java) requires a Gateway at the market and hypershunt coverage. The power check accepts the vanilla range or Vaults of Knowledge coverage. No installed Hypershunt Tap is required. With research gating, the [research row](../../data/campaign/aotd_tech_options.csv) follows Gateway Nexus and costs 20 databanks and one Displacement Theorem. Otherwise a right-click unlocks the gate and any Gateway tier qualifies. The top officer rank has a 30% theorem drop chance on defeat at tier 15 or higher.

[PhaseLock](../../exiledsector-star-charts/src/main/java/exiledsector/charts/phasing/PhaseLock.java) checks the live run, eligible planet, survey and idle gate. A standing excavation site blocks a lock. The [planet menu rules](../../data/campaign/rules.csv) invoke `ExiledSectorPhaseLockOption`. A new lock replaces the previous one. Closing a completed run starts the job and closing a failed one clears the lock.

[PhasePull](../../exiledsector-star-charts/src/main/java/exiledsector/charts/phasing/PhasePull.java) needs 120 days of progress with demand of 10 transplutonics and 8 volatiles. A shortage, disabled domain, unusable gate, missing Gateway, lost ownership or lack of power pauses progress. The gate picks the orbit automatically. Placement rebuilds one surveyed planet under its recorded name, without importing its moons or adding a jump point. The market stores the lock and job as encoded records.

Every arrival gets Phase-Displaced (+10% hazard). `ChartPlanetTraits` assigns hidden conditions in the chart system before survey. `PhasedPlanetTraits` rolls 0–1 extra traits at tiers 1–5, 1–2 at 6–10 and 2–3 at 11–16, with system guarantees and exclusions. The seven pool entries are Neutron-Forged Mantle, Residual Wormhole Throat, Hypershunt-Bathed, Remnant Nanoforge Seams, Cryo-Locked Aquifers, Furnace Heart and Abyssal Bloom. Their [effects](../../exiledsector-star-charts/src/main/java/exiledsector/charts/phasing/trait/PhasedTraitCondition.java) depend on the Star Charts switch.

The harness has [a pull check](../../tools/harness/examples/phase-pull.json) and [an arrival recording](../../tools/harness/examples/record-phase-in.json). Use these as starting points for testing new traits or survey changes.
