# Structured Programming Specification (SPS)

Every in-scope callable requires a specification of its actual behavior. This rule applies to people, agents and coding tools. The [validator](scripts/validate-sps.cjs) decides structural compliance. Reviewers verify meaning against the code, its callers and behavior tests.

## Making a change

1. Read the existing specification and implementation before editing. Check the [repository map](REPO_MAP.md) for related data, call sites and tests.
2. Document every new or modified callable in the same change. Update the contract when the signature, behavior or effects change. Cover every parameter, including optional, unused, callback and variadic parameters.
3. Keep accurate guarantees. Explain any justified removal or weakening in the change description. Never invent guarantees or generate placeholder contracts to reduce a violation count.
4. Respect generated files and dependency boundaries. Edit the generator when appropriate. Keep local outputs out of source control.
5. Run the applicable checks below and the relevant project tests. Fix failures introduced by the change before declaring it complete. Report remaining historical gaps separately.

## Write the contract

Place a block comment immediately above the declaration, before annotations, decorators, modifiers or the binding. Use `/* ... */` or `/** ... */` in Java and JavaScript-family files, and `<# ... #>` in PowerShell. Write one field per line. A leading `*` is optional. Keep each field's value on the same line. Existing documentation can share the block.

```java
/*
 * @sps cargo.units-per-batch
 * @what Count complete batches of a positive size in a nonnegative stock quantity.
 * @params units - Number of units in stock.
 * @params size - Units consumed by one batch.
 * @pre units is nonnegative.
 * @sideEffects none
 * @returns Complete batches, discarding leftover units.
 * @throws IllegalArgumentException - size is zero or negative.
 */
static int batches(int units, int size) {
    if (size <= 0) throw new IllegalArgumentException("size");
    return units / size;
}
```

| Field | Requirement |
| --- | --- |
| `@sps` | One stable identifier unique within the file, including across overloads. Start with a letter or digit. Use ASCII letters, digits, periods, hyphens, underscores or colons. |
| `@what` | State the responsibility in terms a caller can use. |
| `@params` | One `name - meaning` per parameter using the exact spelling. For zero parameters write `@params none`. |
| `@sideEffects` | Describe mutations, I/O, logging, network or database operations, game state and other observable effects. Write `none` if there are none. |
| `@returns` | Required for results, including promises and iterators. Describe special cases such as null or empty results. Omit for Java constructors and void methods. |
| `@pre` | State meaningful caller obligations, including lifecycle or thread requirements. |
| `@post` | State meaningful guarantees on successful completion. |
| `@throws` | One `ExceptionType - condition` per expected error type. Use simple names for declared Java exceptions. Include relevant unchecked and propagated errors. |
| `@invariants` | Record any state or relationships the operation must preserve. |

Structural checks cover required fields, blank values, common placeholders, parameter names, duplicate identifiers in a file, syntactically visible returns and declared Java exceptions. Preconditions, postconditions, invariants, hidden effects, implicit PowerShell pipeline output and exceptions without a declaration need human review. A passing check alone cannot establish accuracy.

## Scope and inventory

The [shared inventory](scripts/repo-map.cjs) scans Git-tracked files and non-ignored untracked files in this checkout, including tests, tools and executable analysis scripts. Parsers read source without executing the indexed code.

| Source | Included declarations |
| --- | --- |
| Java 17 (`.java`) | Explicit methods and constructors, including interfaces, annotation members, compact record constructors and members of nested, local and anonymous classes. |
| JavaScript and TypeScript (`.js`, `.jsx`, `.mjs`, `.cjs`, `.ts`, `.tsx`, `.mts`, `.cts`) | Functions, named or directly bound expressions and arrows, methods, constructors, accessors, overloads, interface methods and call or construct signatures. Document each local name bound by destructuring. For an empty pattern use `argN` with the one-based parameter position. |
| PowerShell (`.ps1`, `.psm1`) | Named functions, filters, class methods and constructors, including parameters declared in a `param` block. Use names without `$`. |

Anonymous inline callbacks, Java lambdas and initializers, implicit compiler members, standalone function type expressions and anonymous script blocks have no separate declaration contract. Describe their effects in the enclosing operation.

Skip dependency, cache and output directories (`node_modules`, `vendor`, `coverage`, `dist`, `out`, `generated`, `generated-sources`, `libs`, `jars`, `.idea`, `.git`, `build` and `target`). Java packages named `build` or `target` inside Maven source trees remain in scope. Filenames containing `.generated.` and files whose opening comment starts with `@generated`, `<auto-generated` or `Generated … do not edit` are excluded. Never add an exclusion to bypass validation.

## Run the checks

Use Git and Node.js 22.13 or newer. A complete scan also needs a JDK 17 (set `JAVA_HOME` to the JDK or put its `java` on PATH), PowerShell 7 (`pwsh`), and the editor's pinned TypeScript dependency. Install it with `npm ci --prefix tools/editor --ignore-scripts` when the editor dependencies are absent. Incremental scans only load parsers for selected sources. No game installation or Maven build is required.

| Mode | Command | Use |
| --- | --- | --- |
| A | `node scripts/validate-sps.cjs --changed` | Check new and modified declarations against `HEAD` during development. |
| A | `node scripts/validate-sps.cjs --changed --base <commit>` | Check a whole branch against its merge base with the target branch. In CI, fetch the base commit and pass its SHA explicitly. |
| B | `node scripts/validate-sps.cjs --full` | Check every in-scope declaration for audits and release verification, including historical gaps. |
| Tool tests | `node --test scripts/sps.test.cjs` | Exercise the parsers, filters, change detection and validation in disposable Git worktrees. |

Mode A compares the current working files, including staged, unstaged and untracked changes, to a commit. It checks the resulting contents, so run against a clean checkout of the proposed commit in CI if staging only part of a file. A change to a declaration, its body or its SPS triggers review. Changes to line numbers alone leave other declarations alone. Moved files count as new. A deleted declaration needs no new spec. Changes inside nested declarations also affect their enclosing bodies.

Both modes rebuild the inventory from source. Exit codes are `0` for a pass, `1` for violations and `2` for a usage, input or parser error. Add `--json` for all findings with paths, lines, columns and names. Text output shows the first 20 failures and totals. Use `node scripts/repo-map.cjs --find ShipTrees.allocate` for focused lookup. For automation, `node scripts/repo-map.cjs` writes `target/repo-map.json` and regenerates the tracked [map](REPO_MAP.md) and [roadmap](docs/plans/roadmap.md). Pass `--json` or `--changed [base]` to stream inventory records instead. Never hand-edit generated output.

## Initial baseline

At `eca9e97fb`, 34,869 pre-existing declarations lacked SPS. The breakdown was 33,460 Java, 1,390 JavaScript or TypeScript and 19 PowerShell. These numbers record the initial audit. They are never subtracted from validation results. Mode A must pass for new work. Mode B continues to report and fail on every outstanding violation until the backlog is cleared. Record its result explicitly when reviewing a release.
