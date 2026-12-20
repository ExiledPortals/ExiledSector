# Tutorials

Superseded in part by `modular_hull_sockets.md`: the Hull Items screen and its tutorial (`HullItemsTutorial`) are removed, the sockets tutorial gains Stable Location and hull items steps, and the crafting bench no longer opens from the Hull Items screen.

A first-use walkthrough for the skill tree, then the hull items screen, then the atlas. Each one dims the screen, cuts a highlighted window over one element, points at it from a text box, and steps through with Next and Skip Tutorial. Second-in-Command's skill screen tutorial is the model (`ui/tutorial/TutorialOverlayPlugin.kt` and `TutorialStep.kt` in its source); this plan keeps its behaviour and fixes what doesn't fit our screens.

## Rules

- Each tutorial shows once per player, across every save, the first time its trigger is met. Seen state lives in LunaLib's cross-save store (`LunaCommons`, `saves/common/LunaCommons.json.data`), under our mod id with one key per tutorial.
- Each tutorial has a version number stored with its seen flag. Bumping the version shows it again to everyone who saw an older one, for when a screen changes enough that the old walkthrough misleads.
- The text box has two buttons, Next and Skip Tutorial, and a step counter ("3 / 10"). On the last step Next reads Finish. There is no Back button.
- The box holds only the step's title, its text, the counter and the two buttons. No reminder or hint text about how to use the tutorial, anywhere in it.
- A tutorial counts as seen as soon as it starts, so Finish, Skip Tutorial and the screen closing mid-way all leave it seen. Closing the tree by accident doesn't bring it back; the screen's ? button does.
- A LunaLib setting, Show Tutorials (on by default), turns off the automatic ones. Each screen with a tutorial has a ? button that replays it at any time, whatever the setting or seen state, so no console command is needed.
- While a tutorial runs, the screen underneath takes no clicks, scrolls, drags or keys, except on a step that hands one action to the player (below). ESC does nothing: it neither ends the tutorial nor closes the screen.
- A step whose focus isn't on screen (a button this ship doesn't show, a chrome element hidden in this mode) is left out, so no step points at nothing. Which steps are left out is settled when the tutorial starts (nothing underneath can change while it runs), so the counter's total is the number of steps the player will actually see.
- Tooltips work inside the highlighted window: hovering a node or readout there shows its normal tooltip above the dimming. Outside the window nothing reacts.
- Every text goes through `I18n` and the catalogue of its part. Step text is a draft until the user approves it.

## Framework (core, `exiledsector.ui.tutorial`)

All our screens are GL canvases drawn by one plugin each, not trees of vanilla UI components, so the overlay is a renderer and input filter the screen's own plugin calls, not a child panel like SiC's.

