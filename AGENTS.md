# Exiled Sector contributors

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

## Start small

- Check `git status -sb` and `git worktree list`. Leave other contributors' changes intact. Use focused subagents where available, assign separate paths and ask for short findings.
- Find a symbol, file or matching test with `node scripts/repo-map.cjs --find ShipTrees.allocate` (ten results maximum). For broader navigation use the [map](REPO_MAP.md) or [roadmap](docs/plans/roadmap.md). Read only relevant sections and linked files. Avoid loading whole inventories, logs or plan directories.
- See [CLAUDE.md](CLAUDE.md) for build, layout, testing and content conventions. [SPS_STANDARD.md](SPS_STANDARD.md) is mandatory for all contributors and tools. Read a contract with `node scripts/repo-map.cjs --sps <symbol-or-id>`. Check the source and document new or changed callables in the same patch.

## Generate and verify

- Update the roadmap when a feature starts, changes scope or ships. Give each active plan under `docs/plans/` a `# Title`, a blank line and a one-line `> Open · summary` or `> Proposal · summary`. On completion, add a brief result to [plan history](docs/plan-history.json), remove the finished plan and fix its links.
- Run `node scripts/repo-map.cjs` to regenerate both tracked guides and the local inventory. Never hand-edit the map, roadmap, inventories or verification reports. Resolve generated-file conflicts by merging inputs and regenerating.
- Run `node scripts/verify.cjs` for whitespace, privacy, generated guides and changed SPS contracts. It compares against HEAD by default. Use `--base <commit>` to include committed work and check commit messages and no-reply identities. Use `--all` to include tool tests, Maven packaging and editor checks. Read failed steps in `target/verification.json` and only their linked logs.
- Run the existing scenarios relevant to your change. Skip new tests for small increments. Extend a scenario for significant regressions and add a separate test only for a distinct failure mode requiring its own setup or diagnosis. Prioritize player-visible outcomes, save integrity and release data.

## Commit only substantial work

Only the coordinating agent stages changes, commits or pushes, with user authorization. Subagents leave edits unstaged. Keep minor edits local until a related feature, fix or refactor is complete and verified, unless the user explicitly requests a commit. Make one commit for that change, including its tests, docs and generated guides. Skip checkpoint, fixup and per-file commits. Exclude unrelated work, local reports, libraries and private configuration. Rewriting published history requires explicit approval.

Use a public handle and a no-reply Git identity. Review the diff and message for private details. Keep machine settings in environment variables. The graphics rename tool stages changes, so only the coordinator may run it with staging authorized.
