# Review register

Findings the owner has ruled intended, won't fix, or that were checked and found not to be bugs. Reviews and audits read this first and leave these out of their findings.

A listed item may be raised again only when the code has changed so that its reason no longer holds; the finding must name the entry and say what changed. A new ruling is added here in the same change that records it, one line per entry: the behaviour as a reviewer would report it, where it lives, and why it stays.

## Combat and skill effects

- Ludd's Light (`EXPLODE_ON_DEATH`) detonates on the first lethal hit even when a Phase Anchor dive or Rise From the Ashes then saves the ship, mid-dive included, and its blast hits allies. Intended synergy: `LethalHitArbiter` runs reactors before any saver.
- The Phase Anchor dive adds `amount * getChargeUpDur()` to its progress, which looks inverted. It matches vanilla's own dive timing.
- The emergency dive uses the engine-wide `phaseAnchor_canDive` key, so only one ship per battle, on either side, can dive. Vanilla uses the same key and rule.
- `ECCM_CHANCE` feeds its magnitude straight into a fraction stat while the tooltip multiplies by 100. Not a bug: the configured magnitude is a fraction (0.5).
- `CREATE_FRONT_SHIELD_IF_NONE` checks `getShield() == null` while the display checks for shield type NONE. Not a bug: `setShield(NONE)` nulls the shield, so both agree after `REMOVE_SHIELD`.
- Terrifying Presence sums penalties from several sources with no cap and no fighter exclusion. Intended.
- Disintegration, beam shield disruption and High Scatter Amplifier affect allies on friendly fire (no hostility check), unlike Missile Snare, Ion Arc, Projectile Echo, Kill Flux Vent and Furor. Intended.
- `CombatQueries.isHostile` is used only by Flak Burst; other effects' checks count neutral ships as hostile. Intended, left as is.
- Equilibrium Protocol counts 0/0/0 affinity totals as all equal, so its bonus is on before any affinity is allocated. Intended.
- Temporal Exhaust timers (taper, rift spacing, cooldown) run on the ship's own time-scaled frame time. Intended.
- Fighter kills don't trigger their carrier's kill effects (`KillWatch` credits the fighter, not `CombatQueries.owningShip`). Intended.
- The D-mod aura reserves flux while the ship has no d-mods and the aura does nothing. Intended.
- Auras reserve flux once per aura, not per node, and enemy debuff auras reserve too. Intended. Escort, formation and nearby-destruction bonuses are not auras and never reserve.
- Coalition Flight Doctrine has no downside. Accepted for now; a cost comes later and must not keep wings below spec size.
- Shared Fate keeps armor damage on the struck fighter at the hit point (`WholeHitArmor`); only shield and hull damage are shared. Intended.
- A mixed-damage hit is stronger against armor than two split hits of the same total. Intended: armor works on hit strength.
- Rate of fire on a burst beam (Paladin PD, Burst PD) only shortens its cooldown, so +100% takes Paladin PD from 0.3 to 0.25 s. Engine behaviour for every rate of fire source.
- Max ammo bonuses truncate before adding the flat bonus. Matches the engine (`(int)(spec * mult)` then flat).
- `HitDamageRestorer.track` can't keep a stale entry when a beam changes target: only `Ship.applyDamage` and `Missile.applyDamage` call `modifyDamageDealt`, and both report the same target before returning.
- `_MULT` effects compound with each other, so "less" stacks never reach 100% less. Intended, matching the engine and Path of Building.
- An energy bonus reaches both beam and non-beam energy weapons; code reading an energy bonus counts beam bonuses too. Intended; one that misses either is a bug.
- More HullMods nodes reproduce MHM's own bugs on purpose: Emergency Venting System has no integrated block, integrated Unstable Shields gives x0.8 to x1.4 shield damage taken, Hyper Engine can go negative and snapshots top speed on the first frame, Flux Booster adds one extra percentage point. MHM nodes also never share with modules and compound their MULT effects.
- Determination and Vitality auras reduce only armor and hull damage, not shield damage. Intended.
- Repair Coordinator scans allied armor grids every 0.25 s. Fine as is.
- Hexed Warheads deals damage faster where hexes overlap; Harmonic Tuning covers allied NPC ships and ignores SotF imprints. Left as is.
- Strikecraft inherit Resonator Payload through the affinity-sharing node, and no tooltip says so. Intended synergy; no tooltip wanted.
- Sensor profile can be reduced by 100%, and small shield damage taken nodes may stack. Fine.
- Damage taken can go past 80% less (never to 0), and Escort Package has no clamp. Fine.
- Officer skills don't reach modules in the default module mode. Intended: the parent's stats already pass to them.
- Latent cases with no data to trigger them: a divide by zero when multipliers total -100%, Range Falloff without a threshold, energy ammo regeneration slightly off with a flat modifier. Ignored.