- `Tutorial`: an id, a version and an ordered list of steps.
- `TutorialStep`: a title, body paragraphs, a focus, enter and leave hooks (to open a panel or pan the camera for the step and undo it after), and optionally an action: a condition that ends the step when the player does the thing, and the screen region where that one action is let through. The box picks its side itself: right of the window, then left, below, above, otherwise centred.
- `TutorialFocus`: resolves the highlighted `ScreenRect` from the screen's own components (the readout bars, the stat panel, the search bar, a node's projected circle), or none to skip the step, or the full screen for a step without a highlight. No hardcoded coordinates. The overlay resolves it once when a step is entered and caches it; it resolves again only when the screen reports a layout change (the canvas position changing, the step's camera pan settling). Nothing is looked up per frame.
- `TutorialOverlay`: the running state (current step, pulse clock), input filtering (`passes(event)`: mouse moves and the F1 tooltip key pass, ESC and everything else is swallowed, Next and Skip Tutorial handle their own clicks, on an action step the action region passes through), `pointerReaches` for the screen's hover and tooltips, and one draw pass (dim, pulsing frame, box and arrow) that the screen calls after its chrome and before its tooltips. The screen tells it when its camera is moving; until that settles the whole screen stays dimmed and the window is resolved again after.
- `SpotlightDim`: GL11 only, no shaders (no GraphicsLib dependency, Fast Rendering safe). Four dark quads around the window, plus gradient strips and corner fans along its edges with per-vertex alpha for the soft fade SiC gets from its shader. A pulsing border in the player colour around the window.
- `TutorialBox`: a `HoloFrame` panel with a title and wrapped body (`TextLabel`), the step counter, and the Next (Finish on the last step) and Skip Tutorial buttons. Nothing else. Labels are built once per step, not per frame. An arrow from the box edge to the window centre, hidden when they overlap.
- `TutorialsSeen`: reads and writes the seen version per tutorial id through `LunaCommons`, and the Show Tutorials setting through `ModSettings`. Behind an interface so tests use an in-memory store.
- The skill tree's button is now core's `CanvasButton`, so all three screens share one button look. Built.

Each domain owns its tutorial and its trigger; core only provides the framework.

## Skill tree tutorial

### Trigger

The tree is in its normal tree mode, a root is chosen and the root's circuit has finished growing, with no modal, crafting bench, hyperspace or ship view open. In practice that's the moment the circuit animation ends after the player picks a root. A player who already has ships with roots, from before tutorials existed, sees it the first time they open any tree. It doesn't care how many nodes are allocated, so the node steps work from the frontier of whatever is allocated, which on a new tree is the root's neighbours.

### Wiring

- No new canvas mode: the tree stays in `TREE` and the canvas runs every event through the overlay first, turns off keyboard panning while it runs, and stops the tutorial if the mode leaves `TREE`.
- `SkillTreeNodeDrawer.isRootSettled()`: a chosen root with its circuit fully grown.
- The canvas draws the overlay after the chrome and before tooltips. Hover, highlights and tooltips react only where `pointerReaches` says so: inside the window or the action region, never on the box.
- The ship card is a vanilla component drawn over the canvas, so it's faded to match the dimming unless the window covers it, and the ship list doesn't open while a tutorial runs.
- A ? button at the top left, right of the readout bars (`CanvasMode.Chrome.TUTORIAL_BUTTON`, shown and faded like the search bar, enabled only in `TREE`), replays the tutorial. Its tooltip says so.
- Node focuses project tree offsets to screen through the canvas viewport. The camera stays where the root flight left it (centred on the root) and can't move while the tutorial runs, so a node's window is fixed for its step. A step whose nodes fall off screen pans the camera to them on entry and back on leaving, and its window is resolved once that pan settles.
- The canvas tells the overlay about layout changes from `positionChanged`, so it re-resolves its cached window only then.

### Steps (drafts)

Each step lists its title, what it highlights, then the box text. Values in braces are filled in per ship.

1. Welcome. No highlight, box centred.
   Every ship in your fleet has its own skill tree. Nodes allocated here affect only this ship.
2. Your Root. Highlights the chosen root.
   Your tree grows outward from the root you chose. A node can be allocated once it connects to one that is already allocated. It costs nothing to unallocate a node, and you can even change the starting node location.
3. Allocating Nodes. Highlights the root's allocatable neighbours on screen, leaving out Subroutine Sockets (their own tutorial covers them). Action step: only clicks on those neighbours, and on a choice node's options once its picker opens, pass through (never the root, which would undo the choice, nor empty space, which would pan), and allocating one ends the step; Next skips it and closes an open picker.
   These nodes connect to your tree and can be allocated now. Hover over one to see its effects, and press F1 for more detail. Click one to allocate it.
4. Notables and Paths. Highlights the nearest notable by path length from the allocated nodes.
   Notables and keystones carry the tree's strongest effects. This is the nearest notable.
   Many notables on the tree have an equivalent hullmod. Allocating one counts as adding the equivalent hullmod.
   Ctrl-Shift-click a distant node to allocate every node on the shortest path to it, and Ctrl-Shift-click an allocated node to unallocate both the selected node and every node that depends on it.
5. Ordnance Points, Level & Nodes. Highlights the three readout bars. The four costs come from the per-hull-size OP cost settings (1/2/3/5 by default), not literals.
   Allocating a node costs {frigate}/{destroyer}/{cruiser}/{capital} OP based on hull size. Each level this ship gains allows one free allocation and refunds the ordnance points spent on the tree.
   Ships earn XP by destroying enemy ships, and larger hulls give more. A ship can allocate up to {maxNodes} nodes.
6. Stats. Highlights the stat panel and its toggle. The panel opens for this step and closes after if it was closed.
   This panel shows the stat changes this ship has. Hover over a stat to highlight nodes on the tree that change it.
   NOTE: effects that are only applied once combat starts will not appear on this list.
7. Search. Highlights the search bar.
   Type a node's name or effect to highlight every matching node. Press Enter to jump to the next one.
8. Templates. Highlights the template bar.
   A skill tree for every ship can be a lot of work. Templates make this easier.
   Save: saves the current layout as a template.
   Load: loads a saved template to this ship. Each ship can only have one template applied.
   Template Mode: toggle this on to plan out a set of nodes for this ship. Saving after you've planned keeps all your planned nodes in the template.
   Auto-Allocate: Toggling this on immediately allocates as many nodes as it can. While toggled on, it will also automatically allocate the next node in the template when the ship levels up.
9. Switching Ships. Highlights the ship card.
   Click the ship card to switch to another ship's tree. There are configurable hotkeys which let you jump to the next ship with free allocations.

Integration (click and hold an allocated node to spend story points) is left out: nothing is allocated yet, and its tooltip hint already explains it.

## Sockets and volumes tutorial (skill tree)

One tutorial covers sockets, hyperspace and the faction volumes (`SocketTutorial`, id `sockets`). Trigger: the first time a skill tree opens, with its root chosen and settled, while the player owns at least one socket item (a subroutine or a wormhole anchor, the items the Socket Items button counts). It never shows on the same open as the first tutorial: when both are due, the first one shows and this one waits for the next open. The ? button replays only the first tutorial.

The Hegemony volume is the example. The map only shows volumes the player has discovered, so the tutorial spoils nothing; the hyperspace step tells the player to explore for hidden volumes.

1. Socket Items. Highlights the Socket Items button.
   You have found your first socket item. Subroutines and wormhole anchors you carry are kept in Socket Items, and only work once installed in a Subroutine Socket.
2. Subroutine Sockets. Highlights the Subroutine Socket nearest the allocated nodes, panning to it when it's off screen.
   This is the nearest Subroutine Socket. Ctrl-click a socket to allocate it and open Socket Items, then pick an item to install it there.
   An installed item stays with its ship. If that ship is destroyed and you don't recover it, the item drops as salvage.
3. Hyperspace. Enters the hyperspace map and highlights the Core volume once the flight out ends.
   Zoom out to enter Hyperspace view. Click a volume to zoom in and view it.
   Explore the sector to discover hidden volumes.
4. Faction Volumes. Highlights the Hegemony volume's star and label.
   Volumes outside the core can only be reached via a wormhole anchor. Socket a wormhole anchor into your tree in the core volume, then right click the wormhole to pan to its connected volume.
   Many wormhole anchors can be found in faction markets or by battling those fleets. Some more rare anchors can only be obtained in special events.

Finishing or skipping flies back from hyperspace to where the tree was. Steps 3 and 4 drop out when there is no hyperspace map, and step 4 when the map doesn't show the Hegemony volume. The overlay holds its focus while the map flies in or out, like a camera pan, and ignores Next until it settles.

## Hull items screen tutorial

`HullItemsTutorial` (hull-upgrades, id `hullItems`). Trigger: the Hull Items screen has opened and its Hull Upgrades panel has faded in, hull item drops are open (the player has reached the unlock level) and the player owns at least one hull item. Checked once per open.

The screen's panels are vanilla components drawn over it, which take input before the screen and draw between its two render passes, so the overlay lives in core's `TutorialPanel`: a panel covering the screen, added on top of the others, that runs input through the overlay and draws it. A step that switches tabs raises it above the newly opened panel and holds the focus for two frames while the panel lays out, and each frame it goes back on top if a hover tooltip was added above it. Finishing or skipping returns to the Hull Upgrades tab, and switching ships ends the tutorial. A ? button at the top right of the frame replays it; its tooltip says so. The button is hidden while hull item drops are still locked. The ? label and the tooltip title moved to the core catalogue, shared by both screens.

1. Hull Upgrades. Highlights the Hull Upgrades panel. The second paragraph depends on the Hull Upgrade points setting.
   Every ship has sections that each hold one hull item of their type. Sections start locked: spend this ship's Hull Upgrade points here to unlock them. Locking a section again returns its point.
   Refit Schematics raise a ship's points. Apply one here. (Star Chart Progress: Clearing Star Charts raises every ship's points.)
