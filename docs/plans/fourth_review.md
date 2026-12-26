# Fourth review (2026-12-26)

Nine read-only Opus 5.5 high-effort agents covered skill effects, items, the skill tree, star chart runs, anomalies and the Atlas, loadouts and core UI, saves and lifecycle, abstractions across modules, and package structure. Every brief excluded `docs/review_register.md`, the earlier reviews, and the NPC plan session's uncommitted files. Items marked verified were re-checked by hand against the code; the rest are the agents' claims.

## 1. Bugs

- [ ] Ctrl+Shift respec of the starting root does nothing on a ship with AI Subsystem Integration active. The root plan holds every allocated node; the AI Subsystem Integration node and its chosen subsystem have no connections, so they sort first, `deallocate` refuses them (`STATION_SUBSYSTEM`) and the loop stops before removing anything. Fix: leave them out of the root plan's dependents; `StartingRoots.unchoose` already releases them. `skills/allocation/RespecPlan.java:41-43,78`, `ui/node/TreeAllocationSession.java:632-636` (verified)
  - With the fix, rename the code after the mechanic, not the research station the tree draws for it. Real stations (combat station hull mods in `NpcStationSubsystem`, chart research stations, colony stations, station module shares) keep their names.

    | Now | Renamed |
    |---|---|
    | `ResearchStationNodes` (`station()`, `isStation`, `isStationNode(Id)`, `STATION_TYPE_ID`, `releaseStation`, `freeStation` params) | `AiSubsystemNodes` (`integrationNode()`, `isIntegrationNode`, `isAiSubsystemNode(Id)`, `INTEGRATION_TYPE_ID`, `releaseAll`, `freeIntegration`) |
    | `ResearchStationAccess` | `AiSubsystemAccess` |
    | `AllocationCheck.Refusal.STATION_SUBSYSTEM` | `AI_SUBSYSTEM` |
    | `SkillTags.STATION_SUBSYSTEM`, data tag `station_subsystem` (skill_types.json, editor vocabulary, `NpcDataTest`) | `AI_SUBSYSTEM`, `ai_subsystem` |
    | `NpcStationSubsystem`, `NpcTreeTag.STATION_MARKER` | `NpcAiSubsystem`, `AI_SUBSYSTEM_MARKER` writing `subsystem:` and still reading `station:` from old saves |
    | `ResearchStationView`, `ResearchStationLines`, `ResearchStationLayer`, `ResearchStationOrbit`, `CanvasMode.RESEARCH_STATION_VIEW`, `viewingResearchStation`, `TreeFleetFactions.STATION_HOME`, `FactionFleetRenderer` station fields | `AiSubsystemView`, `AiSubsystemLines`, `AiSubsystemLayer`, `AiSubsystemOrbit`, `AI_SUBSYSTEM_VIEW`, `viewingAiSubsystems`, `AI_SUBSYSTEM_HOME`, `aiSubsystem…` fields |
    | i18n keys `node.researchStation.*` (en, zh_CN) | `node.aiSubsystem.*` |
    | Tests `ResearchStationNodesTest`, `ResearchStationViewTest`, `ResearchStationAccessTest`, `ResearchStationOrbitTest`, `NpcStationSubsystemTest` | matching new names |

    `NpcBuildaroundShortfall.STATION_SUBSYSTEM`, `NpcBuildaroundFit` and `NpcBuildaroundFitTest` are in the NPC plan session's files, so this waits for that work to be committed.
