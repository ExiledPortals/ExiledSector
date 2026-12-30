'use strict';

const { inventory } = require('./repo-map.cjs');

const fields = ['sps', 'what', 'params', 'sideEffects', 'returns', 'pre', 'post', 'throws', 'invariants'];
const placeholder = /^(?:todo|tbd|fixme|n\/a|\.{3}|-|\?)\.?$/i;

/**
 * @sps validator.check
 * @what Check one adjacent SPS block against the declaration reported by the language parser.
 * @params entry - Callable inventory record, including the comment and signature.
 * @params identifiers - Set of SPS identifiers already seen in this file.
 * @sideEffects Records the identifier for duplicate detection.
 * @returns A list of structural problems, empty when the block passes.
 */
function check(entry, identifiers) {
  if (!entry.spec) return ['missing SPS'];
  const errors = [];
  const tags = new Map(fields.map(field => [field, []]));
  for (const line of entry.spec.split('\n')) {
    const match = line.trim().match(/^@(\w+)\b\s*(.*)$/);
    if (!match || !tags.has(match[1])) continue;
    const [, field, value] = match;
    const empty = /^none$/i.test(value) && !['sideEffects', 'params'].includes(field);
    if (empty || !value || placeholder.test(value)) errors.push('empty or placeholder @' + field);
    tags.get(field).push(value);
  }
  for (const field of ['sps', 'what', 'params', 'sideEffects', ...(entry.returns ? ['returns'] : [])]) {
    if (!tags.get(field).length) errors.push('missing @' + field);
  }
  for (const field of ['sps', 'what', 'sideEffects', 'returns']) {
    if (tags.get(field).length > 1) errors.push('duplicate @' + field);
  }
  const [id] = tags.get('sps');
  if (id) {
    if (!/^[A-Za-z0-9][A-Za-z0-9_.:-]*$/.test(id)) errors.push('invalid @sps identifier');
    if (identifiers.has(id)) errors.push('duplicate @sps ' + id);
    identifiers.add(id);
  }
  if (entry.file.endsWith('.java') && !entry.returns && tags.get('returns').length) {
    errors.push('unexpected @returns on constructor or void method');
  }

  for (const field of ['params', 'throws']) {
    const values = tags.get(field);
    const expected = entry[field];
    if (field === 'params' && !expected.length) {
      if (values.length !== 1 || values[0] !== 'none') errors.push('use @params none');
      continue;
    }
    const seen = new Set();
    for (const value of values) {
      const match = /^(\S+)\s+-\s+(.+)$/.exec(value);
      if (!match || placeholder.test(match[2]) || /^none$/i.test(match[2])) {
        errors.push('expected @' + field + ' name - description');
        continue;
      }
      const name = match[1];
      if (seen.has(name)) errors.push('duplicate @' + field + ' ' + name);
      if (field === 'params' && !expected.includes(name)) errors.push('unknown parameter ' + name);
      seen.add(name);
    }
    for (const name of expected) {
      if (!seen.has(name)) errors.push('missing @' + field + ' ' + name);
    }
  }
  return errors;
}

/**
 * @sps validator.validate
 * @what Collect per-declaration findings, checking changed identifiers against untouched siblings first.
 * @params entries - Inventory of all files selected by the requested scan, in file order.
 * @sideEffects none
 * @returns Counts of checked and failing declarations and all file and location diagnostics.
 */
function validate(entries) {
  const identifiers = new Map();
  for (const entry of entries) {
    if (!identifiers.has(entry.file)) identifiers.set(entry.file, new Set());
    if (entry.changed === false) {
      const id = entry.spec.match(/^[ \t]*@sps[ \t]+(\S+)/m)?.[1];
      if (id) identifiers.get(entry.file).add(id);
    }
  }
  const failures = [];
  let checked = 0;
  for (const entry of entries) {
    if (entry.changed === false) continue;
    checked++;
    const errors = check(entry, identifiers.get(entry.file));
    if (errors.length) {
      const { file, line, column, name } = entry;
      failures.push({ file, line, column, name, errors });
    }
  }
  return { checked, failed: failures.length, failures };
}

module.exports = { validate };

if (require.main === module) {
  try {
    const args = process.argv.slice(2);
    const json = args.includes('--json');
    const flags = args.filter(arg => arg !== '--json');
    const full = flags[0] === '--full';
    if (full || ['--changed', '--incremental'].includes(flags[0])) flags.shift();
    let base = full ? null : 'HEAD';
    if (!full && flags[0] === '--base' && flags.length === 2 && flags[1]) {
      base = flags[1];
    } else if (flags.length) {
      throw new Error('Usage: node scripts/validate-sps.cjs [--changed [--base REF] | --full] [--json]');
    }
    const report = validate(inventory(undefined, base));
    if (json) {
      console.log(JSON.stringify(report));
    } else {
      for (const { file, line, column, name, errors } of report.failures.slice(0, 20)) {
        console.log(`${file}:${line}:${column} ${name} — ${errors.join(', ')}`);
      }
      if (report.failed > 20) console.log('Use --json to see all findings.');
      console.log(`SPS ${full ? 'full' : 'changed vs ' + base} | ${report.checked} checked | ${report.failed} failed`);
    }
    process.exitCode = report.failed ? 1 : 0;
  } catch (error) {
    console.error(error.message);
    process.exitCode = 2;
  }
}