2. Sections. Highlights the ship and the sections around it.
   Unlocked sections appear around the ship. Click one to see the hull items that fit it, then click an item to install it. Right-click a section to return its item to storage.
3. Hull Items. Opens the Hull Items tab and highlights it.
   Every hull item you own is kept here, including those installed in other ships. Filter and search to find one, then click it and click a section on the ship to install it.
   Right-click an item you don't need to disassemble it into Nanite Feedstock.
4. Crafting Bench. Highlights the Crafting Bench button.
   The Crafting Bench uses crafting items on a hull item to change its modifiers. You can find crafting items, and grow some of them from Nanite Feedstock.
5. Hull Patterns. Opens the Hull Patterns tab and highlights it.
   A pattern lets other ships of the same hull use this ship's normal hull items. Choosing which sections to clone and linking ships costs Nanite Feedstock.

## Crafting bench tutorial

`CraftingBenchTutorial` (core, id `craftingBench`), run by `CraftingBench` (the Hull Items screen, the refit and cargo Crafting Bench buttons) and by the bench that opens beside storage on the skill tree (`ItemStoragePanel`), so it plays wherever the hull item bench opens. Trigger: the first time a bench in its hull items mode has faded in while the player owns at least one hull item. The Star Chart and forge benches don't show it. It uses the same `TutorialPanel` cover as the Hull Items screen, which now advances the overlay and keeps itself on top on its own. Closing the bench ends it. A ? button in the bench header, left of Close, replays it.

