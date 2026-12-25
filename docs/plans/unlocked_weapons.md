# DRM-unlocked weapons

Star Chart fleets rarely drop a DRM-unlocked weapon: an ordinary weapon whose firmware locks have been stripped, carrying Exiled Sector modifiers. It is a wrapper around the weapon: any weapon the game knows, other mods' weapons included, can be the base, and the modifiers only change that one weapon. Common and rare ones carry at most 2 and 4 rolled modifiers, uniques are hand-designed, none of them stack, and they are fitted through the vanilla refit screen, which is patched so they stand out.

"Unlocked weapon" is the short form in this plan and in code names.

Status: approved 2026-12-20, being built on the `unlocked-weapons` branch.

## Decisions

- Own domain. The family belongs to the DRM-unlocked weapons and LPCs domain (`exiledsector-loadouts`, `UnlockedItemsDomain`) and its own switch. They drop from every defeated fleet like hull items, gated by the domain's own unlock level. No market stock, no NPC use (bosses included), no biome modifiers in the first version.
- Rarity follows the modifier count, as for hull items: 2 or fewer is common, 3-4 is rare. Crafting items can raise a common to rare by adding modifiers and lower a rare to common by removing them; uniques stay unique. Rare weapons should still be very rare in general.
- A weapon holds at most 4 modifiers, 2 a side. A common drop rolls 1-2 and a rare drop 3-4.
- Uniques are hand-designed: each is its own definition with a fixed base weapon, a name and up to 6 fixed lines, like unique hull items. They roll nothing from the pools. The first version builds uniques on vanilla weapons only, and there is no promise of a unique for every weapon.
- Every modifier affects only the weapon it is on. Nothing touches the ship, other weapons or the fleet, with one exception: affinity lines. Affinity is a ship-level stat with no meaning for one weapon, so a mounted weapon carrying one raises its ship's affinity, only while mounted and while the DRM-unlocked domain is on. The lines reuse the tree's flat affinity effects through a per-ship effect source (`UnlockedWeaponAffinity`), so they add to the tree's flat affinity before the ordered affinity effects (increased Low Tech affinity, the s-mod bonus, lowest-as-highest, exchanges).
- The modifiers come from one pool of prefixes and suffixes. A line that only suits some weapons names what it requires of the base weapon (missile, ammo, charge-up and so on), and a weapon that fails a requirement never rolls that line.
- Every modifier value is written per weapon size, small/medium/large, the way hull item modifiers are written per hull size, and rolls a range at each size unless a row says it is fixed.
- A weapon's "increased" lines join the ship's increases to the same stat for that weapon (see Modifier effects); flat "+N" lines add to the flat sum. A raise reads "increased", never "more"; a cut reads "less" (recoil, flux cost to fire) and is its own multiplier.
- An unlocked weapon starts with no implicit modifier. Corruption can add implicits.
- Common and rare weapons are named "Modified <base weapon name>". A unique shows its own name with the base weapon's name beneath it.
- Every unlocked weapon's icon has a rarity border like a hull item's, on the loot screen, in item storage and on the benches, so it never reads as an ordinary weapon.
- An unlocked weapon is one weapon. It mounts in one slot, costs the base weapon's ordnance points unless a modifier changes that, and obeys the base weapon's mount type and size. A ship may mount any number of them.
- Unmounted unlocked weapons live in Exiled Sector storage, not in vanilla cargo. A dropped one is absorbed from the loot cargo when loot is taken, exactly as hull items are, and a weapon taken off a ship goes back to storage.
- Crafting follows the hull item rules. The crafting bench and the market crafting bench get a Weapons category filter.
- Disassembly returns feedstock only.
- "-N to ordnance point cost" never takes a weapon below 1 OP, and never raises one whose base cost is already below 1.
- Refraction falls off by 20% a hop whenever the weapon has a refraction line (shield, or armor and hull) or the ship has the refraction falloff node. It is one falloff, never compounded: a weapon line on a ship with the node still falls off once. Both refraction lines say so. The 20% is `OnHitSkillEffect.REFRACTION_FALLOFF_PERCENT`, and a data test holds every falloff node in `skill_types.json` to it, since the node data lives in the skill tree module.
- A common or rare drop takes its base weapon from the weapons mounted on the ships each defeated fleet lost in that battle, so it is always something the player just fought and other mods' weapons arrive without any list. Uniques drop the way unique hull items do.

## How a wrapped weapon exists in the game

The engine identifies a weapon only by its spec id, in cargo and in variants alike, and has nowhere to hang per-instance data. So each unlocked weapon gets its own weapon spec: a copy of the base weapon's spec registered under a private id in the game's weapon table (`BaseWeaponSpec.clone()` is public; `SettingsAPI.putSpec` turned out not to reach weapons, see Engine findings). From then on vanilla does all the handling:

- A slot holding it is an ordinary variant entry, so combat, the fleet screen, stripping and ship storage work with no code of ours.
- Wherever it does appear as a cargo stack (while the refit picker shows the unlocked list) it is a stack of one that can never merge, because no other weapon shares its id.
- Its tooltip, range ring, OP cost and AI behaviour read the private spec, so modifiers that edit the spec show up everywhere for free.

The modifiers, rarity, base weapon id and frozen name live in an item record (`Item` subclass) in `ItemStore`, beside the hull items. The record is the truth and never leaves the store: the spec is rebuilt from it, and a weapon is "stored" when its id is mounted on none of the player's ships. Weapon stacks with a private id are only tokens. An absorber (`ItemStore.absorbStacksWith`) removes them from player cargo wherever hull item stacks are absorbed, and a private id mounted twice, or mounted on a ship the player no longer owns, is cleared by the custody pass. So a token can be lost or copied by any vanilla path without the weapon being lost or duplicated.

Considered and rejected: keeping the weapon as a special item in the mod's storage and binding it to a slot that holds the plain base weapon. Vanilla hands the base weapon back to cargo whenever the slot is cleared, stripped, autofitted or reverted, and every one of those paths would need reconciling against duplication.

### Spec ids and loading

