# Exiled Sector

## Context and communication

- Do not read the entire history to understand the current state. Start from the latest state, inspect the last 30 lines or latest 5 records, and work backwards only when necessary.
- Be concise by default.
- Keep all responses brief, direct and actionable.
- Use short sentences and minimal explanations.
- No machine-specific paths in code, docs or commits.
- No AI attribution lines.
- Avoid unnecessary introductions, summaries, repetition and conclusions.
- Do not explain obvious actions or routine operations.
- Provide only the essential information, results or errors.
- Use bullet points instead of lengthy paragraphs.
- Never provide background information unless explicitly requested.
- Expand explanations only when asked.

Exiled Sector is a Java 17 Maven mod that gives every ship a skill tree. Mod ID `exiledSector`, plugin `exiledsector.ExiledSectorModPlugin`. It targets Starsector `0.98.5a` and builds against `0.98.5a-RC10`. It requires LazyLib, MagicLib and LunaLib.

Follow the [shared contributor rules](AGENTS.md) and [SPS_STANDARD.md](SPS_STANDARD.md). Review contracts before editing. Use focused subagents with separate assignments. Find code and tests with `node scripts/repo-map.cjs --find ShipTrees.allocate` or the [module map](REPO_MAP.md).

Update the [roadmap](docs/plans/roadmap.md) in the same change when work starts, changes scope or ships. Read just the relevant entry and plan. Edit the plan summary or [completion records](docs/plan-history.json) as described in [AGENTS.md](AGENTS.md#generate-and-verify). Run `node scripts/repo-map.cjs` to regenerate both guides, then `node scripts/verify.cjs` and relevant tests. Never write generated guides, inventories or verification reports by hand.

## Build and deploy (Windows, PowerShell)
- Set `STARSECTOR_HOME` to the absolute path of your RC10 test installation containing `starsector-core`, `mods` and `saves`. Run `.\setup-libs.ps1` after installing the runtime dependencies plus Console Commands and GraphicsLib for compilation. The [game directory helper](tools/game-dir.ps1) checks the selected path. The editor, icon tools and harness accept the same environment variable.
- Install editor dependencies with `npm ci --prefix tools/editor --ignore-scripts`. Full verification uses `node scripts/verify.cjs --all` with Git, Node.js 22.13+, PowerShell 7, JDK 17, Maven and the local game libraries.
- Run `mvn -q clean package` from the root with JDK 17. The five runtime JARs in `jars/` must match the list in `mod_info.json`. Keep `jars/` and `libs/` out of Git.
- Before deployment, set `EXILEDSECTOR_DEPLOY_CHECKOUT` to the absolute path of the one checkout approved for deployment. Verify the checkout and `STARSECTOR_HOME` before running `.\deploy.ps1`. It mirrors files into the selected installation's `mods/ExiledSector` folder. Keep the checkout guard.
- Run `release.ps1` only on explicit request. Use PowerShell for repository scripts.
- Run one Maven build at a time across sessions. If using a shared build helper, set `EXILED_MAVEN_WAIT_SCRIPT` to its trusted absolute path for the verifier or run the helper with `-Wait` before manual builds. A running IntelliJ Maven server alone does not indicate an active build.
- If a JVM crashes, inspect the failure before retrying the build.

## Tests
- Use existing scenarios for small increments. See [AGENTS.md](AGENTS.md#generate-and-verify) for when to add coverage.
- JUnit 5 + Mockito in each module's `src/test/java`. A test sits in the lowest module that sees every class it uses; each module installs only the domains it can see (`exiledsector.test.domains` in its pom). Keep the surefire `--add-opens` args in the parent `pom.xml`.
- Tests use the kit in `exiledsector-core/src/test/java/exiledsector/testkit/`. Register `TestGame` for Global, LunaLib settings, the sector and the combat engine. Build ships, members, variants, hull specs and fleets with `TestShip`/`TestMember`/`TestVariant`/`TestHullSpec`/`TestFleet`, item definitions with `TestItemDefinition` and tree nodes with `TestTrees`. Hand-written mocks are only for checking exact call sequences.
- `StaticStateExtension` restores the mod's main-code static state after every test, so don't write registry or cache resets. Static fields in test classes and in other mods' classes still need resetting by hand.
- `TestGame` creates the player fleet, cargo and campaign UI only on first use, so touch the object before the code under test runs or `verify(..., never())` can't fail. Build kit objects into a local variable before `thenReturn(...)`.

## Layout
- Modules: `exiledsector-core` (skill effects, items, UI helpers, settings, i18n), `exiledsector-skill-tree`, `exiledsector-hull-upgrades`, `exiledsector-star-charts`, `exiledsector-mod` (plugin plus tests needing every domain). All use `exiledsector.*`, so one package can span modules; code goes in the lowest module that sees all its users.
- Each feature domain has a LunaLib switch (core `DomainSwitch`, read by `ExiledSectorDomain.enabled()`). Hook domain features in through the domain hooks, not from core. Content hooks (effect sources, loot sources, summary parts, fit effects, ship descriptions, refit buttons, bench modes) skip switched-off domains via `DomainContributions` or `ExiledSector.enabledDomains()`. State hooks (lifecycle and save repair, custody, ship records, member and fleet sync, engagement steps, item rules and icons) run for every domain and check the switch inside, since they also clean up after a switch-off.
- Skill effects (`exiledsector/skills/skilleffect/`): the root package is the framework; each subpackage is one ship part as Starsector shows it, with one `<Part>SkillEffect` enum and the listeners only that part uses (`render` holds drawing helpers). A plain stat effect goes in its stat's part, a situational one in that situation's part (phased, flux level, on hit, nearby ships, station modules, low hull). `special` is only for named mechanics spanning several parts or changing death or AI behaviour. `scar` is the one package for effects only Atlas officers' flagships get (their scars). Register new enums in `SkillEffectRegistry`. Tests mirror these packages. Effect names end in `_PERCENT` when summed with the stat's other sources and `_MULT` when applied as their own multiplier, matching their increased/more wording (`docs/tooltip_wording.md`); renaming one needs a row in `effect_aliases.csv`.
- Star Charts classes go in the `exiledsector.charts` subpackage for their stage (run, run.cleanup, wormhole, generation, layout, content, objective, effect, loot, anomaly, atlas, officer, tree, phasing); the root holds only wiring and shared ids, and `charts.table` the shared CSV table helper. The `anomaly` root holds the anomaly framework, helpers several anomalies share and single-class anomalies; an anomaly with more classes gets its own `anomaly.<name>` subpackage. Terrain goes with the code that places it (`layout` or that anomaly's package). Tests mirror these packages.
- Item classes go in the `exiledsector.items` subpackage for their role; the root holds the item model and registry (`Item`, definitions, types, store, codec, save aliases). Subpackages: `modifier` (rolling and modifier lines), `name`, `crafting` (with `crafting.material`), `drop`, `custody`, `schematic`, `pattern` (hull item patterns), and one per item family (`hull`, `subroutine` with `subroutine.doctrine`, `anchor`, `starchart`). Tests mirror these packages.
- Skill trees and skill types are in `data/skilltrees/` (`skill_types.json` holds default magnitudes). `art/description/` and `art/unused/` aren't deployed.
- See [localisation](docs/i18n/README.md) for catalogue conventions.

## Git
- Only the coordinating agent may stage, commit or push with user authorization. Leave minor edits uncommitted unless explicitly requested. Make a single commit for each substantial verified change, including tests, docs and regenerated guides. Subagents never commit. No checkpoints or automatic history rewrites.
- Check `git status -sb`, `git remote -v` and `git worktree list` before committing. Use the assigned branch on a fork. In the maintainer's shared worktrees, branch features from `parallel-work` and merge back there. Reserve `main` for releases and hotfixes. Merge hotfixes back into `parallel-work`.
- Follow [the commit policy](AGENTS.md#commit-only-substantial-work). Use a public handle and a hosting provider's no-reply identity. Check messages and pull requests for private details.
- Don't open `hs_err_pid*.log` or `replay_pid*.log` in the repo root (JVM crash dumps); for a crash, read only the first ~40 lines.

## Conventions
- User-facing text goes through `exiledsector.i18n` (`I18n.forGameText(() -> Translation.msg("key")...)`), keys in the catalogue of the class's part (`data/strings/exiledSector/<part>/`), never literals.
- Magnitudes are placeholders pending balance; don't treat them as intended.
- The [player guide](docs/docs.md) only covers what a player would find confusing in play, look up, and not learn from a tooltip. Write it for players in in-game terms, with no class names, file paths, data files or code, at most two short paragraphs per section. When a mechanic it covers changes, update that section; most effect changes need no docs.md edit, and a new section only when it passes that test.
- Read `docs/tooltip_wording.md` before writing or changing any modifier, effect or stat line, and follow it. Keep descriptions short.
- Show node suggestions (new or changed nodes, notables, keystones) as a single-column table with one row per node: its name, then the effect lines its in-game tooltip would show, written to `docs/tooltip_wording.md`.
- Before writing or reviewing any flavour, description or dialog text (nodes, items, hull mods, anomalies, intel, crew or comm lines), load the `starsector-prose` skill, or read its installed instructions directly. Follow the skill's guidance. Existing repo flavour isn't a style model. A brief that asks an agent for such text says so too.
- The user approves every English flavour text by hand (node, item and hull mod descriptions). List each new or changed one in full for review, and treat it as a draft until it's approved. Translate it into zh_CN yourself with the first draft and again after every change the user makes; translations aren't reviewed.
- Icons and item art: make them only when asked. Each option is one existing image (vanilla or already-shipped mod art), never a weapon or ship sprite, and the only allowed edits are cropping, scaling, rotating, flipping, recolouring and a light glow on what's already there. Never key (cut parts out by colour or brightness), composite, stamp, layer or blend images together, or draw new shapes. Show 2-4 options per item at 128 and 64 px with each source file named, as one PNG image sent into the chat window (never an HTML page), and save nothing into `graphics/` until the user picks.
- Line endings: git stores LF and checks most files out as CRLF; that's expected, don't report or convert it. Only mixed endings within one file matter (the editor round-trip test fails on them). Edit keeps endings; `sed -i` and scripts splitting on `\n` don't, so write scripted edits back with the file's existing ending.
