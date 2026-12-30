# Tutorials

> Open · Four walkthroughs ship. Add an Atlas tutorial.

The remaining walkthrough is the Atlas. The skill tree, sockets and volumes, Hull Items and Crafting Bench already have tutorials. Their IDs are `skillTree`, `sockets`, `hullItems` and `craftingBench`. Reuse the existing overlay and leave those seen versions unchanged.

## Design to settle

Start from the player's first open of the Atlas. Agree on the sequence and wording before implementing it. Decide what a new player needs to see on the map, which steps depend on available charts or unlocked controls, and whether any step needs an actual click. Avoid making a walkthrough spend a chart or open a run unintentionally.

## Wiring

- [AtlasScreen](../../exiledsector-star-charts/src/main/java/exiledsector/ui/atlas/AtlasScreen.java) owns the trigger, replay button and steps. Check the map is ready before starting. Account for camera movement, system focus, the officer board and the embedded bench. `AtlasSpotlight` already highlights locations during navigation.
- Use [TutorialOverlay](../../exiledsector-core/src/main/java/exiledsector/ui/tutorial/TutorialOverlay.java) for the dimming, focus, step counter and input handling. Resolve highlights from the screen's own layout. Steps with a missing focus are filtered at start. A start attempt marks the version seen even when no steps remain, so wait until the map can supply a useful first step.
- Give the Atlas its own versioned ID in `TutorialsSeen`. Automatic playback honours Show Tutorials and the LunaCommons cross-save state. A manual `?` replay should work after a skip or with automatic playback disabled.
- Keep steps in the Star Charts domain and text in the [Star Charts catalogues](../../data/strings/exiledSector/starCharts). Use the shared Next, Finish and Skip Tutorial controls. Keep English and Simplified Chinese text in sync.

## Walkthrough checks

Check a fresh first open, a later open from another save and a manual replay. Confirm that hidden controls produce no empty steps, highlights track the map, and skip or close restores normal map input. Check that the dimmed screen cannot start a run, move the camera or close on Escape while the tutorial owns input. Allow tooltip expansion and any explicitly chosen action inside its focus.