- [ ] Socket removals outside the tree view leave nodes the item made reachable or granted still allocated. Selling a ship (`TreeSocketCustody.release`) unsockets first and only then measures what was reachable, so an anchor's exit and every node past it stay allocated while the anchor goes back to storage, free for a second ship. Misfit and over-limit unsockets (`unsocketIfMisfit` after Corruption or Metamorph, `returnMisfits`, `SocketLimits.unsocketExtras` on load) release nothing, so granted notables keep applying until the tree is next opened. Fix: one `ShipTrees` helper (measure reach, unsocket, release what became stranded or ungranted) for all five paths, as `SocketedAnchorRelease` does by hand. `items/custody/TreeSocketCustody.java:36-86`, `skills/shiptree/ShipTrees.java:121-130` (verified for the sale)
- [ ] A crafting item that adds a node to a socketed item (Corrupted Nanoswarm rolling "node added" on a socketed Modspec Cache) doesn't grant it until that ship's tree is opened: `HullCraftingBench.use` only marks the ship changed, and only the tree and socket UI run `grantSocketedNodes`. Fix: run the grant pass for the host ship after a craft on an installed item (with the helper above). `ui/bench/HullCraftingBench.java:137-148`, `ui/node/NodeAllocator.java:436` (verified)
- [x] Done with a new `ShipCustody.takeBackFitted` hook, since core had no way to recognise a private id: the returners clear the slot and the unlocked-gear custody unmounts the record at once instead of waiting for the next reconcile. DRM-unlocked private tokens can be sold. `UnfitWeapons` and `FighterBayOverflow.returnUnhousedWings` add whatever is fitted to cargo, private DRM ids included, from paths outside the refit screen (template level-up and docked retry, phantom conflicts, console edits). Vanilla only blocks `no_sell` commodities, so the token sells, and custody then puts the item back in storage. The "returned to cargo" message is also wrong for these. Fix: skip private ids in both returners and let custody unmount the record. `effectsource/UnfitWeapons.java:19-38`, `effectsource/FighterBayOverflow.java:31-45` (verified the returners; sellability is the agent's claim)
- [x] Done; nothing else in the loadouts module writes UI-language text into vanilla specs or tooltips. Unique DRM weapon and LPC names and descriptions are written into vanilla specs in the UI language, so a Chinese UI on an English game font shows missing glyphs in refit rows and tooltips. Fix: read them inside `I18n.forGameText`, including the title match in `styleUniqueTitle`. `items/weapon/UnlockedWeaponSpecs.java:79-83`, `items/lpc/UnlockedLpcSpecs.java:67-70`, `ui/refit/UnlockedTooltipDressing.java:165-170` (verified)
- [x] A save made while a chart run is closing (the close pauses behind the Esc menu) restarts the close from step 0 on load, because `closeStepsDone` is transient. `FactionSkirmish.runClosed` then settles again: the defend intent is never dropped, so the defender who held gets its renown twice (and an attacker whose cell is already completed gets its claim renown twice). Fix: save `closeStepsDone` (a primitive). `charts/run/ChartRun.java:61`, `anomaly/skirmish/FactionSkirmish.java:117-122`, `ContestOutcomes.java:34-40`. Done; the other close steps (relay settle, atlas failure flags, commission handover, phase lock) and the pre-close objective reconcile were already safe to replay, and a resumed close starts at the first step not yet run.
- [x] Market hull item and Wormhole Anchor listings that reach player storage are never converted, so a bought anchor absorbed from storage is owned without `recordFound`, and its volume gate stays closed. Node blueprints got this fix in the last review. Fix: the same storage pass for `MarketItemStock` listings, on market close and on load. `items/drop/MarketItemStock.java:98-124` (the same route the blueprint fix covered, 2e9f64699). Done with one storage walk (`SectorMarkets.forEachPlayerStorage`) shared by market items, node blueprints and held anchor finds. The one-time market hull item removal now leaves player storage alone, so an old save converts a stored bought hull item instead of deleting it.
- [x] Won't fix (in the review register). Switching sector breaches off removes them but leaves their million-day attack orders on the hostile fleets they rallied. Fix: a `clearFrom` for `SpatialBreachSectorBreaches` that calls `BreachCharge.release`. `anomaly/sector/SectorAnomalies.java:121-130`; a breach that closes normally already withdraws them (`BreachTerrainPlugin:385`). Whether vanilla drops orders on a removed target is unchecked.

## 2. Chorus counts friendly auras only

Ruled: only friendly auras count, so Repair Coordinator counts and enemy debuffs don't.

- [x] Done as a side on each aura (`Aura.Affects`) rather than a source-side check, since one field merges every source's targets; the rate of fire penalty aura and Entropy Projector count as enemy auras too, Repair Coordinator covers the allies in its range, and the lines now say "friendly aura". Enemy debuff auras (Terrifying Presence, Malfunction, disabled-enemy damage, gravity drag) count toward the Chorus lines' "damage for each aura affecting this ship" (and "their carrier"), so an enemy's debuff raises your Chorus damage, and yours raise an NPC's. Repair Coordinator never counts. Fix if unintended: count only auras from the target's own side. `aura/AppliedAuraValues.java:55`, `aura/AuraCoverage.java:17`, `UnlockedWeaponDamageListener.java:109-111`

## 3. Per-frame cost

- [x] `ChartRunEffects.contextOf` runs every frame inside a chart and allocates through `SettlingDust.storedStacks` (a new `AnomalyState`, two lambdas, a key string, `parseInt`). Fix: compare the cached stack count without building state. `charts/run/ChartRunEffects.java:48`. Done by comparing the stored stack text, read with a precomputed key.
- [x] The Atlas tree screen builds two sets every frame for catalyst focus. Fix: rebuild on hover or toggle change. `ui/atlas/tree/AtlasTreeScreen.java:456`

## 4. Abstractions

- [ ] One `NpcMemberMemory.of/peek` in `skills.npc.record` for the per-member string maps in fleet memory, written six times with the same unchecked cast (`NpcTreeRecords`, `NpcFluxImprint`, `NpcFitRoles`, `NpcShipJobs`, `NpcOfficerFits`, `NpcFleetAudits`).
- [ ] Use `GameSpecs.hullOrNull/weaponOrNull/wingOrNull` at the about 13 sites that hand-roll the lookup; the raw lookups followed by a null check don't do what they suggest if the engine throws on unknown ids.
- [ ] One `CsvTable.idSet` for the seven "id column to a set" parsers; `UnlockedExclusions` collapses into it.
- [ ] One `HitMarks` in `combat` for the focus-fire mark ledger in `HardlightMarking` and `WingMarkListener`, plus one wing custom data getter for `WingMarkListener` and `WingLossDamageListener`.
- [x] `ChartContentGenerator`: move the fleet preparation API into `ChartAnomalyFleets` (which only forwards to it) and `patrolSystem`/`ASSIGNMENT_DAYS` into `ChartFleetOrders`, leaving the generator as generation. Done; `tagContent` went to `ChartIds` instead, since sites and loot pods use it too, and the preparation tests moved to `ChartAnomalyFleetsTest`.
- [ ] Delete `NpcAuditSwapPlanner.extraCost`, a copy of `NpcSlotSwap.extraCost`.
- [ ] Use `ShipHullSizes` where its order, `of(member)` and a new `rank(size)` are retyped (seven sites, plus the two 1-4 switches in `ExcavationRules` and `StormRules`).
- [ ] Move core `ConsoleShips` and `ui.decoration.GhostFlightPool` to skill-tree, their only users.
- [ ] Move the star-charts persistence guard's walk into the core testkit, add the missing saved roles (`Script` assignments, submarket plugins, fleet inflaters, non-transient campaign plugins) and run it in every module against its own aliases.

## 5. Package moves

None of these classes can be in a save.
- [ ] `persistence.CombatData` → `exiledsector.combat` (a combat custom data wrapper, nothing to do with saves).
- [ ] Skill-tree `effectsource` classes that gather no effect sources: `CombatXpAward` → `skills.progression`; `LogisticsDocking`, `FluxReservationPreview`, `FluxReservationWarning` → `skills.allocation`, with their tests.
- [ ] Tests that don't mirror main: `SkillEffectTest` → `skills.skilleffect`, `FleetWideEffectsTest` → `skilleffect.logistics`, `NpcBonusScalingTest` → `skills`.
- [x] Star-charts `HyperspaceClouds` and `PlanetClouds` → `ui.atlas`, their only users, with their tests.
- [ ] After the NPC plan work lands: the 29 NPC report and tooling test files in skill-tree test `effectsource` → a test-only `skills.npc.report`.
- [ ] CLAUDE.md Layout: the tree topology lives in core `skills.layout`, core's `skills` root holds effect totalling and scaling, and core `exiledsector.loot` (the loot framework) needs a mention.
