'use strict';

const { spawnSync, execFileSync } = require('node:child_process');

// Use Git's text detection and ignore rules. Never copy matched lines into reports.
const patterns = [
  String.raw`(^|[^a-z0-9_])[a-z]:[\\/]+[a-z0-9_. -]`,
  String.raw`/(Users|home|Volumes|mnt/[a-z]|private/var/folders)/[a-z0-9_.-]+/`,
  String.raw`[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}`,
  String.raw`(co-authored-[b]y:.*|generated (by|with) |(written|drafted|authored) by )(claude|copilot|codex|chatgpt|openai|anthropic|gemini|ai\b)`
];

/**
 * @sps verify.privacy
 * @what Flag likely local paths, email addresses and tool credits in working text, the staged snapshot and proposed commits.
 * @params base - Resolved Git commit excluded from the range ending at HEAD.
 * @sideEffects Reads Git files and history, reports matching filenames and commit IDs.
 * @throws Error - Git fails, a pattern matches or a commit identity lacks a GitHub no-reply address.
 */
function checkPrivacy(base) {
  const hits = [];
  const snapshots = ['--untracked'];
  const staged = spawnSync('git', ['diff', '--cached', '--quiet'], { windowsHide: true });
  if (staged.status === 1) snapshots.push('--cached');
  else if (staged.status !== 0) throw new Error('Could not check the Git index.');
  const log = execFileSync('git', ['log', '--format=%H%x00%ae%x00%ce%x00%an%n%cn%n%B', '-z', base + '..HEAD'],
    { encoding: 'utf8', windowsHide: true, maxBuffer: 16 * 1024 * 1024 });
  const fields = log.split('\0');
  const suspect = new RegExp(patterns.join('|'), 'i');
  for (let i = 0; i + 3 < fields.length; i += 4) {
    const [id, author, committer, message] = fields.slice(i, i + 4);
    snapshots.push(id);
    if (suspect.test(message) || [author, committer].some(email => !/^[^@\s]+@users\.noreply\.github\.com$/i.test(email))) {
      hits.push('commit ' + id.slice(0, 12));
    }
  }
  for (const snapshot of snapshots) {
    const grep = spawnSync('git', ['grep', '-IlziE', ...patterns.flatMap(p => ['-e', p]), snapshot, '--'],
      { encoding: 'utf8', windowsHide: true });
    if (grep.error || ![0, 1].includes(grep.status)) throw new Error('Could not inspect project text with git grep.');
    for (const file of grep.stdout.split('\0')) {
      if (file) hits.push(snapshot === '--cached' ? 'staged ' + file : file);
    }
  }
  if (hits.length) throw new Error('Check local paths, email or attribution in:\n' + hits.join('\n'));
}

module.exports = { checkPrivacy };
