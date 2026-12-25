# Bug and abstraction review (2026-12-25)

Eight read-only Opus 5.5 high-effort review agents: skill effects, items, skill tree, star chart runs, anomalies and the Atlas, loadouts and core UI, saves and lifecycle, and one across modules for abstractions. Items already in `consistency_review.md` and settled non-bugs were excluded from the briefs. Items marked verified were re-checked by hand against the code; the rest are the agents' claims. Items marked in progress sit in files another session was editing during the review.

## 1. Bugs

- [x] DRM weapons and LPCs follow the hull item rules while equipped (decided 2026-12-25): crafting items, Focused Reforge and Focused Exchange and forge programs may change them while mounted, going over OP is fine, and only destruction stays refused (disassembly, the twice-corrupt destroy outcome). Today nanoswarms and forge programs refuse mounted DRM items while Engrams and the infused path don't. Drop the change refusals in `ItemCrafting.use:120` and `ForgeOperation`, keep the destruction ones, and update `unlocked_weapons.md` step 16 and `unlocked_lpcs.md`. (verified)
- [x] An Atlas officer's flagship is missing from its boss fleet's loot ledger. `markRunFleet` calls `ChartFleetLedger.recordStart` before `dressOfficer` adds the flagship, so its DP never adds loot (claims cap at the starting DP) and boss Star Chart odds use the smaller FP. The Skirmish officer fleets have the same order. Fix: raise the ledger start in `OfficerFleets.dress`, as `SettlingDustFleets` already does with `raiseStart`. `charts/content/ChartContentGenerator.java:266,471`, `charts/anomaly/skirmish/SkirmishBattle.java:117-122` (verified)
- [x] A Faction Skirmish officer the player beats is punished twice. The defeat already runs `OfficerTurn.beatenByPlayer` → `loseFight` (renown, last chance) plus a scar and a d-mod; the next turn `resolveChallenge` skips taking its items but still calls `loseFight` and records a `LOST_CHALLENGE` loss, which gives a second scar and d-mod. A lowest-rank officer can die from one encounter. Untested. Possibly a design call: should the contest still count against it? `charts/officer/turn/OfficerTurn.java:107,264-297` (verified)
- [x] The refit skill tree and crafting bench buttons can vanish until restart. `FullScreenRefitButton.shouldShow` hides the LunaLib buttons whenever `buttonUnderHullMods()` is on (the default) without checking that `RefitButtonColumn` attached, and `attach` only runs after two phantom-row reflection steps in `PhantomHullModRefitHider`; a guard trip in either loses both buttons and the K keybind. Fix: fall back to the LunaLib buttons when the column isn't working, and attach the column before the phantom-row work. `core/ui/FullScreenRefitButton.java:86`, `skill-tree/ui/refit/PhantomHullModRefitHider.java:69` (verified)
- [x] A DRM weapon keeps its unique description after unique-to-rare corruption, and when loadouts is switched off. `WeaponSpecCopier.copyDescription` never overwrites an existing description and only the unique branch writes one. Fix: always rewrite the copy's description from the base outside the unique branch. `loadouts/items/weapon/WeaponSpecCopier.java:47`, `UnlockedWeaponSpecs.java:104-115` (verified)
- [x] Timed on-hit debuffs renew on every hit but only ever grow, so one strong hit followed by weak ones keeps the strong debuff all fight. `SacrificeWard` tracks the strongest live grant correctly. In progress. `core/skills/skilleffect/onhit/TimedTargetDebuff.java:39-50` (verified)
- [x] "Increased effect of 3 notables" can pick notables it can't scale. `NotableEffectScaling` and `NpcBonusScaling` skip every effect without a `statMode` (about 270 listener and flag effects) and `chosenNotables` picks from all notables, so Rise From the Ashes or Soul Stealer can take a pick and change nothing. Minimum fix: choose only notables with a scalable effect. Giving listener effects a mode is a separate call, since some magnitudes are chances, seconds or flat damage. `core/skills/NotableEffectScaling.java:41-82`, `NpcBonusScaling.java:75` (verified)
- [x] Saving cancels a Transverse Jump that is charging inside a chart: `restoreBeforeSave` calls `cancelCharge` and swaps in an idle ability, and nothing restores the charge after the save. No cooldown or CR is lost. Fix: keep the instance and put it back in `afterGameSave` and `onGameSaveFailed`. `charts/run/ChartTransverseJump.java:55-61` (verified)
- [x] Design question: [REDACTED] Front reinforcement runs in `StormFront.dialogFor`, and the Atlas node plan accepts that an earlier anomaly can claim the interaction, but the tooltip promises every enemy fleet fought in the storm. Debris fleets in the storm never get the frigates (`DormantFleetDialog.fight` hands off without `continueAfter`); an attacked convoy misses them on the first fight and gets them on a rematch. Fix if wanted: one non-claiming step called from `DormantFleetDialog.fight` (after corruption repopulates the fleet), `ConvoyEncounterDialog` after `turnHostile`, and `StormFront.dialogFor`. (investigated)
- [x] Defenders of ordinary chart sites (vanilla salvage entities: probes, survey ships, stations, caches) fight at vanilla strength: chart enemy effects, granted nodes and auras, elite ships, sensor range and tier levels are granted per fleet through fleet memory, and `ChartDefenderTallies.modifyFleet` only delegates to vanilla, yet `adoptDefender` pays them chart loot and the tooltips say "in the system". Guarded stations already do it through `VanillaDefenders.muster`. Fix: in `modifyFleet`, when the site belongs to a live run, call `ChartAnomalyFleets.prepare(fleet, runId, tier, seed, false, ChartRunEffects.contextOf(run))`. `charts/run/cleanup/ChartDefenderTallies.java:69` (investigated)