1. Placing Items. Highlights the storage beside the bench, or the socket when storage opens as a drawer; the text follows.
   Click an item in storage to place it on the bench. (Drawer: Click the socket to open storage, then click an item to place it on the bench.)
2. Item Details. Highlights the details plate under the socket.
   The modifiers of the item on the bench are listed here. Press F1 to show the range each value rolls within.
3. Nanoswarms. Highlights the nanoswarms around the socket.
   Each nanoswarm modifies the item on the bench in its own way: hover one to see how, then click it to use one.
   Right-click a nanoswarm to grow one from the Nanite Feedstock shown at the top of the bench. The rarest can only be found.

## Atlas tutorial

Trigger: first open of the atlas (`AtlasScreen`, star-charts), once it's released. Steps to design with the user when it's settled.

## Steps

1. Core framework: `Tutorial`, `TutorialStep`, `TutorialFocus`, `TutorialAction`, `TutorialOverlay`, `SpotlightDim`, `TutorialBox`, `TutorialsSeen`, the shared button, the Show Tutorials setting, and core strings for the buttons and counter. Built (core `exiledsector.ui.tutorial`, `CanvasButton`, `ExiledSectorSettings`).
2. Skill tree wiring: input filtering, `isRootSettled()`, overlay draw order and tooltip pass-through, node focuses through the viewport, camera pan on entry, ship card fading, the ? button. Built (`SkillTreeCanvasPlugin`, `SkillTreeChrome`, `SkillTreeTutorial`).
3. Skill tree steps and their strings (en and zh_CN). Built with the drafted text; the English awaits approval.
4. Tests: step order, leaving out steps without a focus and the counter total matching, action steps ending on their condition, Skip Tutorial and screen close marking seen, ESC changing nothing, version bumps re-showing, the Show Tutorials switch (core); the trigger firing only once the root circuit has grown and never during root choice, flight or a modal (skill tree).
5. Sockets and volumes tutorial with its socket item trigger, and its strings (en and zh_CN). Built (`SocketTutorial`, `TutorialTreeNodes`, `SkillTreeTutorialScreen`, `HyperspaceMode`) with the drafted text; the English awaits approval.
6. Hull items tutorial with its trigger, and its strings (en and zh_CN). Built (`HullItemsTutorial`, `HullItemsScreen`, core `TutorialPanel`) with the drafted text; the English awaits approval.
7. Crafting bench tutorial with its trigger and ? button, and its strings (en and zh_CN). Built (`CraftingBenchTutorial`, `CraftingBench`, `ItemStoragePanel`, `CraftingBenchPanel`) with the drafted text; the English awaits approval.
8. Atlas tutorial.
