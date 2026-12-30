# Modifier parts

> Open · Stats are grouped by part. Decide what search shows when features are off.

Design point 4 is unresolved. Should Advanced Search hide stats that can no longer drop when a feature is off, even when the player still owns items with those stats? Keeping the current behaviour lets players find their saved items.

## Why reservations stay active

`ExiledSectorModPlugin.onApplicationLoad` calls `loadItems` for every installed domain. `BiomeModifiers` and `Engrams` reserve their modifiers in `ModifierSources`. The unregister calls refresh data on reload. Disabling Star Charts does not release those reservations.

[ModifierParts](../../exiledsector-core/src/main/java/exiledsector/items/modifier/ModifierParts.java) builds a cached index from definition pools, section implicits, prototype pools, corruption implicits and reservations. `ItemStatPool` uses it for search. `Item.explicitModifier` also consults reservations to resolve a saved roll outside its usual pool. Releasing the source to hide a stat can therefore remove the effect from an existing item.

## If the search policy changes

1. Decide whether owned items should keep their stats visible, including when another active source can roll the same stat.
2. Filter the search view separately from saved-item resolution. Refresh any filtered cache when the relevant switch changes.
3. Use an item with a reserved biome or engram modifier to check behaviour before switch-off, after reloading the save and after re-enabling the feature. Check the existing `ItemStatPoolTest` alongside the scenario.

The earlier cleanup removed all fourteen orphan modifier rows. No decision about deleting those entries remains.