## 2. Per-frame cost

- [x] `UiReflection.currentAppState` runs `Class.forName` and three reflective calls every campaign frame through `TooltipWatcher` (the damage split dresser is always on). Cache the class and instance. `core/ui/refit/UiReflection.java:56` (verified)
- [x] Allocations every frame:
  - `ConditionalStatEffect.toggled` (key string and Boolean)
  - `RamPilotListener.interceptPoint` (Vector2f)
  - `PhaseGateEntityPlugin` (`ArrivalLevels` record, `lightDirection` float array, proximity Vector2f)
  - `StormFrontTerrainPlugin.advanceLive` (`centre` Vector2f)

## 3. Abstractions and structure

- [x] About 760 lines of star-charts crafting live in core: `ForgeChoice`, `ForgeInfusions`, `ForgeOperation`, `ForgeResult`, `InfusedCraft`, `InfusedCrafting`, `InfusedCraftCosts`, `HullItemCraft`, `HullItemCraftRefusals`. Their only users outside the group are star-charts, plus one text helper in `CraftingBenchPanel` and a registration in the mod plugin. Move them next to `BiomeCraft` or into `charts.anomaly.forge`. (verified)
- [x] The skill-tree `effects` package mixes about eight concerns in 41 classes. Proposed homes:
  - phantom hull mods → `effects.phantom`
  - module trees → `effects.module`
  - NPC fleet listeners → `skills.npc.fleet`
  - loot sources → their item packages
  - templates → `skills.template`

  Core `effects` mixes module parents with item and loot listeners.
- [x] Oversized classes:
  - `CraftingBenchPanel` (1811 lines): split out geometry, the tray dock, the open flow and the details pane.
  - `ItemStoragePanel` (1360): split out the filter bar.
  - `TreeAllocationSession` (1243): split out the integration hold, socket actions and planning. It also has a typo, `plaChoiceNode`.
  - `ShipTrees` (815, about 80 statics): split into starting roots, free allocations, reach and renames.
- [x] Misplaced code:
  - Fleet identity in core `loot` (`FleetFactions`, `FleetDifficulty*`, `FleetLevelRange`, `FleetFittings`): move to an `exiledsector.fleet` package.
  - Core classes used only by the skill tree: `FluxReservationPreview`, `FluxReservationWarning`, `HullSizeSkillEffect`, `ShipDataCache`, `WormholeOpenness`, `GrantSchematicsCommand`, `SingleShipCommand`.
  - `Refit*` classes in the core `ui` root instead of `ui.refit`.
  - Template, schematic, tutorial and ship card groups in the skill-tree `ui` root.
  - `SettlingDust`'s three classes in the anomaly root.
