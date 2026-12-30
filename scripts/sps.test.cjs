'use strict';

const assert = require('node:assert/strict');
const { execFileSync } = require('node:child_process');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { test } = require('node:test');
const { inventory } = require('./repo-map.cjs');
const { validate } = require('./validate-sps.cjs');
const { projectFiles, syncGuides } = require('./guides.cjs');
const { findSymbol } = require('./find-symbol.cjs');

/**
 * @sps tests.repository
 * @what Create an isolated Git repository for a parser or change-detection test.
 * @params t - Node test context that owns cleanup.
 * @sideEffects Creates and initializes a temporary directory and schedules its removal after the test.
 * @returns Helpers for writing fixture files, running Git and inspecting the fixture inventory.
 * @throws Error - The filesystem or Git operation fails.
 */
function repository(t) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'exiled-sps-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  execFileSync('git', ['init', '-q'], { cwd: dir });
  execFileSync('git', ['config', 'core.autocrlf', 'false'], { cwd: dir });
  return {
    dir,
    /**
     * @sps tests.write
     * @what Write a source fixture with any missing parent folders.
     * @params file - Relative fixture path inside the disposable worktree.
     * @params text - UTF-8 contents.
     * @sideEffects Creates directories and writes the fixture.
     * @throws Error - A directory or file cannot be written.
     */
    write(file, text) {
      const dest = path.join(dir, file);
      fs.mkdirSync(path.dirname(dest), { recursive: true });
      fs.writeFileSync(dest, text);
    },
    /**
     * @sps tests.git
     * @what Run a fixture Git command with an isolated commit identity.
     * @params args - Command and arguments.
     * @sideEffects Starts Git in the temporary repository and can change its index and history.
     * @throws Error - Git fails.
     */
    git(...args) {
      execFileSync('git', ['-c', 'user.name=SPS', '-c', 'user.email=',
        '-c', 'commit.gpgsign=false', ...args], { cwd: dir });
    },
    /**
     * @sps tests.scan
     * @what Inspect the temporary repository with the production parsers.
     * @params base - Optional revision to compare with the current fixture.
     * @sideEffects Reads fixtures and invokes Git and any required parsers.
     * @returns The callable inventory for the requested scan.
     * @throws Error - Revision resolution or parsing fails.
     */
    scan(base) {
      return inventory(dir, base);
    },
  };
}

const spec = `/**
 * @sps example.increment
 * @what Add one to the input.
 * @params count - Starting count.
 * @sideEffects none
 * @returns The incremented count.
 */`;
const increment = 'export const increment = (count: number) => count + 1;';

test('guides track real files, reject manual drift and replace completed plans with summaries', t => {
  const { dir, write, git } = repository(t);
  const file = 'mod/src/main/java/exiledsector/skills/Empty.java';
  const plan = 'docs/plans/example.md';
  const roadmap = path.join(dir, 'docs/plans/roadmap.md');
  const dependency = '<dependency><groupId>starsector</groupId><artifactId>starfarer-api</artifactId><version>0.98.5a-RC10</version></dependency>';
  write('pom.xml', dependency + dependency.replace('starfarer-api', 'fs-common-obf').replace('RC10', 'RC11'));
  write('mod_info.json', '{"gameVersion":"0.98.5a","version":{"major":0,"minor":15,"patch":7}}');
  write('mod/pom.xml', '');
  write(file, 'class Empty {}');
  write('docs/plan-history.json', '{}');
  assert.throws(() => syncGuides(dir, projectFiles(dir), true), /one Starsector RC/);
  write('pom.xml', dependency);
  write(plan, '# Example\nUnexpected text\n> Open · Check the example.\n');
  assert.throws(() => syncGuides(dir, projectFiles(dir), true), /blank line/);
  write(plan, '# Example\n\n> Open · Check the example.\n');
  git('add', '.');
  assert.throws(() => syncGuides(dir, projectFiles(dir), true), /REPO_MAP.md and docs\/plans\/roadmap.md/);
  syncGuides(dir, projectFiles(dir), false);
  syncGuides(dir, projectFiles(dir), true);
  assert.deepEqual(findSymbol('Empty', [], projectFiles(dir)), [file]);
  assert.match(fs.readFileSync(path.join(dir, 'REPO_MAP.md'), 'utf8'), /skills/);
  assert.match(fs.readFileSync(roadmap, 'utf8'), /example.md/);
  write('docs/plans/roadmap.md', 'manual edit');
  assert.throws(() => syncGuides(dir, projectFiles(dir), true), /roadmap.md/);
  assert.equal(fs.readFileSync(roadmap, 'utf8'), 'manual edit');
  fs.unlinkSync(path.join(dir, plan));
  write('docs/plan-history.json', '{"Tools":["Checked the example."]}');
  syncGuides(dir, projectFiles(dir), false);
  const result = fs.readFileSync(roadmap, 'utf8');
  assert.doesNotMatch(result, /example.md/);
  assert.match(result, /Checked the example/);
  write('docs/plans/completed/example.md', '# Example');
  assert.throws(() => syncGuides(dir, projectFiles(dir), true), /plan-history.json/);
});

