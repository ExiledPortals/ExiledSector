# DRM-unlocked LPCs

A DRM-unlocked LPC is an ordinary fighter LPC whose firmware locks have been stripped, carrying Exiled Sector modifiers. It is the strikecraft sibling of DRM-unlocked weapons (`docs/plans/unlocked_weapons.md`) and follows every decision made there unless this plan says otherwise: any wing the game knows can be the base, the modifiers only change that one wing, common and rare ones carry at most 2 and 4 rolled modifiers, uniques are hand-designed, and they are fitted through the vanilla fighter bay picker, which gets the same Standard / Unlocked toggle as the weapon picker.

"Unlocked LPC" is the short form in this plan and in code names.

Status: draft 2026-12-20, plan and engine groundwork only, on the `unlocked-lpcs` branch.

## Decisions

- Both families belong to one new feature domain, DRM-unlocked items, with its own LunaLib switch (`DomainSwitch`, `ExiledSectorDomain`), not the Star Charts switch. Its module depends on core only. Star Charts pieces that touch the families (the Derelict Forge programs, chart item quantity and rarity) reach them through core hooks.
- Name "DRM-unlocked LPC", "unlocked LPC" for short.
- Rarity, crafting, corruption, disassembly, storage, custody, save-time stripping of private ids, the refit toggle, theme tags and infused crafting work exactly as for the weapons. Engrams reroll both families too: each Engram grants its own weapon and LPC modifier, rows in `weapon_modifiers.csv` and `lpc_modifiers.csv` with weight 0 so they never roll on drops.
- Rarity follows the modifier count, as for hull items and weapons: an LPC holds at most 4 modifiers, 2 a side, and is rare above 2, so crafting items can raise a common to rare and lower a rare to common. A common drop rolls 1-2 and a rare drop 3-4. Uniques are hand-designed on vanilla wings only, each with a fixed base wing, a name and up to 6 fixed lines.
- Every modifier affects only the wing it is on: the wing spec itself or strikecraft launched from that wing. Nothing touches the carrier, its other wings or the fleet.
- "Increased" lines join the increases already applying to that wing in the same additive stage; "less" lines are their own multiplier. For strikecraft body and weapon lines that comes for free: they are percent modifiers on each launched strikecraft's own stats, where the carrier's skill tree, vanilla skills and hull mods put theirs.
- Drops: like the weapons, from every defeated fleet the way hull items drop (per 100 DP destroyed, scaled by `OutsideChartShare`, behind an unlock level setting of the domain's own), with chart item quantity and rarity applied to chart fleets. A common or rare drop's base wing is picked from the wings fitted on the destroyed ships, weighted by OP cost. No market stock, no NPC use.
- Unmounted LPCs live in Exiled Sector storage. A mounted LPC takes crafting items and forge programs where it is, even if that puts its carrier over its ordnance points, but can't be disassembled or corrupted a second time, as with weapons.
- An LPC's icon is the base wing's own fighter sprite inside the rarity border, as the weapon icon is the base weapon's turret sprite.
- Pool wording (2026-12-20): "strikecraft" throughout the pool lines, never "fighter", and "damage taken by shields" for shield damage taken. The prefix "N% less damage taken by fighter shields" is dropped; the suffix stays.
- "N% increased damage for each strikecraft of this wing lost in the last M seconds" caps at X = 15%.
- Each LPC flies its own private fighter: a copy of the base wing's fighter variant on a copy of its hull, so the wing name in vanilla rows and tooltips and its fighters' names in combat read like the item (2026-12-22, replacing "no private fighter variants").
- "One additional strikecraft in the wing" is free everywhere: it never raises the wing's OP cost.
- "-N to ordnance point cost" stays a flat 1-3 but never takes a wing below 1 OP, as for weapons.
- Support wings may roll the engagement range lines; there is no `not support` condition on them.
- The replacement rate line is out of the pool.
- "Critical strike chance and critical strike multiplier equal to the carrier's" stays as it is: it replaces the strikecraft's own critical stats, so the LPC's own critical lines do nothing beside it.
- "N% increased engagement range" and the carrier weapon range share join the carrier's increases by rescaling the private wing spec against the carrier's engagement range percent (see Modifier effects).

## How a private wing exists

As with weapons, the engine identifies a wing only by its id, in variants (`HullVariantSpec.wings`, a list of id strings), cargo fighter chips and combat, so every unlocked LPC gets its own `FighterWingSpec` registered under a private id, `exiledSector_wing_<uid>`. From then on vanilla handles the bay, the picker row, OP cost, launch, replacement and combat. The record (`Item` subclass in `ItemStore`) is the truth: rarity, modifiers, base wing id, uid and the ship it was last found on. The spec is rebuilt from it, chip stacks with a private id are only tokens, and the custody pass clears a private id fitted twice or left on a ship the player no longer owns.

Before each save the private ids on player ships, modules, stored and mothballed ships and saved designs are swapped for the base wing id, the record notes the ship (or design), module slot and wing index, and lent tokens are taken out of every cargo; after the save, after a failed save and on game load the records put them back. The common-file index stays as the fallback for copies other mods keep in the save, exactly as the weapon family does, and shares the weapon index (see Shared private-spec layer).

### Engine findings

Decompiled from 0.98.5a-RC10 and checked against 0.98a-RC8 and 0.98.5a-RC9.

- `FighterWingSpec` (`com.fs.starfarer.loading.specs`) is `DoNotObfuscate`: its class name and field names are readable and identical in RC8, RC9 and RC10. It has no `clone()`, but a public no-argument constructor, and its fields are plain: `numFighters`, `formation`, `role`, `roleDesc`, `variantId`, `id`, `refitTime`, `fleetPoints`, `baseValue`, `range`, `attackRunRange`, `attackPositionOffset`, `rarity`, `opCost`, `tags` (a `LinkedHashSet`), `tier`, two autofit caches and `sourceMod`. A copy is a new instance with every field copied by reflection, a fresh tag set and the two caches left null. `baseValue` must be copied as the field, because `getBaseValue()` multiplies by the extended-mode price setting. Nothing else is shared with the base wing except the fighter variant, which the spec holds only as an id.
- The wing table is not `SettingsAPI.putSpec`'s generic table: `SpecStore` sends `FighterWingSpec` lookups to a separate class holding one `private static Map<String, FighterWingSpec>`. That class is obfuscated and named differently in each build (`com.fs.starfarer.loading.K` in RC8 and RC9, a 250-character `o0oO…` name in RC10), so it can't be named in code. The field keeps its generic signature in every build, so the registry finds it by scanning the top-level classes of `com.fs.starfarer.loading` for a static `Map` field whose generic value type is `FighterWingSpec` and which maps the first known wing's id to that wing. It writes into the map directly; the class's own put method throws on an existing id, a direct put just replaces, which is what a rebuild needs.
- The same scan fixes a live bug in the weapon family: `GameWeaponSpecRegistry` names the weapon table class `com.fs.starfarer.loading.Q`, which exists in RC8 and RC10, but in RC9 (the user's playthrough install) the weapon table is `com.fs.starfarer.loading.interface` and there is no `Q`, so DRM-unlocked weapons disable themselves there. The weapon table's field is a `static Map<String, BaseWeaponSpec>` in all three builds, so the shared locator finds it the same way (step 1).
- `getAllFighterWingSpecs()` lists the wing table's key set, so private wings appear in it; they get the hiding tags (`no_drop`, `no_bp_drop`, `no_sell`, `hide_in_codex`, `invisible_in_codex` and a marker tag), as the weapons do.
- Unknown wing ids don't throw where weapons do: `SpecStore`'s wing lookup passes "don't throw" and returns null. A cargo chip stack with an unknown id loads silently (`CargoItemStack.readResolve` looks the spec up and drops the result) and then fails at the first price, tooltip or render. A variant naming an unknown wing loads, then throws "Fighter wing spec ... not found" at the first OP computation (`HullVariantSpec.computeOPCost`). So stripping chips out of cargo before a save is required, not tidiness, and the index fallback is needed for the same reasons as for weapons.
- `getVariant()` resolves the fighter variant through `SpecStore` from `variantId` on every call; the spec holds no variant object. The extra fighter needs nothing but `setNumFighters`, and combat can't key on the fighter's variant or hull id, only on its wing.
- `getWingName()` is the fighter hull's name plus " Wing" (hard-coded), read through the variant, so the spec has no name of its own to change. A private wing therefore gets a private fighter (see Private fighters).
- Combat: each launch bay (`combat.entities.ship.oOOO.C` in RC10) holds the `FighterWingSpec` object it was built with, and creates the wing's combat `FleetMember` from `spec.getId()`, so `FighterWingAPI.getWingId()` and `getSpec()` return the private id and spec, and `getSourceShip()` the carrier. `fighter.getWing()` is already set when `applyEffectsToFighterSpawnedByShip` runs (the tree's role-gated effects rely on this). Listeners and spawn effects filter on `fighter.getWing().getWingId()`.
- The wing reads its spec live: `FighterWingAPI.getRange()` is `spec.getRange()` through the carrier's `getFighterWingRange()` StatBonus on every call; the bay reads `getRefitTime()` times the carrier's `getFighterRefitTimeMult()` at each replacement and `getNumFighters()` for the initial launch, the fast-replacement count, the "missing fighters" count and the replacement rate's drop. `getOpCost(stats)` applies the carrier's per-role cost mods and `CombatListenerUtil.getFighterOPCost` to the spec's `opCost`, rounds and floors at 0, and is what the refit screen, the picker's greyed-out check and the variant's OP total all read. Spec edits therefore show everywhere with no patching.
- `setNumFighters` before combat is safe: the combat wing's `FleetMemberStatus` is sized from it when the wing spawns, and campaign code only reads it for crew, value and deployment numbers. It must never change mid-combat. `FighterWingFormation` places members by index with fixed offsets: DIAMOND holds 9, BOX 12, V and CLAW grow by formula; a member past the end sits on the leader's position. No vanilla wing reaches those limits with one extra fighter.
- Replacement rate is per bay (`getCurrRate`, falling by 0.01 per second times the carrier's `replacement_rate_decrease_mult` while that bay is rebuilding fighters), and the ship uses the average of its bays (`SHARED_RATE` is on). A per-wing cut to the rate lost is a give-back on that one bay: each half second, add back the share of that bay's drop the line removes.
- Picker: `com.fs.starfarer.coreui.refit.FighterPickerDialog`, the same readable name in all three builds, extends the same dialog base class as `WeaponPickerDialog` and builds its list in the same `coreui.oo00` grid list (1 column, 375 x 75 rows, 3 px pad). Public members: `updateUI()` (the build, also run by the constructor), `notifyFilterChanged()`, `updateYPosition()`, `getInnerPanel()`, `getWingIndex()`, `getSlotButton()`, `getPickedFighterSpec()`, `getPickedFighterInfo()`, `actionPerformed(..)` and the static `getCombinedAvailable(cargo, coreUi, entity)`. Rows come from player cargo chips (and market submarkets), so lent tokens appear exactly as lent weapon tokens do. Each row button's custom data is the `FighterPickerDialog.o` entry, an `AutofitPlugin.AvailableFighter` with public `spec`, `source` and `quantity`, which is simpler to read than the weapon row's renderer. The dialog's height is its second declared float (width is the first), found by value as the weapon picker's is.
- Refit Filters 4.0.0 patches `FighterPickerDialog` the same way as the weapon picker (`FighterPickerPatch`): its filter runs on vanilla's filter step and reads `AvailableFighter.getWingSpec()`, its sort and search run after vanilla's sort, its panels are added after `updateUI()` with their height added to vanilla's filter bar height, `updateYPosition()` pins the top, and it narrows the dialog by 5 px after every build. So pruning after the build, tabs on the right edge and the resize work as on the weapon picker, and its filters and search apply to unlocked rows unchanged.
- Tooltip: `CargoTooltipFactory`'s wing tooltip has no spec-driven text block like the weapon's custom primary text. Its text is the fighter hull's name, design type, the first paragraph (up to the first line break) of the hull's description, the stats grid and the fighter weapons. The modifier list therefore can't ride on the spec (see Names and tooltip).
- Every member used is in the RC8 API: `FighterWingSpecAPI` setters (`setNumFighters`, `setRange`, `setRefitTime`, `setOpCost`, `setAttackRunRange`, `addTag`), `FighterWingAPI.getWingId/getSpec/getSourceShip`, `FighterLaunchBayAPI.getWing/getCurrRate/setCurrRate`, `ShipHullSpecAPI.setHullName/setDescriptionId`, `ShipVariantAPI.clone/setHullSpecAPI/setHullVariantId`, `Description` and `SettingsAPI.putSpec`.

### Private fighters

- The fighter variant table is `com.fs.starfarer.loading.B` in RC8 and RC10 and `com.fs.starfarer.loading.new` in RC9, in each a `static Map<String, HullVariantSpec>` with its generic signature, so the wing family finds it with the same `GameSpecTable` scan, anchored on the first wing's fighter. `SettingsAPI.getVariant`, `FighterWingSpec.getVariant` and the launch bay's replacement fighters all read that map; on a miss it falls back to the campaign's saved variants.
- `HullVariantSpec` holds its hull as a transient object, not only an id, and `Ship.getHullSpec()` is `getVariant().getHullSpec()`. So the private hull is never registered anywhere: the private variant holds it directly. The hull spec class (`specs.g` in RC8, `specs.O00o` in RC9 and RC10) has a public deep `clone()`. RC8's `ShipHullSpecAPI` still declares it but RC10's no longer does, so it is called through a public method handle.
- `WingSpecCopier` makes the private fighter with every private wing: `ShipVariantAPI.clone()` of the base fighter, `setHullSpecAPI` with the hull copy, `setHullVariantId` to `exiledSector_fighter_<uid>`, then the variant goes into the variant table and the wing copy takes its id through `setVariantId`. If any of that fails, the wing keeps its base fighter and base name, and no later wing tries again until the game restarts. Registering, loading from the index, `registerIfMissing`, rebuilding and rebasing all go through the copier, so the fighter follows the wing exactly; like the private wing it stays in the table until the game restarts.
- The hull copy keeps the base fighter's hull id and base hull id, so its built-in weapons, wings and mods, its description and anything keyed on the hull id match the base fighter; vanilla never resolves the copy by id. A variant's `readResolve` would look its hull up by id and get the base hull, but fighter variants are never saved: wings in saves are id strings and combat wings are rebuilt from the spec.
- Kept out of lists: the hull copy is in no table, so `getAllShipHullSpecs`, the codex, faction known ships, markets, blueprints and drops never see it. The variant is in `getAllVariantIds`; every vanilla reader of that list leaves fighters out (the old codex's ship list, `CampaignEngine.getAllEmptyVariantIds`, the title and save-screen ship display) or filters by a ship hull id no fighter has (the refit and mission `getAvailableVariants`, autofit's `getStockGoalVariants`). The simulator and fleet inflation read `default_ship_roles`, which never changes. As a guard for other mods, the variant and hull carry `no_drop`, `no_bp_drop`, `no_sell`, `restricted`, `no_sim`, `hide_in_codex`, `invisible_in_codex` and the marker tag, and the hull the `HIDE_IN_CODEX` hint, all present in RC8. In our code, `NpcStockMounts` skips fighter variants and `NpcFighterOnlyWeapons` already did.
- Names: the private hull is named after the item's title less the game's wing suffix (what the base wing's name adds to its hull's name), so `getWingName()` reads exactly like the item: the "Modified Broadsword Wing" item flies "Modified Broadsword" fighters. A unique's fighters take its title; a title ending in " Wing" reads exactly as the wing name, any other title gets the game's " Wing" after it in the wing name. The name is set when the record is applied, so with the domain switched off the fighters keep the base name, as unlocked weapons do. The picker row reads "<hull name> <variant display name>", for example "Modified Broadsword Heavy Fighter".

## Shared private-spec layer

The weapon family's private-spec code is generalised once, in the new domain module, and both families use it. Nothing is copied.

- Module `exiledsector-loadouts` (jar `ExiledSector-Loadouts.jar`, listed by hand in `mod_info.json`), depending on core only, with `UnlockedItemsDomain` as its `ExiledSectorDomain` and `DomainSwitch` (on by default). Packages: `exiledsector.items.unlocked` for the shared layer, `exiledsector.items.weapon` for weapons, `exiledsector.items.lpc` for LPCs, `exiledsector.ui.refit` for the two pickers' shared watcher and tabs. Tests mirror them.
- `GameSpecTable<S>` (a `SpecRegistry<S>`) finds a game spec table by the generic value type of a static map in `com.fs.starfarer.loading` and puts into it. The weapon family builds one over `WeaponSpecAPI`; the wing family builds one over `FighterWingSpecAPI` and one over `ShipVariantAPI` for its private fighters.
- `PrivateSpecs<S, R>` holds what `UnlockedWeaponSpecs` does today for one family: id prefix, hiding tags, the copier, `register`, `track`, `rebuild`, `rebuildAll` and the `InjectionGuard`. `WeaponSpecCopier` and a new `WingSpecCopier` are its copiers.
- `UnlockedItemIndex` replaces `UnlockedWeaponIndex`: one index in `saves/common`, each entry tagged with its family (`w` or `l`), the uid and the base id. Old weapon entries without a tag read as weapons, so the existing index file needs no migration; the file name stays.
- `UnlockedItem` is the shared record base: base id, uid, the ship last found on and its stripped mounts. `UnlockedWeapon` and `UnlockedLpc` extend it and keep their save aliases.
- Custody, save stripping, loan and tokens go through one `PrivateFitting` per family: how to find its ids on a variant (weapon slots, or the wing list), clear one, swap it for the base id and back, and whether a cargo stack is its token. `UnlockedWeaponCustody`, `UnlockedWeaponSaves`, `UnlockedWeaponLoan` and `UnlockedWeaponTokens` become `UnlockedItemCustody`, `UnlockedItemSaves`, `UnlockedItemLoan` and `UnlockedItemTokens` over both fittings. One `PrivateMount` record (fitting, host ship id, module slot, variant, slot key) serves both; the wing fitting uses the wing index as its slot key.
- Drops: core's `FleetLossTally` records each destroyed fleet's fitted weapon ids and non-built-in wing ids beside its DP, so the domain's loot source picks base weapons and base wings from any defeated fleet, chart or not. `UnlockedItemLootSource` rolls each family's drops per defeated fleet (weapons through `UnlockedWeaponDrops.rollBattle`; the wing roll joins it in step 9). Chart fleets add their item quantity and rarity through the existing chart loot ledger, which reaches the domain through a core hook, not a module dependency.
- Picker: the watcher, the tabs panel, the pruning and the resize take a `PickerKind` (dialog class, how to read a row's spec id, how to count what fits). The weapon picker's slot fit test and the fighter picker's "any non-built-in bay" test are the two kinds.
- Crafting and corruption: `UnlockedWeaponReforging`, the corruption outcome list and the nanoswarm extension take the item type as a parameter. The Derelict Forge programs list item types in `chart_forge_programs.csv`; the forge bench finds which item types it may take through `ItemTypeSupport`, so Star Charts never imports the domain.

## Item family

- `ItemType.LPC` and `ModifierScope.LPC` (id `unlocked_lpc`), `UnlockedLpc`, `UnlockedLpcSupport` (the hull item limits, rarity by modifier count), `UnlockedLpcDefinitions` with `unique_lpcs.csv` (id, name, base wing id, description, `lines`, sources, drop weight), data rules, `ModifierEffects` through `ItemEffects.register`, an LPCs chip in `ItemStorageFilter` on the crafting and market benches, and "Mounted on {ship}" in item storage.
- Never wrapped: wings with `no_drop` or `no_sell`, built-in-only wings, wings tagged `swarm_fighter`, and a mergeable `unlocked_lpc_exclusions.csv`. The domain's switch off resets every private wing to a plain copy of its base wing; mounted LPCs stay usable and regain their modifiers when it goes back on.

## Modifier pool and conditions

- `lpc_modifiers.csv`, merged as the `unlocked_lpc` catalogue part with the weapon pool's columns, `requires` and theme tags. Values are one range for every wing, with no size split.
- Conditions, read from the base wing through RC8 API members:

| Condition | Read from |
|---|---|
| fighter / bomber / interceptor / support | `getRole()`; ASSAULT counts as fighter, as the tree's role effects already treat it |
| shields | the fighter variant's hull has a shield (`getHullSpec().getShieldType()` is FRONT or OMNI) |
| energy | the fighter variant has an energy weapon fitted |

- A data rule refuses an unknown condition name at load.

## Modifier effects

Three kinds:

- Wing spec lines edit the private `FighterWingSpec` when it is built: engagement range, refit time, OP cost, number of fighters. Refit time is "less" and multiplies, which a spec edit is. "+N to engagement range" adds to the base range, which the carrier's increases then scale, like the weapons' "+N to range". "N% increased engagement range" and the carrier weapon range share must join the carrier's own engagement range increases; the carrier's `getFighterWingRange()` is ship-wide, so these lines set the spec's range to base x (1 + (carrier% + wing%)) / (1 + carrier%), where carrier% is the carrier's engagement range percent. One LPC is on one carrier, so the spec is rebuilt for its carrier whenever that carrier's stats are applied, and a throttled listener refreshes it in combat.
- Strikecraft stat lines are applied in `applyToFighter` of the domain's `ShipEffectSource`, to each strikecraft whose wing id is a private id, as percent, flat or mult modifiers on its own stats, reusing the tree's `FighterSkillEffect` backings narrowed to the wing. Armor and hull are fixed when a strikecraft is built, so their lines rescale the armor grid and hit points after the change, as the tree's armor role stat already does.
- Combat lines reuse the tree's strikecraft listeners. Today those read their magnitude from the carrier's dynamic stats; a core `StrikecraftLocalMagnitudes` (the strikecraft counterpart of `WeaponLocalMagnitudes`) holds a wing's magnitudes on each of its strikecraft at launch, and the listeners add it to the carrier's value. Wing-scoped lines ("this wing's strikecraft", marks "from this wing") count only strikecraft with the same wing id. Flags the tree sets on the carrier (auras at any distance, critical strikes equal to the carrier's, affinity bonuses) are read from the strikecraft too.

## Pool

Approved from the user's "Strikecraft" sheet. "a-b" is a rolled range, a single number is fixed, "N=2, M=10" are fixed parameters; lines with M, R, S or X keep the source effect's other constants. Weights are on the hull item scale. Kind is spec (wing spec), stat (strikecraft stats at launch) or combat (listener). Wording is as approved, with "strikecraft" for every strikecraft of the wing and "damage taken by shields" (decision of 2026-12-20).

Prefixes

| Line | Value | Weight | Requires | Kind | Reuses |
|---|---|---|---|---|---|
| N% increased strikecraft weapon damage | 5-10 | 500 |  | stat | `FIGHTER_WEAPON_DAMAGE_PERCENT` |
| N% increased strikecraft weapon damage to shields | 7-12 | 750 |  | stat | `getDamageToTargetShieldsMult` percent |
| N% increased strikecraft weapon damage to armor | 7-12 | 750 |  | combat | the weapon family's damage-to-armor line |
| N% increased strikecraft weapon damage to hull | 7-12 | 750 |  | stat | `getDamageToTargetHullMult` percent |
| N% increased strikecraft weapon damage to missiles and strikecraft | 7-12 | 750 | not bomber | stat | `getDamageToMissiles`, `getDamageToFighters` percent |
| N% increased strikecraft weapon rate of fire | 4-6 | 500 |  | stat | `FIGHTER_RATE_OF_FIRE_PERCENT` |
| N% increased strikecraft weapon range | 5-10 | 500 |  | stat | `FIGHTER_WEAPON_RANGE_PERCENT` |
| N% increased strikecraft top speed | 5-10 | 750 |  | stat | `FIGHTER_TOP_SPEED_PERCENT` |
| N% increased strikecraft maneuverability | 10-20 | 500 |  | stat | acceleration, deceleration, turn rate and turn acceleration percent |
| N% increased strikecraft armor | 10-20 | 750 |  | stat | `FIGHTER_ARMOR_PERCENT` |
| N% increased strikecraft hull | 10-20 | 750 |  | stat | hull bonus percent, hit points rescaled |
| +N% to critical strike chance | 2-4 | 500 |  | stat | `FIGHTER_CRITICAL_STRIKE_CHANCE_FLAT` |
| N% increased critical strike chance | 10-15 | 500 |  | stat | `FIGHTER_CRITICAL_STRIKE_CHANCE_PERCENT` |
| N% increased weapon damage for every allied strikecraft within R su, up to a maximum of M% | N=2, M=10 | 250 |  | combat | `STRIKECRAFT_WEAPON_DAMAGE_PERCENT_PER_NEARBY_STRIKECRAFT` |
| Each hit marks the enemy ship it hits, which then takes N% increased damage from this wing for each mark, up to a maximum of M% | N=2, M=10 | 50 |  | combat | `HARDLIGHT_MARKING_*` |
| N% increased damage for each strikecraft of this wing lost in the last M seconds, up to a maximum of X% | N=5, M=15, X=15 | 250 |  | combat | `STRIKECRAFT_DAMAGE_PER_LOST_STRIKECRAFT_PERCENT` |
| N% chance for energy projectile hits to trigger a rift explosion | 10 | 25 | energy | combat | `STRIKECRAFT_RIFT_STRIKE_CHANCE_PERCENT` |
| Every fourth hit deals N% increased damage | 16 | 250 |  | combat | the weapon family's every-fourth-hit line, per fighter weapon |

Suffixes

| Line | Value | Weight | Requires | Kind | Reuses |
|---|---|---|---|---|---|
| +N to engagement range | 200-400 | 750 |  | spec | `setRange` |
| N% increased engagement range | 10-15 | 500 |  | spec | `setRange`, joined with the carrier's increases |
| N% less refit time | 5-10 | 750 |  | spec | `setRefitTime` |
| -N to ordnance point cost | 1-3 | 50 |  | spec | `setOpCost`, floored at 1 |
| N% less damage taken by strikecraft | 5-10 | 500 |  | stat | `FIGHTER_DAMAGE_TAKEN_MULT` |
| N% increased bomb and missile speed | 8-12 | 250 | bomber | stat | missile max speed and acceleration percent |
| Strikecraft weapons deal N% of their damage as additional EMP damage | 5-8 | 250 |  | combat | `STRIKECRAFT_EMP_DAMAGE_PERCENT` |
| Strikecraft hits on enemy armor burn it for N% of the hit's damage over M seconds | 3-5 | 250 |  | combat | `ARMOR_BURN_DAMAGE_PERCENT` |
| One additional strikecraft in the wing | 1 | 25 |  | spec | `setNumFighters`, no OP rise |
| +N to strikecraft armor | 40-80 | 250 |  | stat | armor flat, grid rescaled |
| N% less damage taken by strikecraft shields | 5-10 | 250 |  | stat | shield damage taken mult |
| N% of weapon damage converted to Energy damage | 100 | 50 |  | combat | core `HitConversions` |
| N% of weapon damage converted to Fragmentation damage | 100 | 100 |  | combat | core `HitConversions` |
| N% of weapon damage converted to High Explosive damage | 100 | 50 |  | combat | core `HitConversions` |
| N% of weapon damage converted to Kinetic damage | 100 | 50 |  | combat | core `HitConversions` |
| N% of weapon damage converted to EMP damage | 100 | 100 |  | combat | the weapon family's EMP conversion |
| +N% to critical strike multiplier | 5-10 | 500 |  | stat | `FIGHTER_CRITICAL_STRIKE_MULTIPLIER_FLAT` |
| Strikecraft burst when destroyed, dealing N fragmentation damage to enemy ships and strikecraft within R su | 100-150 | 250 |  | combat | `STRIKECRAFT_DEATH_BURST_DAMAGE_FLAT` |
| When a strikecraft of this wing takes a hit smaller than its max hull or flux, N% of that damage is shared across its wing | 100 | 50 |  | combat | `FIGHTER_WING_SHARED_DAMAGE_PERCENT` |
| N% less damage taken for every living strikecraft of this wing out in space, up to a maximum of M% less | 1-2 | 500 |  | combat | `FIGHTER_WING_DAMAGE_TAKEN_MULT_PER_FIGHTER` |
| Gains N% of the carrier's increased weapon damage and rate of fire at launch | 25-35 | 250 |  | stat | `STRIKECRAFT_SHARE_OF_CARRIER_WEAPON_BONUSES_PERCENT` |
| Affected by the carrier's auras at any distance | - | 50 |  | combat | `AURAS_COVER_OWN_STRIKECRAFT_AT_ANY_DISTANCE` |
| Critical strike chance and critical strike multiplier equal to the carrier's | - | 50 |  | stat | `STRIKECRAFT_CRITICAL_STRIKES_EQUAL_TO_CARRIER` |
| Gains all of the carrier's non-logistics affinity bonuses | - | 25 |  | stat | `STRIKECRAFT_GAIN_AFFINITY_BONUSES` |
| Increases and reductions to the carrier's ballistic and energy weapon range also apply to this wing's engagement range at N% of their value | 50 | 50 |  | spec | `FIGHTER_ENGAGEMENT_RANGE_FROM_WEAPON_RANGE_PERCENT`, through `setRange` |
| Ships hit have N% less top speed for M seconds | 5-10 | 250 | bomber | combat | `MISSILE_SNARE_TOP_SPEED_MULT` |
| Deals N% of its damage as additional fragmentation damage | 10-15 | 250 |  | combat | the weapon family's added damage line |

## Names and tooltip

- Our item is named "Modified <wing name>" (`unlockedLpc.name`) in storage, the benches and loot, and a unique by its title. Vanilla wing rows, tooltips and combat read the private fighter's name (see Private fighters), and the fighter picker colours the row's name in the item's rarity colour, as the weapon picker does.
- The modifier list has no vanilla text block to ride on. The refit screen is the only place a mounted or lent LPC shows a vanilla wing tooltip (the picker rows, the "Currently installed" row and the bay hover); the loot screen, item storage and the benches already draw our own item tooltip. The weapon family's `UnlockedTooltipDresser` dresses those wing tooltips the same way as weapon tooltips (see the weapon plan's Tooltip section): a "Rare DRM-unlocked LPC" heading bar, the implicits and the modifier lines, and a rarity border. It leaves vanilla's before-showing runnable in place and runs it again after resizing, so vanilla still positions the tooltip.

## Refit screen

- The fighter bay picker gets the same Standard / Unlocked tabs on its right edge, sharing the weapon picker's watcher, tabs panel, remembered choice, lending, pruning, resize and dressing (see Shared private-spec layer). Vanilla's Interceptors, Fighters, Bombers and Owned chips still apply.
- The Unlocked tab counts the stored LPCs and is disabled at zero. Every stored LPC fits any non-built-in bay; vanilla greys out rows the ship can't afford.
- A bay holding an unlocked LPC gets the rarity ring on the ship display.
- Refit Filters' compat target adds `FighterPickerDialog`'s `notifyFilterChanged`, `updateYPosition`, `getInnerPanel` and `getSlotButton` to its method check.

## Drops

- An `unlocked_lpc` row in `battle_loot.csv` and `DropType.UNLOCKED_LPC`, rolled by the domain's loot source for every defeated fleet beside the weapon row, per 100 DP destroyed, scaled by `OutsideChartShare`, and gated by the domain's unlock level setting; chart fleets add their item quantity and rarity. Rate: 0.005 per 100 DP destroyed, the same as the weapons.
- Rarity split 74 / 25 / 1 before item rarity, the unique pick, the once-per-save unique rule and the loot alert as for weapons.
- A common or rare drop's base wing is an OP-weighted pick from the non-built-in wings fitted on that battle's destroyed ships and their modules, eligible wings only. No eligible wing, no drop.
- The drop is a hull item stack whose `ItemTraits` carry the base wing id, absorbed into storage when loot is taken; the spec, index entry and record are made on absorption.

## Crafting

- Every crafting item, forge program, corruption outcome and implicit rule the weapons have, through the generalised code. Augmentation stops at 4 modifiers, so it can take a common to rare. The LPC corruption implicit pool `unlocked_lpc_corruption_implicits.csv` lists 15 approved implicits, `implicit` rows scoped `unlocked_lpc` in `item_modifiers.csv`.
- Infused crafting reads the pool's theme tags.
- Disassembly returns feedstock by rarity and removes the LPC; a mounted LPC is refused.
- Changing a mounted LPC's lines can raise its OP cost and push its carrier over its ordnance points; vanilla shows the variant over budget in red, as it does after a weapon's OP line is removed.

## Docs

- `docs.md`: the DRM-unlocked section covers both families.
- `tooltip_wording.md`: "DRM-unlocked LPCs" as a fixed category name beside "DRM-unlocked weapons".
- README and `forum_post.bbcode`: one line for both families.
- zh_CN glossary entry.

## Steps

1. [x] Move and generalise. Built on `unlocked-domain`: module `exiledsector-loadouts`; `UnlockedItemsDomain` with `UnlockedItemsSettings` (switch `exiledSector_unlockedItemsEnabled`, unlock level `exiledSector_unlockedItemDropLevel`, default 1, on the Items tab; strings in `data/strings/exiledSector/loadouts/`); the shared layer in `exiledsector.items.unlocked` (`GameSpecTable`, `SpecRegistry`, `SpecFields`, `PrivateSpecs`, `UnlockedItemIndex`, `UnlockedItem`, `PrivateFitting`, `PrivateMount`, `StrippedMount`, `UnlockedFamilies`, `UnlockedItemCustody`, `UnlockedItemSaves`, `UnlockedItemLoan`, `UnlockedItemTokens`, `UnlockedItems`, `UnlockedItemLootSource`); the weapon fitting is `UnlockedWeaponFitting`. Drops: core `FleetFittings` and `FleetLossTally.fleetFittings`; chart quantity and rarity arrive through `LootSources.fleetLootRules`. The Derelict Forge reaches weapons through `ItemTypeSupport.takesForgePrograms`. The picker kinds are left to step 8, and `UnlockedWeaponReforging` keeps its weapon type until step 10. Original brief: create `exiledsector-loadouts` with `UnlockedItemsDomain` and its switch and drop level setting; move the weapon family (`exiledsector.items.weapon`, its refit UI, `RefitFiltersCompat`, data files and strings) out of Star Charts; build the shared layer (`GameSpecTable` with the generic-type scan, which also fixes RC9; `PrivateSpecs`; `UnlockedItemIndex` reading old weapon entries; `UnlockedItem`; `PrivateFitting` with custody, saves, loan and tokens; the picker kinds); move the weapon drops to every defeated fleet through `FleetLossTally`'s fitted weapons and wings and the core chart loot hook; reach the Derelict Forge programs and chart loot multipliers through core hooks. Weapons behave as before, tests move with them.
2. [x] Private wings: `WingSpecCopier`, the wing `GameSpecTable`, `PrivateSpecs` for wings, hiding tags, exclusions and the never-wrapped rules. Built in `exiledsector.items.lpc`: `WingSpecCopier`, `UnlockedLpcSpecs` (family, hiding tags, index tag "l"), `UnlockedLpcEligibility` with `unlocked_lpc_exclusions.csv`. Built-in-only wings have no API flag, so they are covered by `no_drop`/`no_sell` and by drops reading only non-built-in bays. Private fighters (2026-12-22): `PrivateFighters` makes, registers and names each private wing's fighter variant and hull copy through `WingSpecCopier` and the family's record step; `GameSpecTableLayoutTest` checks the variant table for RC8 and RC10.
3. [x] The LPC item family: type, scope, record, support, definitions, data rules, save alias, custody and save stripping through the wing `PrivateFitting`, the bordered icon, the storage chip. Built: core `ItemType.LPC`, `ModifierScope.LPC`, `DropType.UNLOCKED_LPC`; `UnlockedLpc`, `UnlockedLpcFitting` (bay index keys), `UnlockedLpcCatalogue`, `UnlockedLpcSupport`, `UnlockedLpcDefinitions`, `UnlockedLpcDataRules`, `UnlockedLpcImplicits`, `UnlockedLpcs`. The shared layer gained `UnlockedCatalogue`, `UnlockedItemDrops`, `UnlockedItemReforging`, `UnlockedItemSupport`, `UnlockedDefinitions`, `UnlockedDataRules`, `UnlockedModifierPool`, `SpecRequirements`, `UnlockedModifierCodex` and `UnlockedItemLines`, which the weapon family now uses too.
4. [x] The pool: `lpc_modifiers.csv` with the approved rows once the open wording decisions are settled, the wing conditions, theme tags. Built: `lpc_modifiers.csv` (45 rows), `LpcModifierPool`, `WingCondition` (fighter includes assault), `UnlockedLpcModifier`, `UnlockedLpcEffects`, the codex page `LpcModifierCodex`.
5. [x] Spec lines: engagement range (flat, percent joined with the carrier, carrier weapon range share), refit time, OP cost, the extra fighter. Built in `WingSpecEdit`; the range rescale runs in `UnlockedLpcCombat` after ship and module creation and every half second in combat. The OP line never takes the cost below 1.
6. [x] Strikecraft stat lines through `applyToFighter`, filtered by wing id, and core `StrikecraftLocalMagnitudes` with the tree's strikecraft listeners reading it. Built: `UnlockedLpcCombat` (lines cached per carrier) and `StrikecraftLine`. Instead of a `StrikecraftLocalMagnitudes` class, an LPC line writes the tree effect's dynamic key on the strikecraft's own stats and the core listeners read carrier plus strikecraft through `FighterListenerEffect.strikecraftValue`; `CriticalHits`, `AuraField` and `AffinityStrikecraft` read the strikecraft's own flags.
7. [x] Combat lines, the per-bay replacement give-back, the wing-scoped counts. Built: `WingLossDamageListener` and `WingMarkListener` keep their counts in the wing's custom data; the other combat lines reuse the weapon family's hit lines per fighter weapon. The replacement-rate line was removed, so there is no give-back.
8. [ ] Refit: the fighter picker kind, tabs, lending, pruning, dressing, the appended tooltip lines, bay rings, the Refit Filters check. Partly built: `PickerKind` with `WeaponPickerKind` and `FighterPickerKind`; `UnlockedPicker`, `UnlockedPickerTabs`, `UnlockedPickerRows`, `UnlockedPickerMode` and `UnlockedRefitWatcher` serve both pickers (tabs, lending, pruning, rarity row frames); `RefitFiltersCompat` checks `FighterPickerDialog`; `UnlockedTooltipDresser` dresses the vanilla wing tooltips. Fighter row names are coloured by rarity in `FighterPickerKind.dress`. Left: the bay rings.
9. [x] Drops: the `unlocked_lpc` row, drop type, base wing pick, loot alert. Built: `battle_loot.csv` row, `UnlockedLpcDrops`, `UnlockedItemLootSource` rolling both families, the absorber in `UnlockedItemsDomain`.
10. [x] Crafting, corruption, forge programs and infused crafting for LPCs. Built through the shared `UnlockedItemSupport`, `UnlockedItemReforging` and `UnlockedDataRules`; `chart_forge_programs.csv`, Star Charts `ForgePrograms`, `ForgeCraftingBench` and `StarChartLootSource` take the LPC scope.
11. [ ] Unique LPCs on vanilla wings, each after approval of its lines, name and description.
12. [ ] Docs, README, forum post, glossary. Done: `tooltip_wording.md` category and note, zh_CN glossary entry, settings tooltips. Left: `docs.md`, README and forum post.