- [x] All six battle loot sources repeat the same deliver step: roll once, then send to the loot screen or deliver. Default `addEncounterLoot` and `deliverBattleLoot` on `LootSource` over one `battleLoot` method.
- [x] `DropType` repeats all 11 `HullItemType` constants and names domain kinds; `OfficerRewardDrop` adds another switch. Keep one mapping.
- [x] Hand-written copies of existing helpers:
  - `WeightedPick`: `ConvoyFeedstock.pickKind` (verified) and `NpcPlanSlot.rollBuildaround`.
  - `SpecTraits`: `NonPointDefenseDamageListener:28`, `PointDefenseWard:30`, `ShieldSkillEffect:346`.
  - `CsvTable`: `WormholeAnchorDefinitions`, `ModspecCaches`, `StarChartDefinitions`.
  - `ColorUtil`: `AtlasTreeView.parseColour`, `WormholeAnchorDefinitions.parseColor`, `UnstableShieldsListener.blend`.
  - `TreeSearch`: `NpcVolumeGrants.wheelOf`, `TutorialTreeNodes`.
  - `VariantTags`: `NpcShipSlot.clear`, `storedIdsOf`, `SkillConflictWarnings.get`.
  - A "hostile non-fighter" check in `AuraField:123` and `MoteHomingAI:48`: make it `CombatQueries.isHostileShip`.
- [x] Repeated code in loadouts:
  - 32 `withArgs` enum bodies in the unlocked weapon and LPC modifiers (17 only set "seconds"), plus three identical counted descriptions.
  - The "owned item, its lines, filter by modifier class" loop at seven sites. Make it `UnlockedItemLines.of(item, Class)`.
  - The five LPC strikecraft listener install guards. Make it a `StrikecraftLine.listener` helper.
- [x] `StarChartLootSource` repeats a try/catch/log block 17 times that `Guarded.get` and `Guarded.run` cover.
- [x] Repeated code in star charts:
  - The `LootShaper` loop three times (`ChartFleetLoot:62,117`, `ChartObjectives.anomalyBossLoot`).
  - Hand-built location lists twice where `getAllLocations()` works.
  - The AI-core captain setup three times (`DormantFleets.crew`, `RedactedFront.crew`, `VanillaChartContentEngine:264`).
  - A planet paragraph seven times in three anomaly dialogs.
- [x] Item model:
  - The saved-explicits upgrade chain is written in both `Item.explicits` and `ItemCodec.decodeModifiers`, and the codec copy skips `withCurrentUniquePool`.
  - The copy-on-change loop is written three times.
- [x] Repeated UI code:
  - The tooltip "first pad, then `LINE_PAD`" loop at about 13 sites, and the heading-plus-rows modifier section twice. Make them `VanillaText.addLines` and one section helper.
- [x] Script and listener registration is done three ways: plain add, add if missing, and remove then add. One core "add if missing" helper per kind.

## 4. Dead code

- [x] No users:
  - `NpcWeaponRules.brokenBy` (verified)
  - `SectionFlair.inactiveColor` (verified)
  - `PoolEntry.hasLine`
  - `SocketCustody.isInstalledRightNow(Item)`
  - `UnlockedWeaponSpecs.rebuildAll`
  - `UnlockedLpcSpecs.register`
- [x] Main methods used only by tests:
  - `TreeLinks.activeParent` and `childrenOf`
  - `NpcPlanSlot.hasBuildarounds`
  - `NpcBuildaroundFit.nodesFit`, `weaponsFit` and `wingsFit`
  - `NpcBuildaround.ofNodes`
  - `NpcElitePlan.rollsForAnyFaction`
  - `NpcSlotArmament.withoutDamageNeeds`
  - `NpcLoadoutProfile.countedShare`
  - `NpcMomentum.linksTo`
  - `SkillType.getModuleShareOverride`
  - `OverReservedBanner.forgetWarning`
  - `SectionFlair.leader`
  - `NpcOutlierWeapons.allowList`
  - `SocketCustody.addDockedShips` and the four-argument `reconcile`
  - `UnlockedDefinitions.uniqueIds`
  - `ItemRoll.withRarity`
  - `PoolEntry.withTiers`
  - the rest of the `UnlockedWeaponSpecs` and `UnlockedLpcSpecs` statics (`register`, `registerIndexed`, `rebuild`, `track`, `specId`)
  - `Catalogue.requestedKeys` (editor tool only)
  - `RiftStrikeListener.trackedBeams`
  - `ChartModifier.isFlag`

