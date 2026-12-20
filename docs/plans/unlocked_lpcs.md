# DRM-unlocked LPCs

A DRM-unlocked LPC is an ordinary fighter LPC whose firmware locks have been stripped, carrying Exiled Sector modifiers. It is the strikecraft sibling of DRM-unlocked weapons (`docs/plans/unlocked_weapons.md`) and follows every decision made there unless this plan says otherwise: any wing the game knows can be the base, the modifiers only change that one wing, common and rare ones carry at most 2 and 4 rolled modifiers, uniques are hand-designed, and they are fitted through the vanilla fighter bay picker, which gets the same Standard / Unlocked toggle as the weapon picker.

"Unlocked LPC" is the short form in this plan and in code names.

Status: draft 2026-12-20, plan and engine groundwork only, on the `unlocked-lpcs` branch.

## Decisions

- Both families belong to one new feature domain, DRM-unlocked items, with its own LunaLib switch (`DomainSwitch`, `ExiledSectorDomain`), not the Star Charts switch. Its module depends on core only. Star Charts pieces that touch the families (the Derelict Forge programs, chart item quantity and rarity) reach them through core hooks.
- Name "DRM-unlocked LPC", "unlocked LPC" for short.
- Rarity, crafting, corruption, disassembly, storage, custody, save-time stripping of private ids, the refit toggle, theme tags and infused crafting work exactly as for the weapons. Engrams leave both families out for now.
- Common LPCs hold at most 2 modifiers and rare ones at most 4, 1 / 2 a side; a drop rolls 1-2 or 3-4. Uniques are hand-designed on vanilla wings only, each with a fixed base wing, a name and up to 6 fixed lines.
- Every modifier affects only the wing it is on: the wing spec itself or strikecraft launched from that wing. Nothing touches the carrier, its other wings or the fleet.
- "Increased" lines join the increases already applying to that wing in the same additive stage; "less" lines are their own multiplier. For strikecraft body and weapon lines that comes for free: they are percent modifiers on each launched strikecraft's own stats, where the carrier's skill tree, vanilla skills and hull mods put theirs.
- Drops: like the weapons, from every defeated fleet the way hull items drop (per 100 DP destroyed, scaled by `OutsideChartShare`, behind an unlock level setting of the domain's own), with chart item quantity and rarity applied to chart fleets. A common or rare drop's base wing is picked from the wings fitted on the destroyed ships, weighted by OP cost. No market stock, no NPC use.
- Unmounted LPCs live in Exiled Sector storage. A mounted LPC can't be disassembled, crafted on or fed to a forge program, as with weapons.
- An LPC's icon is the base wing's own fighter sprite inside the rarity border, as the weapon icon is the base weapon's turret sprite.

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
- `getVariant()` resolves the fighter variant through `SpecStore` from `variantId` on every call; the spec holds no variant object. A private wing therefore shares the base wing's fighter variant and hull, and its fighters are the base fighters. The extra fighter needs nothing but `setNumFighters`, and combat can't key on the fighter's variant or hull id, only on its wing.
- `getWingName()` is the fighter hull's name plus " Wing", read through the variant, so the spec has no name of its own to change (see Names and tooltip).
- Combat: each launch bay (`combat.entities.ship.oOOO.C` in RC10) holds the `FighterWingSpec` object it was built with, and creates the wing's combat `FleetMember` from `spec.getId()`, so `FighterWingAPI.getWingId()` and `getSpec()` return the private id and spec, and `getSourceShip()` the carrier. `fighter.getWing()` is already set when `applyEffectsToFighterSpawnedByShip` runs (the tree's role-gated effects rely on this). Listeners and spawn effects filter on `fighter.getWing().getWingId()`.
- The wing reads its spec live: `FighterWingAPI.getRange()` is `spec.getRange()` through the carrier's `getFighterWingRange()` StatBonus on every call; the bay reads `getRefitTime()` times the carrier's `getFighterRefitTimeMult()` at each replacement and `getNumFighters()` for the initial launch, the fast-replacement count, the "missing fighters" count and the replacement rate's drop. `getOpCost(stats)` applies the carrier's per-role cost mods and `CombatListenerUtil.getFighterOPCost` to the spec's `opCost`, rounds and floors at 0, and is what the refit screen, the picker's greyed-out check and the variant's OP total all read. Spec edits therefore show everywhere with no patching.
- `setNumFighters` before combat is safe: the combat wing's `FleetMemberStatus` is sized from it when the wing spawns, and campaign code only reads it for crew, value and deployment numbers. It must never change mid-combat. `FighterWingFormation` places members by index with fixed offsets: DIAMOND holds 9, BOX 12, V and CLAW grow by formula; a member past the end sits on the leader's position. No vanilla wing reaches those limits with one extra fighter.
- Replacement rate is per bay (`getCurrRate`, falling by 0.01 per second times the carrier's `replacement_rate_decrease_mult` while that bay is rebuilding fighters), and the ship uses the average of its bays (`SHARED_RATE` is on). A per-wing cut to the rate lost is a give-back on that one bay: each half second, add back the share of that bay's drop the line removes.
- Picker: `com.fs.starfarer.coreui.refit.FighterPickerDialog`, the same readable name in all three builds, extends the same dialog base class as `WeaponPickerDialog` and builds its list in the same `coreui.oo00` grid list (1 column, 375 x 75 rows, 3 px pad). Public members: `updateUI()` (the build, also run by the constructor), `notifyFilterChanged()`, `updateYPosition()`, `getInnerPanel()`, `getWingIndex()`, `getSlotButton()`, `getPickedFighterSpec()`, `getPickedFighterInfo()`, `actionPerformed(..)` and the static `getCombinedAvailable(cargo, coreUi, entity)`. Rows come from player cargo chips (and market submarkets), so lent tokens appear exactly as lent weapon tokens do. Each row button's custom data is the `FighterPickerDialog.o` entry, an `AutofitPlugin.AvailableFighter` with public `spec`, `source` and `quantity`, which is simpler to read than the weapon row's renderer. The dialog's height is its second declared float (width is the first), found by value as the weapon picker's is.
- Refit Filters 4.0.0 patches `FighterPickerDialog` the same way as the weapon picker (`FighterPickerPatch`): its filter runs on vanilla's filter step and reads `AvailableFighter.getWingSpec()`, its sort and search run after vanilla's sort, its panels are added after `updateUI()` with their height added to vanilla's filter bar height, `updateYPosition()` pins the top, and it narrows the dialog by 5 px after every build. So pruning after the build, tabs on the right edge and the resize work as on the weapon picker, and its filters and search apply to unlocked rows unchanged.
- Tooltip: `CargoTooltipFactory`'s wing tooltip has no spec-driven text block like the weapon's custom primary text. Its text is the fighter hull's name, design type, the first paragraph (up to the first line break) of the hull's description, the stats grid and the fighter weapons. The modifier list therefore can't ride on the spec (see Names and tooltip).
- Every member used is in the RC8 API: `FighterWingSpecAPI` setters (`setNumFighters`, `setRange`, `setRefitTime`, `setOpCost`, `setAttackRunRange`, `addTag`), `FighterWingAPI.getWingId/getSpec/getSourceShip`, `FighterLaunchBayAPI.getWing/getCurrRate/setCurrRate`, `ShipHullSpecAPI.setHullName/setDescriptionId`, `ShipVariantAPI.clone/setHullSpecAPI/setHullVariantId`, `Description` and `SettingsAPI.putSpec`.

## Shared private-spec layer

The weapon family's private-spec code is generalised once, in the new domain module, and both families use it. Nothing is copied.

- Module `exiledsector-unlocked` (jar `ExiledSector-Unlocked.jar`, listed by hand in `mod_info.json`), depending on core only, with `UnlockedItemsDomain` as its `ExiledSectorDomain` and `DomainSwitch` (on by default). Packages: `exiledsector.items.unlocked` for the shared layer, `exiledsector.items.weapon` for weapons, `exiledsector.items.lpc` for LPCs, `exiledsector.ui.refit` for the two pickers' shared watcher and tabs. Tests mirror them.
- `GameSpecTable<S>` finds a game spec table by the generic value type of a static map in `com.fs.starfarer.loading` and puts into it. `WeaponSpecRegistry` and a new `WingSpecRegistry` are two instances; a variant table instance follows only if uniques get private fighter variants (open decision 4).
- `PrivateSpecFamily<S, R>` holds what `UnlockedWeaponSpecs` does today for one family: id prefix, hiding tags, the copier, `register`, `track`, `rebuild`, `rebuildAll` and the `InjectionGuard`. `WeaponSpecCopier` and a new `WingSpecCopier` are its copiers.
- `UnlockedItemIndex` replaces `UnlockedWeaponIndex`: one index in `saves/common`, each entry tagged with its family (`w` or `l`), the uid and the base id. Old weapon entries without a tag read as weapons, so the existing index file needs no migration; the file name stays.
- `UnlockedItem` is the shared record base: base id, uid, the ship last found on and its stripped mounts. `UnlockedWeapon` and `UnlockedLpc` extend it and keep their save aliases.
- Custody, save stripping, loan and tokens go through one `PrivateFitting` per family: how to find its ids on a variant (weapon slots, or the wing list), clear one, swap it for the base id and back, and whether a cargo stack is its token. `UnlockedWeaponCustody`, `UnlockedWeaponSaves`, `UnlockedWeaponLoan` and `UnlockedWeaponTokens` become `UnlockedItemCustody`, `UnlockedItemSaves`, `UnlockedItemLoan` and `UnlockedItemTokens` over both fittings. `WeaponMount` and a new `WingMount` (ship id, variant, wing index) are the two mount records.
- Drops: core's `FleetLossTally` records each destroyed fleet's fitted weapon ids and non-built-in wing ids beside its DP, so the domain's loot source picks base weapons and base wings from any defeated fleet, chart or not. `UnlockedWeaponDrops` becomes `UnlockedItemDrops` with a per-family base pick. Chart fleets add their item quantity and rarity through the existing chart loot ledger, which reaches the domain through a core hook, not a module dependency.
- Picker: the watcher, the tabs panel, the pruning and the resize take a `PickerKind` (dialog class, how to read a row's spec id, how to count what fits). The weapon picker's slot fit test and the fighter picker's "any non-built-in bay" test are the two kinds.
- Crafting and corruption: `UnlockedWeaponReforging`, the corruption outcome list and the nanoswarm extension take the item type as a parameter. The Derelict Forge programs list item types in `chart_forge_programs.csv`; the forge bench finds which item types it may take through `ItemTypeSupport`, so Star Charts never imports the domain.

## Item family

- `ItemType.LPC` and `ModifierScope.LPC` (id `unlocked_lpc`), `UnlockedLpc`, `UnlockedLpcSupport` (fixed rarity and limits per definition), `UnlockedLpcDefinitions` with `unique_lpcs.csv` (id, name, base wing id, description, `lines`, sources, drop weight), data rules, `ModifierEffects` through `ItemEffects.register`, an LPCs chip in `ItemStorageFilter` on the crafting and market benches, and "Mounted on {ship}" in item storage.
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

Approved from the user's "Strikecraft" sheet. "a-b" is a rolled range, a single number is fixed, "N=2, M=10" are fixed parameters; lines with M, R, S or X keep the source effect's other constants. Weights are on the hull item scale. Kind is spec (wing spec), stat (strikecraft stats at launch) or combat (listener). Wording is as approved; open decision 1 covers the tooltip wording rules.

Prefixes

| Line | Value | Weight | Requires | Kind | Reuses |
|---|---|---|---|---|---|
| N% increased fighter weapon damage | 5-10 | 500 |  | stat | `FIGHTER_WEAPON_DAMAGE_PERCENT` |
| N% increased fighter weapon damage to shields | 7-12 | 750 |  | stat | `getDamageToTargetShieldsMult` percent |
| N% increased fighter weapon damage to armor | 7-12 | 750 |  | combat | the weapon family's damage-to-armor line |
| N% increased fighter weapon damage to hull | 7-12 | 750 |  | stat | `getDamageToTargetHullMult` percent |
| N% increased fighter weapon damage to missiles and fighters | 7-12 | 750 | not bomber | stat | `getDamageToMissiles`, `getDamageToFighters` percent |
| N% increased fighter weapon rate of fire | 4-6 | 500 |  | stat | `FIGHTER_RATE_OF_FIRE_PERCENT` |
| N% increased fighter weapon range | 5-10 | 500 |  | stat | `FIGHTER_WEAPON_RANGE_PERCENT` |
| N% increased fighter top speed | 5-10 | 750 |  | stat | `FIGHTER_TOP_SPEED_PERCENT` |
| N% increased fighter maneuverability | 10-20 | 500 |  | stat | acceleration, deceleration, turn rate and turn acceleration percent |
| N% increased fighter armor | 10-20 | 750 |  | stat | `FIGHTER_ARMOR_PERCENT` |
| N% increased fighter hull | 10-20 | 750 |  | stat | hull bonus percent, hit points rescaled |
| N% less damage taken by fighter shields | 5-10 | 250 | shields | stat | shield damage taken mult |
| +N% to critical strike chance | 2-4 | 500 |  | stat | `FIGHTER_CRITICAL_STRIKE_CHANCE_FLAT` |
| N% increased critical strike chance | 10-15 | 500 |  | stat | `FIGHTER_CRITICAL_STRIKE_CHANCE_PERCENT` |
| N% increased weapon damage for every allied strikecraft within R su, up to a maximum of M% | N=2, M=10 | 250 |  | combat | `STRIKECRAFT_WEAPON_DAMAGE_PERCENT_PER_NEARBY_STRIKECRAFT` |
| Each hit marks the enemy ship it hits, which then takes N% increased damage from this wing for each mark, up to a maximum of M% | N=2, M=10 | 50 |  | combat | `HARDLIGHT_MARKING_*` |
| N% increased damage for each strikecraft of this wing lost in the last M seconds, up to a maximum of X% | N=5, M=15 | 250 |  | combat | `STRIKECRAFT_DAMAGE_PER_LOST_STRIKECRAFT_PERCENT` |
| N% chance for energy projectile hits to trigger a rift explosion | 10 | 25 | energy | combat | `STRIKECRAFT_RIFT_STRIKE_CHANCE_PERCENT` |
| Every fourth hit deals N% increased damage | 16 | 250 |  | combat | the weapon family's every-fourth-hit line, per fighter weapon |

Suffixes

| Line | Value | Weight | Requires | Kind | Reuses |
|---|---|---|---|---|---|
| +N to engagement range | 200-400 | 750 |  | spec | `setRange` |
| N% increased engagement range | 10-15 | 500 |  | spec | `setRange`, joined with the carrier's increases |
| N% less refit time | 5-10 | 750 |  | spec | `setRefitTime` |
| -N to ordnance point cost | 1-3 | 50 |  | spec | `setOpCost`, floored at 0 |
| N% less damage taken by fighters | 5-10 | 500 |  | stat | `FIGHTER_DAMAGE_TAKEN_MULT` |
| N% increased bomb and missile speed | 8-12 | 250 | bomber | stat | missile max speed and acceleration percent |
| Fighter weapons deal N% of their damage as additional EMP damage | 5-8 | 250 |  | combat | `STRIKECRAFT_EMP_DAMAGE_PERCENT` |
| Fighter hits on enemy armor burn it for N% of the hit's damage over M seconds | 3-5 | 250 |  | combat | `ARMOR_BURN_DAMAGE_PERCENT` |
| One additional fighter in the wing | 1 | 25 |  | spec | `setNumFighters` |
| +N to fighter armor | 40-80 | 250 |  | stat | armor flat, grid rescaled |
| N% less shield damage taken by fighters | 5-10 | 250 |  | stat | shield damage taken mult |
| N% of weapon damage converted to Energy damage | 100 | 50 |  | combat | core `HitConversions` |
| N% of weapon damage converted to Fragmentation damage | 100 | 100 |  | combat | core `HitConversions` |
| N% of weapon damage converted to High Explosive damage | 100 | 50 |  | combat | core `HitConversions` |
| N% of weapon damage converted to Kinetic damage | 100 | 50 |  | combat | core `HitConversions` |
| N% of weapon damage converted to EMP damage | 100 | 100 |  | combat | the weapon family's EMP conversion |
| +N% to critical strike multiplier | 5-10 | 500 |  | stat | `FIGHTER_CRITICAL_STRIKE_MULTIPLIER_FLAT` |
| Strikecraft burst when destroyed, dealing N fragmentation damage to enemy ships and strikecraft within R su | 100-150 | 250 |  | combat | `STRIKECRAFT_DEATH_BURST_DAMAGE_FLAT` |
| When a strikecraft of this wing takes a hit smaller than its max hull or flux, N% of that damage is shared across its wing | 100 | 50 |  | combat | `FIGHTER_WING_SHARED_DAMAGE_PERCENT` |
| N% less damage taken for every living strikecraft of this wing out in space, up to a maximum of M% less | 1-2 | 500 |  | combat | `FIGHTER_WING_DAMAGE_TAKEN_MULT_PER_FIGHTER` |
| N% reduced replacement rate lost when this wing's strikecraft are replaced | 4-6 | 500 |  | combat | own: per-bay give-back |
| Gains N% of the carrier's increased weapon damage and rate of fire at launch | 25-35 | 250 |  | stat | `STRIKECRAFT_SHARE_OF_CARRIER_WEAPON_BONUSES_PERCENT` |
| Affected by the carrier's auras at any distance | - | 50 |  | combat | `AURAS_COVER_OWN_STRIKECRAFT_AT_ANY_DISTANCE` |
| Critical strike chance and critical strike multiplier equal to the carrier's | - | 50 |  | stat | `STRIKECRAFT_CRITICAL_STRIKES_EQUAL_TO_CARRIER` |
| Gains all of the carrier's non-logistics affinity bonuses | - | 25 |  | stat | `STRIKECRAFT_GAIN_AFFINITY_BONUSES` |
| Increases and reductions to the carrier's ballistic and energy weapon range also apply to this wing's engagement range at N% of their value | 50 | 50 |  | spec | `FIGHTER_ENGAGEMENT_RANGE_FROM_WEAPON_RANGE_PERCENT`, through `setRange` |
| Ships hit have N% less top speed for M seconds | 5-10 | 250 | bomber | combat | `MISSILE_SNARE_TOP_SPEED_MULT` |
| Deals N% of its damage as additional fragmentation damage | 10-15 | 250 |  | combat | the weapon family's added damage line |

## Names and tooltip

- Common and rare LPCs keep the base wing's name. The wing name comes from the fighter hull through the variant id, so a unique can't rename the spec alone.
- The modifier list has no vanilla text block to ride on. The refit screen is the only place a mounted or lent LPC shows a vanilla wing tooltip (the picker rows, the "Currently installed" row and the bay hover); the loot screen, item storage and the benches already draw our own item tooltip. So the refit watcher that dresses the picker rows also appends "DRM-unlocked" with the rarity, the implicits and one line per modifier to those vanilla wing tooltips, through the tooltip's before-showing hook, and does the same for the bay button tooltips on the ship display. If that hook can't be reached, the lines are still on the item tooltip in storage. The alternative is open decision 4.

## Refit screen

- The fighter bay picker gets the same Standard / Unlocked tabs on its right edge, sharing the weapon picker's watcher, tabs panel, remembered choice, lending, pruning, resize and dressing (see Shared private-spec layer). Vanilla's Interceptors, Fighters, Bombers and Owned chips still apply.
- The Unlocked tab counts the stored LPCs and is disabled at zero. Every stored LPC fits any non-built-in bay; vanilla greys out rows the ship can't afford.
- A bay holding an unlocked LPC gets the rarity ring on the ship display.
- Refit Filters' compat target adds `FighterPickerDialog`'s `notifyFilterChanged`, `updateYPosition`, `getInnerPanel` and `getSlotButton` to its method check.

## Drops

- An `unlocked_lpc` row in `battle_loot.csv` and `DropType.UNLOCKED_LPC`, rolled by the domain's loot source for every defeated fleet beside the weapon row, per 100 DP destroyed, scaled by `OutsideChartShare`, and gated by the domain's unlock level setting; chart fleets add their item quantity and rarity. Starting rate: half the weapon rate, since a fleet fits far fewer wings than weapons.
- Rarity split 70 / 25 / 5 before item rarity, the unique pick and the loot alert as for weapons.
- A common or rare drop's base wing is an OP-weighted pick from the non-built-in wings fitted on that battle's destroyed ships and their modules, eligible wings only. No eligible wing, no drop.
- The drop is a hull item stack whose `ItemTraits` carry the base wing id, absorbed into storage when loot is taken; the spec, index entry and record are made on absorption.

## Crafting

- Every crafting item, forge program, corruption outcome and implicit rule the weapons have, through the generalised code. Augmentation stops at the rarity's cap. An LPC corruption implicit pool `unlocked_lpc_corruption_implicits.csv` starts empty, as the weapons' does.
- Infused crafting reads the pool's theme tags. Engrams leave LPCs out for now.
- Disassembly returns feedstock by rarity and removes the LPC; a mounted LPC is refused.
- Changing a mounted LPC's lines can raise its OP cost and push its carrier over its ordnance points; vanilla shows the variant over budget in red, as it does after a weapon's OP line is removed.

## Docs

- `docs.md`: the DRM-unlocked section covers both families.
- `tooltip_wording.md`: "DRM-unlocked LPCs" as a fixed category name beside "DRM-unlocked weapons".
- README and `forum_post.bbcode`: one line for both families.
- zh_CN glossary entry.

## Open decisions

1. Wording against `tooltip_wording.md`, which says "fighter" only ever means the fighter role and strikecraft in general are "strikecraft". Most approved lines say "fighter" for every strikecraft of the wing ("fighter weapon damage", "fighter armor", "damage taken by fighters"). Suggested: "strikecraft" throughout ("N% increased strikecraft weapon damage", "+N to strikecraft armor"), keeping "fighter" only in "One additional fighter in the wing" if wanted. Also "shield damage taken" is written "damage taken by shields" there.
2. Duplicate line: the prefix "N% less damage taken by fighter shields" (shields) and the suffix "N% less shield damage taken by fighters" (no condition) are the same effect. Drop one, or give the suffix the shields condition too.
3. "N% increased damage for each strikecraft of this wing lost in the last M seconds, up to a maximum of X%": X has no value. The source effect caps at a number of strikecraft, not a percent. Suggested X = 15% (3 strikecraft).
4. Uniques' names and the tooltip. A unique can only show its own name in vanilla UI through a private fighter variant: a clone of the base variant with a copied hull spec renamed and given a private description id, registered in the variant table (`static Map<String, HullVariantSpec>`, found the same way) with a `Description` put through `SettingsAPI.putSpec`. That would also carry the modifier list in the description, but only as one plain paragraph, since the tooltip prints the description's first paragraph without highlights. Recommended: no private variants; uniques keep the base wing's name in vanilla rows (with the unique name in the appended tooltip lines and our own item tooltip), and the modifier list is appended to the refit tooltips as described above.
5. The extra fighter. Wing OP cost scales with fighter count, so "One additional fighter in the wing" could raise OP by the per-fighter cost (base OP / fighters, rounded up), or stay free. Only one droppable vanilla wing has a single fighter (Cobra, 15 OP), where the line doubles the wing. Options: free everywhere; OP rise by the per-fighter cost everywhere; or kept off single-fighter wings (a `not single` condition).
6. "-N to ordnance point cost" with 1-3 takes a 2 OP Talon or a 5 OP Wasp to near nothing and is minor on a 20 OP Trident. Options: keep the flat 1-3; scale it by the base wing's OP (for example 1 / 2 / 3 for wings below 8, 8-14 and 15 or more OP); or make it a percent, "N% less ordnance point cost".
7. Support wings have an engagement range of 0 and stay with the carrier. "+N to engagement range", "N% increased engagement range" and the carrier weapon range share either do nothing on them or turn them into wings that leave the carrier. Suggested `not support` on all three.
8. "N% reduced replacement rate lost when this wing's strikecraft are replaced": "reduced" means it joins the carrier's own reductions, but the carrier's stat is ship-wide. It can still be built that way (the bay gives back N / (100 + carrier%) of its loss), or worded "less" as its own multiplier, which is simpler. Vanilla loses rate while the bay is rebuilding, not per strikecraft replaced; "while this wing's strikecraft are being replaced" is closer.
9. "Critical strike chance and critical strike multiplier equal to the carrier's" replaces the strikecraft's own critical stats, so the LPC's own critical strike lines do nothing beside it. Keep (the roll is rare), or have the wing's own critical lines add on top of the carrier's values.
10. "N% increased engagement range" and the carrier weapon range share join the carrier's increases by rescaling the spec against the carrier's engagement range percent, refreshed in combat every half second. The alternative is the weapon family's exception for spec-only lines: let them multiply with the carrier's increases.

## Steps

1. [ ] Move and generalise. After `unlocked-weapons-decisions` lands: create `exiledsector-unlocked` with `UnlockedItemsDomain` and its switch and drop level setting; move the weapon family (`exiledsector.items.weapon`, its refit UI, `RefitFiltersCompat`, data files and strings) out of Star Charts; build the shared layer (`GameSpecTable` with the generic-type scan, which also fixes RC9; `PrivateSpecFamily`; `UnlockedItemIndex` reading old weapon entries; `UnlockedItem`; `PrivateFitting` with custody, saves, loan and tokens; the picker kinds); move the weapon drops to every defeated fleet through `FleetLossTally`'s fitted weapons and wings and the core chart loot hook; reach the Derelict Forge programs and chart loot multipliers through core hooks. Weapons behave as before, tests move with them.
2. [ ] Private wings: `WingSpecCopier`, the wing `GameSpecTable`, `PrivateSpecFamily` for wings, hiding tags, exclusions and the never-wrapped rules.
3. [ ] The LPC item family: type, scope, record, support, definitions, data rules, save alias, custody and save stripping through the wing `PrivateFitting`, the bordered icon, the storage chip.
4. [ ] The pool: `lpc_modifiers.csv` with the approved rows once the open wording decisions are settled, the wing conditions, theme tags.
5. [ ] Spec lines: engagement range (flat, percent joined with the carrier, carrier weapon range share), refit time, OP cost, the extra fighter.
6. [ ] Strikecraft stat lines through `applyToFighter`, filtered by wing id, and core `StrikecraftLocalMagnitudes` with the tree's strikecraft listeners reading it.
7. [ ] Combat lines, the per-bay replacement give-back, the wing-scoped counts.
8. [ ] Refit: the fighter picker kind, tabs, lending, pruning, dressing, the appended tooltip lines, bay rings, the Refit Filters check.
9. [ ] Drops: the `unlocked_lpc` row, drop type, base wing pick, loot alert.
10. [ ] Crafting, corruption, forge programs and infused crafting for LPCs.
11. [ ] Unique LPCs on vanilla wings, each after approval of its lines, name and description.
12. [ ] Docs, README, forum post, glossary.