- The id is `exiledSector_weapon_<uid>` with a random uid stored on the record. Store ids (`socketable_N`) count per save and would collide between saves.
- The spec must exist before a save that names it is read. Spec lookups throw on an unknown id (`SpecStore`), and nothing of ours runs before deserialisation. So an index file in `saves/common` lists every uid with its base weapon id, and `onApplicationLoad` registers a plain copy for each entry.
- `onGameLoad` then resets each owned weapon's spec to the base weapon's values and applies its record's modifiers. The same uid in an older save of the same campaign simply gets that save's modifiers.
- No private id is written by our own saves: before each save every private id on a player-owned ship, module, stored or mothballed ship and saved ship design is swapped for its base weapon id, the record notes the ship (or design), module slot and weapon slot, lent tokens are taken out of every cargo, and private ids on ships the player no longer owns are cleared. After the save, after a failed save and on game load the records put the private ids back; a record whose spec can't be registered, whose ship is gone or whose slot no longer holds the base weapon leaves the base weapon in the slot and goes to storage. On game load the specs are registered from the records too.
- The index stays as the fallback: other mods keep copies of fleet members and variants in the save that we can't reach (Nexerelin insurance claims, Industrial Evolution courier contracts, split-fleet loadouts and orbital works jobs, Random Assortment of Things' Abyssal encounter member), and saves from before the stripping still name private ids.
- The index is appended to at the drop and never pruned, because an older save may still name the id. Entries are a uid and a weapon id; it rolls over into a second file before the common-file size limit.
- An entry whose base weapon no longer exists is skipped, which fails the same way removing that weapon's mod already does.
- The private specs are tagged so nothing else picks them up: hidden from the codex, no drop, no blueprint drop, not sold by default market stock.

### What the spec copy can and cannot carry

- `clone()` is shallow (see Engine findings). The tag set, the derived stats and the projectile spec it shares with the base weapon are copied too, so editing any of them on the copy leaves the base weapon alone.
- The id field is a private obfuscated string; it is set by reflection and verified through `getWeaponId()`. A failure disables the family through `InjectionGuard` and drops nothing.
- Other mods' scripts that compare weapon ids (a hull mod that buffs one named weapon, MagicLib tables keyed by id) will not recognise the copy. Scripts attached through the spec (every-frame and on-hit classes) are copied and keep working. A mergeable `unlocked_weapon_exclusions.csv` lists weapon ids that must never be wrapped, and weapons with the SYSTEM hint, decorative weapons and `no_drop` weapons are never wrapped.
- Variants the player saves from the refit screen can name a private id; they are stripped before each save and restored after it like ships.

### Engine findings (step 1)

Decompiled from 0.98.5a-RC10 and checked against 0.98a-RC8, which has the same structure under other obfuscated names.