test('incremental checks ignore line shifts and detect new, staged and undocumented edits', t => {
  const repo = repository(t);
  const old = 'function keep() {}';
  const original = [old, spec, increment].join('\n');
  repo.write('tree file.ts', original);
  repo.write('removed.ts', old);
  repo.git('add', '.');
  repo.git('commit', '-qm', 'fixture');

  repo.write('tree file.ts', '\n' + original.replace('count + 1', 'count + 2'));
  repo.git('add', 'tree file.ts');
  repo.git('rm', '-q', 'removed.ts');
  repo.write('new.ts', 'function missing() {}');
  const staged = validate(repo.scan('HEAD'));
  assert.equal(staged.checked, 2);
  assert.deepEqual(staged.failures.map(f => f.name), ['missing']);

  repo.write('new.ts', '');
  repo.write('tree file.ts', old + '\n' + increment);
  const removed = validate(repo.scan('HEAD'));
  assert.equal(removed.checked, 1);
  assert.deepEqual(removed.failures[0].errors, ['missing SPS']);

  repo.write('tree file.ts', original + '\n' + spec + '\n' + increment.replace('increment', 'again'));
  assert.deepEqual(validate(repo.scan('HEAD')).failures[0].errors, ['duplicate @sps example.increment']);
  assert.equal(validate(repo.scan()).failed, 2);
});

test('signature changes and incomplete contracts produce specific diagnostics', t => {
  const repo = repository(t);
  const bad = spec.replace('count - Starting count.', 'old - Stale name.')
    .replace('@sideEffects none', '@sideEffects TODO').replace('@returns The incremented count.', '@pre');
  repo.write('edit.ts', bad + '\n' + increment);
  const [problem] = validate(repo.scan()).failures;
  assert.equal(problem.file, 'edit.ts');
  assert.equal(problem.line, 8);
  assert.deepEqual(problem.errors, [
    'empty or placeholder @sideEffects', 'empty or placeholder @pre', 'missing @returns',
    'unknown parameter old', 'missing @params count',
  ]);
  repo.write('edit.ts', spec.replace('The incremented count.', 'none') + '\n' + increment);
  assert.deepEqual(validate(repo.scan()).failures[0].errors, ['empty or placeholder @returns']);
  repo.write('edit.ts', spec.replace('the input.', 'the input from src/*.ts.') + '\noption ??= (count) => count + 1;');
  assert.deepEqual(validate(repo.scan()), { checked: 1, failed: 0, failures: [] });
  repo.write('edit.ts', 'function broken( {');
  assert.throws(() => repo.scan(), /edit\.ts:1:/);
});

test('compiler parsers keep real build packages, overloads and nested declarations, skipping generated files', t => {
  const repo = repository(t);
  repo.write('.gitignore', 'ignored.ts\n');
  for (const file of ['ignored.ts', 'target/src/main/java/bad.java', 'node_modules/bad.js', 'x.generated.ts']) {
    repo.write(file, 'this is not valid {');
  }
  repo.write('autogen.ts', '/**\n * @generated\n */\nfunction hidden() {}');
  const record = 'mod/src/main/java/acme/build/Thing.java';
  const source = `record Thing(int count) {
    Thing { }
    /** @sps example.read
     * @what Return the count.
     * @params none
     * @sideEffects none
     * @returns The count.
     */
    @Deprecated int read() throws java.io.IOException { return count; }
    int read(int fallback) { return fallback; }
    interface Nested { void signal(); }
  }`;
  repo.write(record, source);
  repo.write('view.tsx', `export const View = ({x: value}, ...rest) => <i>{value}</i>;
    class Test { outer() { returnLater(() => { return 3; }); } }`);
  repo.write('tools.ps1', `function Read-Value { param([string]$Key) return $Key }
    class Box { [void] Set([int]$n) {} }`);
  const entries = repo.scan();
  assert.deepEqual(entries.map(e => [e.name, e.params, e.returns]), [
    ['Thing.Thing', ['count'], false], ['Thing.read', [], true], ['Thing.read', ['fallback'], true],
    ['Thing.Nested.signal', [], false], ['Read-Value', ['Key'], true], ['Box.Set', ['n'], false],
    ['View', ['value', 'rest'], true], ['Test.outer', [], false],
  ]);
  assert.deepEqual(validate(entries).failures[1].errors, ['missing @throws IOException']);

  repo.git('add', record);
  repo.git('commit', '-qm', 'record');
  repo.write(record, source.replace('int count', 'long count'));
  const changed = repo.scan('HEAD').filter(e => e.file === record && e.changed);
  assert.deepEqual(changed.map(e => e.name), ['Thing.Thing']);
});