## Skill tree and nodes

- A node is judged with its wheel's lead-ins, against the vanilla hull mod or peer, never alone. Hull mod notables are weaker or stronger than vanilla on purpose because of those lead-ins; "below vanilla" from the notable's own number is not a finding. Phase Anchor is the exception and must match vanilla.
- Cheap pure-upside keystones (Defensive Targeting Array, Shield Conversion - Omni, Safety Overrides) are fine.
- Flux small nodes at 2, `increased_hull` differing from `more_hull`, the utility lead-in values and crit small nodes as increased chance are intended.
- Nightcross Dynamic Grid's integrated block only removes the shield damage penalty. Left as is.
- Makeshift Cyberwarfare Suite is the only path to Siren Song and A Million Fingers. Intended.
- Fafnir Breeches' copied energy range counts toward ballistic range diminishing returns, so module range shares come out lower. Left as is.
- Concord Shift ships get nothing from phase upkeep nodes. Doesn't matter.
- Tania's Low Arc Shield Emitter wipes shield arc, upkeep and raise modifiers, yet shield stat nodes are still offered on those hulls. Left as is.
- Recovered ships keep nodes whose blueprint the player hasn't learned until they're unallocated, like vanilla hull mods. Intended.
- Stat strength counts every source, not just the tree: hull items, doctrine archives, DRM weapons and LPCs (critical strike reaches roughly 20-25 flat chance with gear).
- Integrated blocks follow no blanket rule: removing, softening or keeping a drawback all occur. Only a block that changes nothing or shrinks the main effect is a finding.
- Auxiliary Thrusters stays at +50% maneuverability, short of vanilla's acceleration. Accepted exception to nodes beating vanilla.
- Damage-type nodes can be allocated on ships with no mount of that type; they do nothing there. Intended: players aren't gated. `req_*` tags only constrain NPC builds.
- Crustacean Integration, Ludd's Light and At Any Cost are joke nodes; their text stays jokey.
- Two nodes of one type in different tree positions are fine; only one node type per vanilla hull mod.
- Socket edits in tree template (planning) mode act on the live ship (`SocketActions` install, transfer and empty). Intended: templates cover nodes only.
- The Exoship node being hidden while the player is aboard the Exoship is impossible in play.
- Removing Exiled Sector from a save is unsupported: the load crashing, and phantom hull mods left as permanent mods, are not findings. Players start a new save.

## Items and crafting

- A hybrid modifier may share an effect with a single-effect modifier in the same pool, and implicits may duplicate explicits, so both can roll and stack. Intended.
- DRM weapons and LPCs follow the hull item rules while mounted: crafting items, Focused Reforge, Focused Exchange and forge programs may change them, and going over OP is fine. Only destruction is refused.
- Metamorph re-rolls implicits when a unique changes section type. Intended: `ItemCorruption.replaced` keeps them only for same-kind replacements.
- `ItemData.isStarChart`'s fallback can't misfire: only Wormhole Anchor listings reach `unlistBought`, and DRM items are never listings.
- `UnlockedItemIndex` is never pruned. Deliberate: older saves may still name an id, and its size stays small.
- Item rarity is evaluated live, so changing a definition's `unique` flag renames existing items. Accepted; rare item names may change between releases.
- Rolled effects never re-derive from the CSV. Intended: owned items keep their rolls through balance changes.
- `WeightedPick` can fall back to a zero-weight last candidate (about 1e-7). Won't fix.
- Adaptive and Grafting Nanoswarms were deleted without stub rows. Won't fix.
- Transposition can be offered and then do nothing when every peer unique is source-restricted. Won't fix: can't trigger with current data.
- Chart quantity and player quantity add into one percent, never multiply. Intended.
- Basic Reactor and Engine Room items can roll an explicit duplicating their implicit. Intended.
- Hull item quantity bonuses also raise subroutine and Doctrine Archive drops, and the warped line doesn't say so. Fine.
- Listening Post vault prototypes keep fixed counts, not halved with the hull item drop cut. Left as is.
- Support wings can roll LPC engagement range, and the picker row shows the base range. Fine.
- The Revenant engram's weapon effect can go on missiles, where its flux cost part does nothing. Fine. Vigil's debuff doesn't stack, by design.
- The Gate Hauler and Fullerene uniques have no drawback. Fine.
- Old crew items keep their old names. Fine.
- A Doctrine Archive can rewrite several nodes in its radius to the same node type; a lucky seed gives 3-4 of one node. Intended: each node picks from its own seeded order (`DoctrineRewriter.candidateOrder`), like a Timeless Jewel.

