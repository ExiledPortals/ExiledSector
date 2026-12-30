'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { execFileSync } = require('node:child_process');
const { parseArgs } = require('node:util');
const { checkPrivacy } = require('./check-privacy.cjs');

process.chdir(path.resolve(__dirname, '..'));
const windows = process.platform === 'win32';
const reportFile = 'target/verification.json';
const report = { startedAt: new Date().toISOString(), status: 'running', checks: [] };

/**
 * @sps verify.commit
 * @what Resolve a Git revision to a commit before using it as a comparison point.
 * @params ref - Revision supplied by the contributor or HEAD.
 * @sideEffects Runs Git in the project worktree.
 * @returns Full commit ID.
 * @throws Error - Git cannot resolve the revision to one commit.
 */
function commit(ref) {
  return execFileSync('git', ['rev-parse', '--verify', '--end-of-options', ref + '^{commit}'],
    { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'], windowsHide: true }).trim();
}

/**
 * @sps verify.save
 * @what Replace the local report with the latest verification state.
 * @params none
 * @sideEffects Writes target/verification.json.
 * @throws Error - The report cannot be written.
 */
function save() {
  fs.writeFileSync(reportFile, JSON.stringify(report, null, 2) + '\n');
}

/**
 * @sps verify.check
 * @what Run one check and record its outcome without stopping later independent checks.
 * @params name - Fixed check identifier used for its log filename.
 * @params action - Synchronous check accepting child process options and throwing on failure.
 * @sideEffects Runs the action, replaces its log, updates the report and prints one status line.
 * @throws Error - Local log or report I/O fails.
 */
function check(name, action) {
  const log = 'target/verification/' + name + '.log';
  const output = fs.openSync(log, 'w');
  const start = Date.now();
  const result = { name, log, status: 'passed', exitCode: 0 };
  try {
    action({ stdio: ['ignore', output, output], windowsHide: true });
  } catch (error) {
    result.status = 'failed';
    result.exitCode = error.status ?? null;
    fs.writeSync(output, '\n' + error.message + '\n');
  } finally {
    fs.closeSync(output);
  }
  result.durationMs = Date.now() - start;
  report.checks.push(result);
  save();
  console.log(result.status + ' ' + name + (result.status === 'failed' ? ' — see ' + log : ''));
}

/**
 * @sps verify.maven
 * @what Package the five modules under the Maven lock, preserving the root target directory.
 * @params options - Child process options directing output to the Maven log.
 * @sideEffects Runs the optional Windows helper, takes and releases a PID lock, runs Maven and tests, and may download dependencies and replace build products.
 * @throws Error - The helper, lock, Maven launcher or build fails.
 */
function maven(options) {
  const helper = process.env.EXILED_MAVEN_WAIT_SCRIPT;
  if (windows && helper) {
    if (!path.isAbsolute(helper)) throw new Error('EXILED_MAVEN_WAIT_SCRIPT needs an absolute path.');
    execFileSync('pwsh', ['-NoProfile', '-NonInteractive', '-File', helper, '-Wait'], options);
  }
  const lock = '.maven-build.lock';
  const owner = String(process.pid);
  fs.writeFileSync(lock, owner, { flag: 'wx' });
  try {
    const modules = 'exiledsector-core,exiledsector-skill-tree,exiledsector-hull-upgrades,exiledsector-star-charts,exiledsector-mod';
    if (windows) {
      // PowerShell launches Windows command scripts and handles spaces in IntelliJ paths.
      const script = `
        $ErrorActionPreference = 'Stop'
        $mvn = (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
        if (!$mvn) {
          $mvn = Get-ChildItem "$env:ProgramFiles/JetBrains/IntelliJ IDEA*/plugins/maven*/lib/maven3/bin/mvn.cmd" -ErrorAction SilentlyContinue |
            Select-Object -First 1 -ExpandProperty FullName
        }
        if (!$mvn) { throw 'Install Maven or IntelliJ IDEA with the Maven plugin.' }
        & $mvn -q -pl '${modules}' clean package
        exit $LASTEXITCODE`;
      execFileSync('pwsh', ['-NoProfile', '-NonInteractive', '-Command', script], options);
    } else {
      execFileSync('mvn', ['-q', '-pl', modules, 'clean', 'package'], options);
    }
  } finally {
    if (fs.readFileSync(lock, 'utf8').trim() === owner) fs.unlinkSync(lock);
  }
}

/**
 * @sps verify.editor
 * @what Invoke a fixed npm task in the editor project through the platform launcher.
 * @params args - npm subcommand and task arguments supplied by this script.
 * @params options - Child process options directing output to the check log.
 * @sideEffects Runs the editor task, which can write build or test caches.
 * @throws Error - npm cannot start or the task fails.
 */
function editor(args, options) {
  const task = ['--prefix', 'tools/editor', ...args];
  if (windows) execFileSync('cmd.exe', ['/d', '/c', 'npm.cmd', ...task], options);
  else execFileSync('npm', task, options);
}

fs.mkdirSync('target/verification', { recursive: true });
save();
try {
  const { values } = parseArgs({ options: { all: { type: 'boolean' }, base: { type: 'string', default: 'HEAD' } } });
  report.mode = values.all ? 'all' : 'quick';
  report.head = commit('HEAD');
  report.base = values.base === 'HEAD' ? report.head : commit(values.base);
  check('diff', opts => execFileSync('git', ['diff', '--check', report.base, '--'], opts));
  check('privacy', () => checkPrivacy(report.base));
  check('map', opts => execFileSync(process.execPath, ['scripts/repo-map.cjs', '--check'], opts));
  check('sps', opts => execFileSync(process.execPath, ['scripts/validate-sps.cjs', '--changed', '--base', report.base], opts));
  if (values.all) {
    check('sps-tests', opts => execFileSync(process.execPath, ['--test', 'scripts/sps.test.cjs'], opts));
    check('maven', maven);
    check('typecheck', opts => editor(['run', 'typecheck'], opts));
    check('editor-tests', opts => editor(['test', '--', '--no-file-parallelism', '--maxWorkers=1', '--testTimeout=180000'], opts));
  }
  report.status = report.checks.some(result => result.status === 'failed') ? 'failed' : 'passed';
  process.exitCode = report.status === 'passed' ? 0 : 1;
} catch (error) {
  report.status = 'error';
  report.error = error.message;
  console.error(error.message);
  process.exitCode = 2;
} finally {
  save();
  console.log('Report ' + reportFile);
}
