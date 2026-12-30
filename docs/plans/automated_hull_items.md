# Automated ships

> Open · Dedicated gear and node text ship. Decide on the optional Reactor unique.

The remaining idea is a Reactor item that restores hull integrity or combat readiness after battle. It has no item row or dedicated recovery effect yet. Decide whether the three existing automated-only uniques leave a gap before adding another.

## Existing constraints

[Hull items](../../data/config/exiledSector/hull_items.csv) already include Remnant Battle Relay for CR recovery and peak time, Derelict Nanite Lattice for repairs and d-mod mitigation, and Drone Fabricator Bay for fighter replacement. A new item should give an immediate post-battle benefit distinct from those passive bonuses. Avoid raising maximum CR because it can offset the fleet-wide limit on automated ships.

Crew Quarters requires `req_crewed`. An automated ship can still spend its points on other sections, so this proposal needs no new section. Use the existing `crew` value `automated` and the fit check in `HullItem`. `ShipProfile.automated` recognises the hull mod and automated tags on the variant or hull spec.

## Decisions before implementation

- Choose hull or CR, the amount, which participants qualify and how to handle recovered ships. Establish when the restoration runs relative to losses and recovery in `PlayerEngagementPipeline`.
- If approved, implement the effect and add a Reactor row, modifier, icon and localised text through the existing item process. Check that a crewed ship cannot use it, an eligible ship gains the benefit once per engagement, and the benefit respects its maximum.