## Star Charts and the Atlas

- Switching Star Charts off deletes excavation sites, debris fields and breaches from the loaded save for good. Intended; the setting's tooltip says so.
- `SkillTreeLootSource.difficultyMultiplier` still scales hull item drops and chart strength with the skill tree switched off. Intended: it is a general difficulty setting.
- The Coronal Hypershunt shows no stale dialog for a CLOSING run. Not needed: CLOSING means the player has left the system.
- Twinned Boss on a station boss twins the station guard fleet, and the twin pays boss rewards. Intended.
- The atlas system card shows unidentified officers' name, portrait and role (`AtlasNodeText`). Won't fix.
- Scar evidence counts station modules as separate ships (`ScarCombatPlugin.noteSighting`). Won't fix.
- Unfought convoy loot is shaped by where the player is, not where the convoy unloads. Won't fix.
- `OfficerRewardPool` skips the `isSafeId` check on third-party ids. Won't fix.
- The `GrantScarsCommand` console command matches "player" case-sensitively. Won't fix.
- Anchoring and Phaselocked can roll together, for about 299% more phase activation cost. Fine.
- Pirate Holdouts are gone when a failed run's system is reopened. Intended. Pirate Badlands can be invaded by outside factions. Fine.
- Relay Network stages raise fleet size and quantity, not strength. Intended.
- Vanilla's greyed-out "Establish a colony" option still shows in chart systems. Left as is.
- The Janus gate exempts the Exoship beacon, the three core-to-core shortcuts aren't covered by the anchor setting, and wormholes opened before Janus are kept. Intended.

## NPCs

- The elite plan slot items: the planning faction in `NpcFleetPlan.of`, weight-0 buildarounds, and drift between minimums and slot assignment. Left to the NPC plan work.
- NPC scaling counts ship level plus every OP-bought node, so a high-OP hull at level 1 can push the sector to the cap. Intended: counting level alone makes enemies weaker.
- NPC hull item drops are rare at player levels 1-3. By design.
- Recovered elite ships can keep a third logistics node over the cap, and elite fleets keep the campaign speed from burn nodes. Fine.
- The NPC level mirror doesn't shrink near the cap. Left as is.

## UI

- The remembered Unlocked tab is shared by the weapon and fighter pickers (`UnlockedPickerMode`). Intended.
- `UnlockedRefitWatcher` runs with loadouts switched off. Needed: it syncs mount records on leaving refit and takes back tokens.
- Stale `NodeGrantStatus` lines can't show: only the tree view writes them, and they are cleared per ship on write and on every load.
- The codex and ship tooltip "Hull mods:" line lists phantom hull mods. Left by choice: only per-frame reflection could hide them.
- Station subsystem ring positions are rounded (up to half a unit off), and clicking an unintegrated station still zooms in. Fine.
- In the Exoship view, a volume whose centre is on screen gets no arrow. Left as is.
- Our L hotkey clashes with DetailedCombatResults. Fine while ours is configurable. The MagicLib paintjob button overlapping under Ship Mastery is fine.

## Build and tooling

- SonarCloud: `systemPath` entries in pom.xml and pseudorandom generator warnings on loot and name rolls. Won't fix.