## 5. Notes

- `consistency_review.md` is partly out of date:
  - Its per-DMod and per-count `statMode` item is stale: `PerCountStatEffect` and `PerDModMultEffect` report modes now.
  - Its `UnlockedTooltipWatcher` and `DamageSplitTooltips` items are already fixed through core `TooltipWatcher`.
- The aura package was not reviewed: another session had uncommitted edits there.

Decided 2026-12-25 (review leave-alones):
- Twinned Boss on a station boss twinning the station guard fleet and paying the twin boss rewards.
- Fighter kills not triggering their carrier's kill effects (`KillWatch` credits the fighter).
- The elite plan slot items (planning faction in `NpcFleetPlan.of`, weight-0 buildarounds, minimums vs assignment drift).

Investigated 2026-12-25 and found not to be bugs:
- Metamorph re-rolling implicits: a unique can metamorph into a different section type (`ItemCraftingTest` asserts reactor to crew quarters), so fresh implicits are correct; `ItemCorruption.replaced` keeps them only for same-kind replacements.
- `ItemData.isStarChart` fallback: only Wormhole Anchor listings reach `unlistBought`, and anchors carry no traits; DRM items are never market listings.
- `UnlockedRefitWatcher` running with loadouts off: needed for the mount record sync on leaving refit and token take-back; the slot ring panel is attached once per ship display and its refresh returns at once when off.
- `UnlockedItemIndex` never pruned: deliberate (`unlocked_weapons.md`: an older save may still name the id); a long-time player reaches hundreds to low thousands of entries, a few MB and a fraction of a second at startup.
- Modspec Cache node rolled during load: `rolledNodeIds` is never null when saved in practice, and unresolved items keep their node ids.
- Stale `NodeGrantStatus` lines: only the tree view writes them, they are cleared per ship on write and on every load, and the one live unsocket path can't fire for the single unique cache row.
- Per-frame allocations in `ConditionalStatEffect` (one rare biome prefix), `RamPilotListener` (At Any Cost AI ships), the phase gate and the storm centre: real but negligible; cleanup only.

Built 2026-12-25 (merge 64b546c07), with the adversarial review's gaps closed (stored salvage defenders re-prepared, the jump ping set aside with the ability, a player-beaten loser kept from rank swaps that turn, unclaimed live sites claimed, the refit column counted as working only once attached, a description-less base resetting the copy). Storm Front frigates count toward chart loot in every storm fight. Skipped, with reasons:
- The `LootSource` deliver default and the `DropType` mapping: the sources differ in drop origin, announcer and extra steps, and `DropType` constants are iterated by chart modifiers, so both are clearer as they are.
- The template, schematic, tutorial and ship card groups: moving them needed about 77 package-private members made public.
- `TreeSearch` at both sites (they walk drawn neighbours both ways and stop early), `WormholeAnchorDefinitions.parseColor` (strict format check) and `UnstableShieldsListener.blend` (keeps alpha), the heading-plus-rows section helper, and `AuraField` (aura package off limits).
- Items in files another session was editing: `NpcPlanSlot` (`rollBuildaround`, `hasBuildarounds`), `NpcShipSlot`, `NpcBuildaroundFit`, `NpcBuildaround.ofNodes`, `NpcElitePlan.rollsForAnyFaction`, `NpcLoadoutProfile.countedShare`, `NpcMomentum.linksTo`, `NpcOutlierWeapons.allowList`, `ChartModifier.isFlag`, `ChartEnemyShipEffects.moveLegacyGrants`. `ShipTrees` keeps two TODO delegates for the frozen NPC tests.
- `Catalogue.requestedKeys`: the editor tool uses it. `SocketCustody.isInstalledRightNow(Item)`: the forge program's twice-corrupt refusal uses it now.
- The codec's skipped `withCurrentUniquePool` stays: the decoder has no seed.