- `BaseWeaponSpec.clone()` calls `Object.clone()` and then copies only the six fire offset and angle lists (the `Vector2f` entries inside stay shared, and nothing writes to them) and the two hint `EnumSet`s. Shared with the base weapon: the tag set (`addTag` on a plain clone tags the base weapon too), the derived stats object (DPS, flux per damage, burst and the other numbers the tooltip prints, computed once at load and never again; it also points back at its spec) and the cached autofit category. The projectile subclass deep-copies its muzzle flash and smoke specs but shares the projectile or missile spec, whose own public `clone()` copies its damage and explosion specs. The beam subclass copies its collision class set. `WeaponSpecCopier` replaces the tag set, the derived stats (with the back-pointer moved to the copy) and the projectile spec on every copy.
- The id is a private `String` field set only by the constructor. The copier finds the field holding the very same string object as `getWeaponId()`, writes the new id, keeps it only if `getWeaponId()` then returns it, and otherwise restores the field and tries the next.
- `SettingsAPI.putSpec` puts into a generic per-class table that weapon lookups never read: `getWeaponSpec`, `getAllWeaponSpecs`, variants and cargo stacks all go through the weapon table class `com.fs.starfarer.loading.Q` (the same class name in RC8 and RC10, other method names). `GameWeaponSpecRegistry` writes the private copy into that class's static id-to-spec map, found as the static map that holds the first weapon spec under its own id. If the class or the map is missing the family disables itself through `InjectionGuard`.
- An unknown weapon id in a cargo stack throws while the save is read, because `CargoItemStack.readResolve` looks the spec up. A variant naming one loads, then throws at the first spec lookup (OP cost, stats, combat). So the index registering at `onApplicationLoad` is required, not a precaution.
- Variants saved from the refit screen during a campaign go into the save (`SavedVariantData`, reached through the sector's `getSavedVariantData().getVariantMap()`), so they are stripped with the ships. Mission variant files in `saves/missions` are read at application load inside a try block that logs and skips any variant naming an unknown weapon, so no stripping is needed.
- The mod `beforeGameSave` loop runs outside the save's try block, so an exception there escapes the save; the strip catches everything. Vanilla nulls industry supply and demand before mod `beforeGameSave`, so the strip reads submarket cargo with `getCargoNullOk` and never advances markets. Fleet members run `updateStats` while the save is read and again on the player fleet after `onGameLoad`; a swapped base weapon is a valid id at both points.
- `getAllWeaponSpecs` skips weapons with the SYSTEM hint or type but would list a private copy, and `getActuallyAllWeaponSpecs` lists everything, so the hiding tags are needed.
- Tooltip: `CargoTooltipFactory` prints `getCustomPrimary()` after the primary stats grid with a 10 pixel gap, wrapped to the tooltip width, in the default text colour with one highlight colour (`Misc.getHighlightColor()`) for every highlight; the highlights are `getCustomPrimaryHL()` split on `|` and trimmed, and `setCustomPrimaryHL` turns `{x}` into a multiplication sign. The custom ancillary text renders the same way below the "Ancillary data" heading. Both pass through `String.format`, so `%` must be written `%%`. The DPS and flux lines read `getDerivedStats()`, so a spec modifier that changes damage, fire rate or flux cost must update the copy's derived stats too.
- Missile maneuverability requires only `missile`; there is no guided condition.
- Common files: one `writeTextFileToCommon` call takes at most 1,048,576 characters, and a session at most 524,288,000 in all. The index rolls over at 1,000,000 characters.
## Item family

- A new `ItemType.WEAPON` and `ModifierScope.WEAPON`, with the item class, support, definitions, store and effects in `exiledsector.items.weapon` in the `exiledsector-loadouts` module. Tests mirror the package.
- Definitions are registered as an own type (`ItemDefinitions.registerOwnType`): one for common, one for rare, and one per unique from `unique_weapons.csv` (id, name, base weapon id, description, `lines`, sources, drop weight). The common and rare definitions read the same way: both take the hull item limits (4 modifiers, 2 a side) and `AffixLayout.rarityFor`'s count rule gives the rarity, so a record's definition no longer says its rarity. The drop picks the definition matching its rolled rarity.
- A unique whose base weapon isn't installed is not registered and never drops. The first uniques are all vanilla weapons, so this only matters later.
- The icon is the base weapon's own turret sprite inside the family's rarity border. The record returns that sprite as its `iconPath()`, so the default rarity look draws it wherever items are drawn, with no `ItemIconLooks` of its own.
- The record adds `baseWeaponId`, `weaponUid` and `mountedOnShipId` (the ship it was last found on, which tells a sold ship from a lost one) to the `Item` fields. Save alias `exiledSector.UnlockedWeapon`.
- Modifiers resolve through their own `ModifierEffects` (`ItemEffects.register`), as star charts do with `ChartEffects`.
- Data rules (`ItemDataRules`), icon looks and the codex modifier table are registered from the DRM-unlocked domain like the star chart family's.
- Custody follows hull items: a sold or scuttled ship returns its unlocked weapons to storage and its slots are cleared, a lost ship that isn't recovered destroys them, a recovered ship keeps them. A `ShipCustody` from the DRM-unlocked domain does this from the variant's weapon ids.
- Item storage shows "Mounted on {ship}" for a mounted weapon, as it shows "Socketed in {ship}" for hull items.
- Domain switched off: drops stop, every private spec is reset to a plain copy of its base weapon, and no listener attaches. The weapons stay usable as ordinary copies and regain their modifiers when the switch goes back on.

## Modifier pools

- The catalogue part is `weapon_modifiers.csv`, merged with `ItemModifiers.registerPart`, with a `requires` column: a list of conditions on the base weapon, such as `projectile; not fragmentation`. Every condition listed must hold; any can be negated with `not`; an empty list rolls on every weapon. `canRoll` checks them, and a line that fails is left out of the roll while the rest share the odds by weight.
- Each condition reads the base weapon's spec, through API members present back to 0.98a-RC8, so other mods' weapons need nothing extra:

| Condition | Read from |
|---|---|
| missile / ballistic / energy | `getType()` |
| beam / projectile | `isBeam()`; a projectile is a non-missile that isn't a beam |
| ammo | `usesAmmo()` |
| regenerating | `getAmmoPerSecond() > 0` |
| flux cost | flux per shot in `getDerivedStats()` above 0 |
| spread | `getMaxSpread() > 0` |
| charge-up | `getChargeTime() > 0`, or a burst beam's `getBeamChargeupTime()` |
| point defense | `getAIHints()` holds PD |
| small / medium / large | `getSize()` |
| kinetic / high explosive / energy damage / fragmentation | `getDamageType()` |

- A data rule refuses an unknown condition name at load.
- Turret or hardpoint is the slot's, not the weapon's, and a stored weapon has no slot, so no condition tests it.
- Every row holds three roll ranges, small/medium/large, set by hand and applied by the base weapon's size. A weapon's own tooltip shows only its rolled value; the codex and the bench's advanced search show all three as small/medium/large, "+40-60/80-120/120-180 to range", and a line with the same range at every size once, "5-10% increased damage".
- A row whose value makes no sense as a range is fixed per size, like hull items' per-hull-size rows. Which rows are fixed is decided per row in review.
- Tuning rerolls each rolled value within its size's range.

## Modifier effects

Two kinds, chosen per modifier:

- A weapon's "increased" lines join the ship's increases to the same stat for that weapon only, so damage comes out as base x (1 + weapon increase + ship increases) x more and less multipliers. Damage lines (plain, against shields, armor, hull, missiles and fighters, flux level, speed, opening seconds, phase exit) scale each hit by (1 + ship% + weapon%) / (1 + ship%) in `UnlockedWeaponDamageListener`, where ship% is the ship's weapon damage percent for that weapon type (energy plus beam for beams). Range % is a `WeaponRangeModifier` percent mod (`UnlockedWeaponRangeListener`), which the engine adds to the ship's range percent. Ammo capacity and regeneration rescale that weapon's ammo after ship creation by the same ratio over the ship's ammo percent. The refit and cargo tooltips don't show these; the weapon's custom text line does.
- Rate of fire, charge-up, projectile speed, missile speed, maneuverability and missile hit points stay spec edits: game 0.98a-RC8 has no per-weapon hook for them, so they multiply with the ship's increases.
- Spec modifiers edit the private spec once, when it is built. A cut reads "less" with a `_MULT` name (recoil and flux cost) and is its own multiplier; flat values "+N to" add to the base.
- Combat modifiers need the fight: bonus damage by target, on-hit effects, changes to spawned missiles. One listener per kind is added to a ship only when one of its weapons has that modifier, and it filters on the firing weapon's spec id (the `param` weapon, as `HardlightFocusListener` does). A `ShipEffectSource` from the DRM-unlocked domain finds a ship's unlocked weapons from its variant's weapon ids, cached per ship in the combat plan.

## Draft pool

Approved 2026-12-20 from the "DRM-unlocked weapon modifier pool" Claude Sheet (https://claude.ai/artifact/CDSdK5sJPLUDcfoFMTfL1W). Values are roll ranges; "a/b/c" is small/medium/large, anything else is the same at every size, and a single number is fixed. Weights are on the hull item scale. Lines already worded as the tooltip shows them; values in other lines (M seconds, R su) take the source effect's existing constant. Every line reuses an existing skill effect or hull item mechanic where one exists, narrowed to the firing weapon. Both refraction lines use the ship's global refraction falloff, with no falloff of their own.

Prefixes

| Line | Value | Weight | Requires |
|---|---|---|---|
| N% increased damage | 5-10 | 500 |  |
| +N to range | 40-60/80-120/120-180 | 750 |  |
| N% increased damage to shields | 7-12 | 750 |  |
| N% increased damage to armor | 7-12 | 750 |  |
| N% increased damage to hull | 7-12 | 750 |  |
| N% increased rate of fire | 4-6 | 500 |  |
| N% less recoil | 10-20 | 750 | spread |
| N% increased range | 5-10 | 500 |  |
| N% of damage converted to Energy damage | 100 | 50 | not energy damage |
| N% of damage converted to Fragmentation damage | 100 | 100 | not fragmentation |
| N% of damage converted to High Explosive damage | 100 | 50 | not high explosive |
| N% of damage converted to Kinetic damage | 100 | 50 | not kinetic |
| N% of damage converted to EMP damage | 100 | 100 |  |
| N% increased damage to missiles and fighters | 7-12 | 750 |  |
| N% increased missile hit points | 10-20 | 250 | missile |
| N% of this weapon's damage to shields is dealt as hard flux | 5-10 | 250 | beam |
| Every fourth hit deals N% increased damage | 16 | 250 | not beam |
| Up to N% increased damage, scaling with flux level | 15-20 | 250 |  |
| N% increased damage for every su/s of this ship's current speed | 0.04 | 250 | not missile; not beam |
| N% increased damage for the first 120 seconds after this ship deploys | 10-15 | 250 |  |
| +N% to critical strike chance | 2-4 | 500 |  |
| N% increased critical strike chance | 10-15 | 500 |  |
| +N to High Tech Affinity | 5-10 | 500 |  |
| +N to Low Tech Affinity | 5-10 | 500 |  |
| +N to Midline Affinity | 5-10 | 500 |  |
| +N to each Affinity | 4-6 | 500 |  |

Suffixes

| Line | Value | Weight | Requires |
|---|---|---|---|
| N% less flux cost to fire | 5-10 | 750 | flux cost |
| -N to ordnance point cost | 1/2/3 | 50 |  |
| Beams are split into a helix. N% less weapon damage | 60 | 25 | beam |
| Hits split their damage evenly across the target and up to N additional nearby non-strikecraft enemy ships. The target acquisition range is half this weapon's range. This beam reaches its target instantly. | 1 | 25 | beam |
| N% chance to refract when hitting enemy shields. Each refraction deals 20% less damage than the shot before it | 10-15 | 25 | energy; projectile |
| When this ship leaves phase, this weapon deals N% increased damage, tapering off over 3 seconds | 10-15 | 25 |  |
| Hits on an enemy ship's armor or hull have a N% chance to pierce | 10-15 | 25 | ballistic; projectile |
| Hits on an enemy ship's armor or hull have a N% chance for every second between this weapon's shots to disable the weapon or engine nearest the impact | 5 | 25 | ballistic; projectile; not small |
| N% increased projectile speed | 5-10 | 750 | projectile |
| N% increased missile speed | 8-12 | 500 | missile |
| Deals N% of its damage as additional fragmentation damage | 5-8 | 250 | not fragmentation |
| Deals N% of its damage as additional Energy damage | 5-8 | 250 | not energy damage |
| Deals N% of its damage as additional Kinetic damage | 5-8 | 50 | not kinetic |
| Deals N% of its damage as additional High Explosive damage | 5-8 | 50 | not high explosive |
| Deals N% of its damage as additional EMP damage | 5-8 | 250 |  |
| N% increased ammo capacity | 10-20 | 750 | ammo |
| N% increased ammo regeneration | 10-20 | 500 | regenerating |
| N% faster charge-up | 8-12 | 500 | charge-up |
| N% increased missile maneuverability | 10-20 | 500 | missile |
| Hits have a N% chance to trigger a rift explosion, rolled at most once a second | 10 | 5 | beam; energy damage |
| Projectiles that hit an enemy ship have a N% chance to be fired again | 5-10 | 25 | projectile |
| N% chance for each hit to deal kinetic damage to shields or high explosive damage to armor instead | 10 | 25 | not missile |
| N% chance to refract when hitting enemy armor or hull | 10 | 50 | energy; projectile |
| Pierced shots can pierce N additional times | 1 | 50 | ballistic; projectile |
| Shots that hit an enemy shield can arc through to its hull, dealing N% of the shot's damage plus EMP, more likely the higher the target's hard flux | 5 | 25 | energy; projectile |
| Hits have a N% chance to trigger a rift explosion | 10 | 5 | energy; projectile |
| Hits on enemy armor burn it for N% of the hit's damage over M seconds | 3-5 | 250 |  |
| N% chance for hits on enemy hull to double the target's weapon and engine repair time for M seconds | 10-15 | 250 |  |
| Ships hit have N% less top speed for M seconds | 5-10 | 250 | missile |
| Hits arc to the nearest other enemy ship within R su, dealing N% of the missile's damage as energy damage | 5 | 25 | missile |
| Hits have a N% chance to trigger a series of rift explosions | 10 | 25 | missile |
| The first time this weapon runs out of ammo in a battle, it reloads N% of its maximum ammo | 25 | 250 | ammo |
| Reloads N% of its base ammo every minute in combat | 10-20 | 5 | ammo; not regenerating |
| N% chance not to consume ammo when firing | 10 | 500 | ammo |
| +N% to critical strike multiplier | 5-10 | 500 |  |

### Ideas for unique lines

Uniques are designed one by one; these are candidate mechanics, not a pool.

| Line | Applies to | Kind |
|---|---|---|
| Fires an additional projectile | projectiles | spec (`HelixBeams` copies fire offsets the same way) |
| Deals energy / kinetic / high explosive / fragmentation damage | all, never the base type | spec |
| Destroying a ship refills this weapon's ammo | ammo weapons | combat |
| N% of damage dealt to shields is dealt as hard flux | beams | combat |
| N% more damage for each second of continuous fire, up to a maximum of M% | beams, sustained fire | combat |
| N% more range, N% less rate of fire | non-beam | spec |

## Names and uniques

- Common and rare: the spec and the item are named "Modified <base weapon name>" (`unlockedWeapon.name`), set on every rebuild, so the name survives the save strip and restore. The copy shares the base weapon's description under its own id.
- Unique: the spec's name becomes the unique's name. The base weapon's name is the tooltip's subtitle and the second line of its picker row.
- Each unique is designed by hand: a vanilla base weapon, name, lines and description. Suggestions are shown as a table with one row per unique, its name, base weapon and the effect lines its tooltip would show.
- Unique names and descriptions are flavour text: drafted with the `starsector-prose` skill, listed in full for approval, translated to zh_CN.
- A unique follows its current definition, as unique hull items do: copies already owned pick up added lines on load and lose removed ones.

## Tooltip

- Spec modifiers already change the numbers vanilla prints.
- The modifier list is its own section at the end of the vanilla tooltip: a section heading bar in the rarity colour ("Rare DRM-unlocked weapon"), then the implicits and one line per modifier, styled as our item tooltip's lines. The custom text block was dropped: it renders as one plain paragraph inside the stats.
- `UnlockedTooltipDresser`, run by core's `TooltipWatcher` (a transient campaign script), watches the top child of the screen panel, where every vanilla tooltip is added while shown. When it is a `StandardTooltipV2Expandable` whose captured weapon or wing spec is a private id of an owned item, it appends the section once vanilla has built the tooltip, resizes it and runs vanilla's own before-showing runnable again, so vanilla places the tooltip with its new height. It appends again whenever vanilla rebuilds the tooltip, which changes its height (F1 cycling does). The runnable is never replaced and the tooltip's last-added component is put back to vanilla's stats block, because Unthemed Weapons Utilities finds the hovered slot through that runnable and the stats grid through that component to add the ship-modified values in brackets. Vanilla places a tooltip once, with the height it had when shown, and keeps it inside the screen only then, so every frame the watcher applies vanilla's own rule again with the dressed height: a tooltip that would cross the screen top moves down until its name line is on screen, and its bottom stays above the 28 pixel footer of expandable tooltips. When vanilla moves the tooltip itself, as the picker rows do, the rule starts again from vanilla's new place. A tooltip taller than the screen (four modifiers at 1280x720) opens with its name line at the screen top, and while it is shown the mouse wheel scrolls it up to its last line and footer and back; a campaign input listener takes those wheel events before the refit screen sees them, and only while the shown tooltip is taller than the screen, so the wheel zooms the ship display as usual otherwise.
- The border is the rarity colour. Vanilla's border pieces are cyan textures, so they can't be tinted; greyscale copies ship in `graphics/exiledSector/ui/tooltip_border/`, and the tooltip's border sprites are swapped for cached tinted sprites of those, again whenever vanilla rebuilds its border. Our own item tooltips use the same pieces.

## Refit screen

The player clicks a weapon mount, the vanilla weapon picker opens as always, and a toggle on the picker switches its list between ordinary weapons and unlocked weapons. The second view is the same picker showing only unlocked weapons from storage. Ctrl-click stays vanilla's.

### The toggle

- Two tabs drawn like the market screen's grid tabs (All, Resources, Ship weapons, Other) turned on their side: each is a tall, narrow tab with a slanted outer edge and its label reading bottom to top, filled the way vanilla fills a button (the `scanline11` mask, the dark UI colour, and a glow blended toward white when selected) in the Hegemony's UI colours. Standard (the vanilla list) is on top and Unlocked under it, and together they are never taller than the picker. They hug the picker's left edge when that stays inside the ship display, so they never cover the fleet list, and its right edge otherwise; the fighter picker tries its right edge first. The top edge is left to Refit Filters, whose rows sit there and which pins the picker's top. The tabs are attached to the dialog itself, not its inner panel, so the rebuild that clears the inner panel on every filter change leaves them alone.
- The picker opens on the vanilla list. The choice is remembered while the refit screen stays open, so fitting several mounts from storage takes one click on the toggle, not one per mount.
- The unlocked tab shows how many stored weapons fit the clicked mount, and is disabled at zero.

### The unlocked list is the vanilla picker

The list is not a copy we draw. Turning the toggle on makes vanilla build its own picker from the stored weapons:

1. Every stored unlocked weapon is placed in player cargo as its token, a weapon stack of one with the private id.
2. The picker is rebuilt through its own public `notifyFilterChanged()`, which is what a click on a vanilla filter chip does.
3. Rows whose weapon is not an unlocked weapon are removed from the built list, and the list and picker are resized to what is left, as `PhantomHullModRefitHider` does for hull mod rows. The picker's own `updateYPosition()` then places it.
4. The remaining rows are dressed: name in the rarity colour, a rarity frame, and the base weapon's name under a unique's name.

Turning the toggle off, closing the picker or leaving the refit screen takes the unmounted tokens out of cargo again and, with the picker still open, rebuilds the vanilla list. Tokens are in cargo only while the unlocked list is showing, so autofit and the cargo screen never see stored weapons.

Because the rows are vanilla's, so is everything they do: the ordnance point check and greyed-out rows, the mount type and size check, "Currently mounted" with Ctrl to compare, the weapon tooltip, the install itself, and the refit screen's undo. Vanilla's type chips and its Owned chip still apply; the two Buy chips have nothing to show.

A weapon taken off a mount lands in cargo as its token, on either list, and is absorbed back into storage when the picker closes.

### Keeping the list pruned

- The picker rebuilds itself whenever a filter changes, which would bring the ordinary rows back. A small component on the dialog, beside the tabs, notices in its own advance that the list was rebuilt and prunes and dresses it again before it is drawn.
- That component only exists while a picker is open. Finding a newly opened picker is one child scan of the refit panel per frame, and only while `CoreUITabId.REFIT` is current.
- Reflection goes through `UiReflection` and `InjectionGuard`. If any step fails the toggle is not added, the tokens are taken back and the vanilla picker is left as it is; unlocked weapons already on mounts keep working.

### Refit Filters

Refit Filters 4.0.0 (Starficz, with PatchLib and StarUILib) is the mod that adds the search bar, weapon type and damage range rows and the sort row to this picker. It patches the picker's bytecode: its filters run inside vanilla's filter step, its sort and search ranking run after vanilla's sort, its panels are added after every build, and their height is added to vanilla's own height sum. Its filter controls rebuild the picker through the same `notifyFilterChanged()`.

- Its filters, search and sort apply to the unlocked list unchanged, because our rows are real picker entries with a weapon spec, which is all it reads. Searching a unique finds it by its unique name.
- Its panels live in the inner panel along the top, and our tabs are outside the dialog's frame on its side, so neither covers the other, and its settings for panel order need no handling.
- Pruning runs after its hooks, on the finished list. The resize keeps whatever height the build gave everything above the list, so its extra rows stay counted, and `updateYPosition()` runs its own hook that pins the picker's top. The tabs follow the frame's side, so the resize moves them with it.
- A rebuild it triggers is caught by the same component that catches vanilla's.
- Refit Filters becomes a `CompatTarget` with 4.0.0 as its tested version. Its check verifies the picker methods both mods lean on (`notifyFilterChanged`, `updateYPosition`, `getInnerPanel`, `getSlotButton`).
- Nothing depends on it or on PatchLib. Without them the toggle works the same on the plain vanilla picker.

Considered and rejected: filtering inside vanilla's filter step with a PatchLib patch of our own, which needs no pruning but makes PatchLib a dependency; and drawing our own copy of the picker, which Refit Filters could not filter and which would have to redo the OP check, compare and undo.

### Mounted weapons

- A slot holding an unlocked weapon gets a thin ring in the rarity colour on the ship display.
- Nothing is removed from a vanilla panel outside the picker's own list, and nothing is added to the hull mod column.

## Drops

- An `unlocked_weapon` row in `battle_loot.csv`, rolled for every defeated fleet once the player reaches the domain's unlock level (default 1, the hull item default). Rate: 0.005 per 100 DP destroyed, about a twentieth of the hull item rate. Outside Star Charts the rate is scaled by the level share hull items use (`OutsideChartShare`); a chart fleet's own ledger skips it.
- A new `DropType`, so item quantity and item rarity apply to it like any other drop. A chart fleet's quantity and rarity reach it through the fleet's loot rules (`LootSources.fleetLootRules`), so the domain never names Star Charts.
- Rarity split before item rarity: 74 common, 25 rare, 1 unique. Item rarity raises the rare and unique shares as it raises hull items' unique share (`UniqueDropRoll.conversionChance`).
- A unique drop picks among the registered uniques the way unique hull items do: only uniques whose sources allow battle drops, weighted double when a unique's sources favour the defeated fleet's faction (`DroppableDefinitions.pickUniqueFromFaction`). With no unique left to pick, the drop stays rare.
- Each unique drops at most once per save. A rolled unique is recorded in the save (`UnlockedUniqueDrops`) and leaves every later pick, and one roll never drops the same unique twice. This covers DRM-unlocked LPC uniques too.
- A common or rare drop's base weapon is a random pick, weighted by OP cost, from the eligible weapons mounted on that fleet's destroyed ships. No eligible weapon, no drop.
- The drop goes into the loot cargo as a special item stack like a hull item's, and is absorbed into storage when loot is taken. The private spec, the index entry and the record are only made on absorption, so loot left behind leaves nothing. `shape` (biome and anomaly shaping) does not apply.
- A loot alert in the rarity colour, as hull items have.

## Crafting

- The crafting bench and the market crafting bench list unlocked weapons, stored or mounted, under a Weapons filter chip in `ItemStorageFilter` beside the hull item types. The advanced search covers their modifiers. Changing a record rebuilds its spec at once.
- Every crafting item and forge program that works on hull items works the same way here, extended through `CraftingMaterialFamilies.extend`, with the same rules for uniques. Augmentation stops at 4 modifiers, so it can take a common to rare.
- Crafting changes rarity through the modifier count. Corruption also can, through the became rare outcome, which moves the record to another definition and rebuilds its spec:
  - Became rare on a common weapon makes it rare and adds 2 random modifiers it is allowed to roll.
  - Became rare on a rare weapon makes it common and keeps 2 of its modifiers, one random prefix and one random suffix (a rare always has both, since it holds 3-4 at 2 a side).
  - Became rare on a unique makes it a rare weapon of the same base weapon with 3-4 rolled modifiers, as a unique hull item becomes a rare base.
  - Single corruption has the hull item outcomes plus became rare for every rarity; twice corruption has the hull item twice corruption outcomes without became unique (`UnlockedItemSupport.TWICE_CORRUPTION_OUTCOMES`).
- Nothing crafts a unique: no corruption outcome turns a weapon into one, and metamorph never turns one unique into another. Uniques only come from drops.
- Corruption adds implicits from a weapon corruption implicit pool, with the same `requires` conditions, small/medium/large ranges and the three corruption tiers hull items use (`CorruptionTier`). A weapon has no implicit to replace, so where a hull item rolls implicit replaced, a weapon rolls implicit added. A corrupted weapon is locked from further crafting as a corrupted hull item is, and twice corruption at the Derelict Forge takes it as it takes hull items.
- Disassembly returns feedstock by rarity, nothing else, and removes the weapon.

## Selling and losing

- Unlocked weapons are never in cargo outside the loot screen, so they can't be sold by accident. Disassembly at the bench is the way to get rid of one.
- A weapon on a destroyed ship is destroyed with it unless the ship is recovered.

## Docs

- `docs.md` gets a short section: what a DRM-unlocked weapon is and what selling or losing the ship does to it.
- `tooltip_wording.md` gets "DRM-unlocked weapons" as a fixed category name and the rule that weapon modifiers change base values, with raises as "increased" and cuts as "less".
- README and `forum_post.bbcode` gain a line in the loot rewards.
- zh_CN glossary entry for the term.

## Steps

1. [x] Engine groundwork by decompile: what `BaseWeaponSpec.clone()` shares, the id field, how saved variant files and cargo react to an unknown weapon id, how the custom text block renders. Recorded under Engine findings.
2. [x] Private specs: copy, register, reset and rebuild; the common index; the tags that keep them out of the codex and markets; the exclusion list. In `exiledsector.items.weapon` (Star Charts module): `WeaponSpecCopier` and `SpecFields` copy, `GameWeaponSpecRegistry` registers, `UnlockedWeaponSpecs` holds the private ids, the hiding tags, `register`, `track` and `rebuild` (spec modifiers are `WeaponSpecEffect`s resolved through `UnlockedWeaponEffects`, which lists none yet), `UnlockedWeaponIndex` the common index, `UnlockedWeaponEligibility` the never-wrapped rules and `data/config/exiledSector/unlocked_weapon_exclusions.csv`.
3. [x] The item family: type, scope, record, store, definitions, data rules, save alias, custody, switch-off behaviour, the bordered weapon icon. `ItemType.WEAPON` and `ModifierScope.WEAPON` (id `unlocked_weapon`); `UnlockedWeapon`, `UnlockedWeaponSupport` (first built with fixed rarity per definition; rarity now follows the modifier count, see Decisions), `UnlockedWeaponDefinitions` with `data/config/exiledSector/unique_weapons.csv` (header only), `UnlockedWeaponDataRules`, `UnlockedWeaponCustody` (through the new `ShipCustody.reconcileFittings` and `hostShipId`), `UnlockedWeaponTokens` (the cargo absorber), `UnlockedWeapons` (wiring and the `add` entry point for drops), all wired from `StarChartsDomain`.
4. [x] The pool and size values: the per-size row format, the `requires` column with its conditions and data rule, the `canRoll` check. Core: `ValueScaling.PerWeaponSize` with `ScaleContext.weaponSize` (three slash-separated values or ranges are small/medium/large, four stay hull sizes; `ItemModifiers` refuses size values outside an `unlocked_weapon`-only row and hull size values on one), shown in full by `RolledLine` when sizes differ. Star Charts `exiledsector.items.weapon`: `WeaponCondition` and `WeaponRequirements` (`requires` column, `not`, unknown names refused at load and by `UnlockedWeaponDataRules`), `WeaponModifierPool` loads `data/config/exiledSector/weapon_modifiers.csv` as the `unlocked_weapon` catalogue part and holds `canRoll(modifier, baseSpec)`. The registered common and rare definitions hold only the lines without conditions; `WeaponModifierPool.forBaseWeapon` adds the lines a base weapon meets, and `UnlockedWeapon.definition()` and `UnlockedWeaponDrops` roll from it, so a roll with no base weapon known never gets a condition-bearing line. `UnlockedWeapon.scaleContext` is the base weapon's size.
5. [x] Spec modifiers with the tooltip text block. `UnlockedWeaponModifier` (the effect enum, registered in `UnlockedWeaponEffects`) edits the private spec through `WeaponSpecEdit`, in enum order (percent range before flat range), then `WeaponDerivedStats` recomputes DPS, flux per damage, rate of fire and the rest with the game's own formulas. Missile speed, maneuverability and hit points edit a private copy of the missile's hull and engine (`MissileHull`). `UnlockedWeaponTooltip` appends the header and one line per modifier to the spec's custom primary text and its highlight list.
6. [x] Combat modifiers and the per-ship effect source. `UnlockedWeaponCombat` (a `ShipEffectSource` registered by `StarChartsDomain`) installs each mounted unlocked weapon's combat lines once per ship and module. Lines that reuse a skill effect store their value under that effect's key in core `WeaponLocalMagnitudes`, for that weapon only, and ensure its listener; the listeners read `ShipCombatListener.magnitude(key, weapon)`. Own lines run in `UnlockedWeaponDamageListener` (damage to shields, armor, hull, missiles and fighters, flux level, speed, first 120 seconds, phase exit, reloads every minute) and `UnlockedWeaponHitMixListener` (EMP conversion, added damage).
7. [x] The modifier pool and the corruption implicit pool, after review of the drafts. The approved rows in `weapon_modifiers.csv` fill the common and rare definitions. The 19 approved corruption implicits are `implicit` rows scoped `unlocked_weapon` in `item_modifiers.csv`, listed by tier in `unlocked_weapon_corruption_implicits.csv`; each takes its requirements from the pool row with the same effect.
8. [x] The unique definitions on vanilla weapons, each after approval of its lines, name and description. Four rows in `unique_weapons.csv`, each with a description that replaces the base weapon's description in its codex entry and tooltip (`WeaponSpecCopier.describe`): The Concussor (Hellbore Cannon, the concussion shell line at 10%, weighted to the Hegemony), The Sunlance (Tachyon Lance, `UNLOCKED_WEAPON_SOLAR_EXPLOSIONS_FLAT` at 3: each shot spawns gold rifts spread evenly over its charge-up, burst and charge-down, each within 60 units of where the beam hits an enemy ship and none while it hits nothing, from `SolarLanceListener` through the `exiledsector_solar_minelayer` weapon and `SolarRiftExplosion`, and the line turns the beam gold; weighted to Tri-Tachyon), Ion Storm (Storm Needler, half its damage converted to EMP plus `UNLOCKED_WEAPON_HULL_HIT_ARC_CHANCE_PERCENT` at 5%: armor and hull hits arc to the nearest weapon or engine for 150 EMP through `UnlockedWeaponArcListener`, and the line tints the shots blue) and Fear The Reaper (Typhoon Reaper Launcher, `UNLOCKED_WEAPON_MISSILE_TOP_SPEED_MULT` at 20% with the flight time raised to keep its range, and `UNLOCKED_WEAPON_HOMING_MISSILES`: `MissileGuidance` switches its copied torpedo from the ROCKET to the MISSILE type so the game guides it as it guides an Atropos, with a 40 degree turn rate that the weapon's maneuverability lines scale whatever their order). The nearest weapon or engine search is the shared core `NearestShipPart`. Tests in `UniqueWeaponEffectsTest` and `WeaponSpecEditTest`.
9. [x] Drops from chart fleets, the drop type, the unique pick and the loot alert. `DropType.UNLOCKED_WEAPON` (core); the `unlocked_weapon` row in `battle_loot.csv`, rolled by `ChartFleetLoot.unlockedWeapons` for live-run fleets only, from the weapon mounts `StarChartLootSource` counts on each chart fleet's destroyed ships (non-built-in slots and station modules) and passes in `ChartFleetLoot.Battle`. `UnlockedWeaponDrops` (Star Charts `exiledsector.items.weapon`) rolls the rarity, picks the unique or the OP-weighted base weapon, rolls the modifiers and absorbs the dropped stack through `UnlockedWeapons.add`. The drop is an ordinary hull item stack whose `ItemTraits` carry the base weapon id (`ItemCodec` key `w`), so the loot screen icon, tooltip and the hull item loot alerts work unchanged; `StarChartLootSource.shape` passes unlocked weapons through untouched.
10. [x] The picker toggle: tabs on the dialog's right edge, lending tokens, rebuild, pruning and dressing the list, taking tokens back; the Refit Filters compat target; the mounted-slot ring. `UnlockedWeaponLoan` (`exiledsector.items.weapon`) finds stored weapons, lends and takes back tokens and counts the ones that fit a mount. In `exiledsector.ui.refit` (Star Charts module): `UnlockedWeaponRefitWatcher` (transient script registered in `StarChartsDomain.afterSaveRepair`) finds a new picker with one child scan of the core UI's sub-dialog parent per frame while the refit tab is current, takes tokens back when a picker closes or the refit screen is left, and forgets the remembered choice (`UnlockedWeaponPickerMode`) on leaving; `UnlockedWeaponPickerTabs` is the tab panel on the dialog that also re-prunes after any rebuild, dresses the rows and draws their rarity frames; `UnlockedWeaponPicker` wraps the vanilla picker by reflection and prunes and resizes the list (`UnlockedWeaponPickerRows` holds the row and height rules); `UnlockedWeaponSlotRings` draws the rings on the ship display. `RefitFiltersCompat` is the compat target. A unique's base weapon name replaces the row's bottom source line, since the row has no free line under the name.
11. [x] Crafting bench support, corruption and twice corruption. The Weapons chip is `ItemStorageFilter.itemTypes` with the core `StorageType` (a hull item type or an item type whose support names a `storageChipKey`), shown by the crafting bench picker and the market bench but not the skill tree storage or section pickers; the advanced search reads weapon modifiers through `ItemStatPool.stats(kinds, itemTypes)`. `SocketCustody.itemChanged` (renamed from `markHostsChanged`) now also tells each `ShipCustody`, and `UnlockedWeaponCustody.itemChanged` re-tracks the spec. `UnlockedWeapons.extendNanoswarms` extends every nanoswarm to weapons; Excise, Perfect and Twice Corruption list `unlocked_weapon` in `chart_forge_programs.csv` and `ForgeCraftingBench` takes weapons. The rarity-changing outcomes go through the new `ItemTypeSupport.becomeRare`, `becomeUnique` and `metamorphsInto` hooks, which `UnlockedWeaponSupport` answers with `UnlockedWeaponReforging` (metamorph and became unique stay on the same base weapon); single corruption is `CorruptionOutcome.UNLOCKED_WEAPON_OUTCOMES`. The implicit pool is `UnlockedWeaponImplicits` over `data/config/exiledSector/unlocked_weapon_corruption_implicits.csv` (header only, so implicit outcomes drop out; leaving out implicits whose `requires` the base weapon fails is a TODO for step 4). Tests in `UnlockedWeaponCraftingTest`, `UnlockedWeaponCorruptionTest`, `UnlockedWeaponForgeTest` and `ItemStorageWeaponsTest`.
12. [ ] Docs, README, forum post, glossary.
13. [x] Save stripping. `UnlockedWeaponSaves` (Star Charts `exiledsector.items.weapon`) strips before each save and restores after it, after a failed save and on game load, through the new `ExiledSectorDomain.afterGameSave` and `onGameSaveFailed` hooks; the record keeps its `StrippedMount`s (saved as `exiledSector.StrippedWeaponMount`). Tests in `UnlockedWeaponSavesTest`.
14. [x] The codex page. `WeaponModifierCodex` lists every pool line with its small/medium/large ranges and its requires conditions, contributed through the new `ExiledSectorDomain.codexModifierPages` hook (core `CodexModifierPage`) and shown by `ModifierPageCodexEntry` beside the hull item entries; the prefix and suffix columns are shared with hull items through `CodexAffixTable`.
15. [x] Infused crafting. Every pool line in `weapon_modifiers.csv` carries theme tags, and Focused Reforge and Focused Exchange take DRM-unlocked weapons through `ItemTypeSupport.takesInfusedCrafting` (answered by `UnlockedWeaponSupport`); Engrams grant their own weight-0 weapon modifier from `weapon_modifiers.csv`. Tests in `UnlockedWeaponInfusedCraftTest` and `WeaponModifierTagsTest`.
16. [x] Mounted weapons follow the hull item rules: crafting items, infused crafting and forge programs change them where they are, and the ship may go over its ordnance points as a result, but they are never destroyed. Disassembly and the forge's second corruption, whose outcomes include destruction, refuse a mounted weapon: `SocketCustody.isInstalledRightNow` checks every player-owned ship's live slots, modules and stored ships included, through `ShipCustody.isMountedNow`, right before acting. Every change rebuilds the weapon's spec through `SocketCustody.itemChanged`.
17. [x] Increased lines join the ship's increases (see Modifier effects). `WeaponIncreaseStage`, `UnlockedWeaponRangeListener`, `UnlockedWeaponCombatLine.ammoCapacity` and `ammoRegeneration`; tests in `UnlockedWeaponIncreaseStageTest`.
18. [x] Critical strike and affinity lines. The three critical strike lines add to this weapon's hits only, in the same flat and increased sums as the ship's critical strike chance and multiplier (`CriticalHits` reads weapon-local magnitudes). The four affinity lines feed the ship's affinity through `UnlockedWeaponAffinity`. Tests in `UnlockedWeaponCritAndAffinityTest`.
19. [x] Own domain and drops from every fleet. The family moved out of Star Charts into `exiledsector-loadouts` (`UnlockedItemsDomain`, switch and unlock level in `UnlockedItemsSettings`, strings in `data/strings/exiledSector/loadouts/`), with the shared private-spec layer in `exiledsector.items.unlocked` (see the LPC plan, step 1). Save aliases are unchanged. Drops: core `FleetLossTally.fleetFittings` records each defeated fleet's fitted weapons and wings (`FleetFittings`), `UnlockedItemLootSource` rolls them through `UnlockedWeaponDrops.rollBattle`; the chart-only roll left `ChartFleetLoot`. The Derelict Forge takes weapons through `ItemTypeSupport.takesForgePrograms`. Tests in `UnlockedItemLootSourceTest`, `UnlockedItemsDomainTest`, `FleetFittingsTest`, `GameSpecTableTest`.
