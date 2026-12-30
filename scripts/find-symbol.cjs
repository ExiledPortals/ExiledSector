'use strict';

const { posix: path } = require('node:path');

/**
 * @sps map.contract
 * @what Read the SPS identifier and purpose from a normalized inventory comment for display and search.
 * @params spec - Adjacent comment text or an empty string when no specification is present.
 * @sideEffects none
 * @returns Display fields with empty strings for missing tags.
 */
function contract(spec = '') {
  return {
    id: spec.match(/^[ \t]*@sps[ \t]+(\S+)/m)?.[1] ?? '',
    purpose: spec.match(/^[ \t]*@what[ \t]+(.+)/m)?.[1].trim() ?? ''
  };
}

/**
 * @sps map.find-contract
 * @what Look up contracts by exact identifier, symbol, method name or repository-relative source location.
 * @params term - Case-insensitive lookup key, including file:line or file:line:column to disambiguate a declaration.
 * @params entries - Current inventory records in source order.
 * @sideEffects none
 * @returns The sole match with its source contract, up to five matching signatures for ambiguous queries, or a no-match message.
 */
function findContract(term, entries) {
  const key = term.trim().toLowerCase().replaceAll('\\', '/').replace(/^\.\//, '');
  const matches = entries.filter(({ name, file, line, column, spec }) =>
    key && (name.toLowerCase() === key || name.toLowerCase().endsWith('.' + key) ||
      (file + ':' + line).toLowerCase() === key || (file + ':' + line + ':' + column).toLowerCase() === key ||
      contract(spec).id.toLowerCase() === key));
  if (!matches.length) return 'No matching declaration or SPS identifier.';
  const lines = matches.slice(0, 5).map(({ file, line, column, name, params, spec }) => {
    const signature = file + ':' + line + ':' + column + '  ' + name + '(' + params.join(', ') + ')';
    if (matches.length === 1) return signature + '\n' + (spec || 'Missing SPS');
    const { id, purpose } = contract(spec);
    return signature + '  ' + (id ? '@sps ' + id + ' ' + purpose : 'Missing SPS');
  });
  if (matches.length > 1) lines.push(matches.length + ' matches. Use --sps file:line:column for one contract.');
  return lines.join('\n');
}

/**
 * @sps map.find-symbol
 * @what Rank file, symbol, SPS identifier and purpose matches ignoring case, adding tests named after matching sources.
 * @params term - File name, relative path, symbol, specification ID or purpose text to look up.
 * @params entries - Inventory declarations with file, name, one-based line and adjacent specification.
 * @params files - Repository-relative paths with slash separators, including data and documentation.
 * @sideEffects none
 * @returns Up to ten location strings, one best match per file, or an empty array for blank or unmatched input.
 */
function findSymbol(term, entries, files) {
  const query = term.trim().toLowerCase().replaceAll('\\', '/').replace(/^\.\//, '');
  if (!query) return [];

  const hits = new Map();
  const tests = new Map();
  for (const file of files) {
    const relative = file.toLowerCase();
    const { base, name } = path.parse(relative);
    const test = base.match(/^(.+?)(?:test\.java|\.(?:test|spec)\.[cm]?[jt]sx?)$/);
    if (test) {
      if (!tests.has(test[1])) tests.set(test[1], []);
      tests.get(test[1]).push(file);
    }
    if (!relative.includes(query)) continue;
    let rank = 8;
    if (relative === query || base === query || name === query) rank = 0;
    else if (base.startsWith(query)) rank = 4;
    else if (base.includes(query)) rank = 6;
    hits.set(file, { rank, text: file });
  }

  for (const { file, name, line, spec } of entries) {
    const symbol = name.toLowerCase();
    if (!spec && !symbol.includes(query)) continue;
    const { id, purpose } = contract(spec);
    let rank;
    if (id.toLowerCase() === query) rank = 1;
    else if (symbol === query || symbol.endsWith('.' + query)) rank = 2;
    else if (symbol.includes(query) || id.toLowerCase().includes(query)) rank = 7;
    else if (purpose.toLowerCase().includes(query)) rank = 9;
    else continue;
    if (!hits.has(file) || hits.get(file).rank > rank) {
      const summary = id ? '  @sps ' + id + ' ' + purpose : '  Missing SPS';
      hits.set(file, { rank, text: file + ':' + line + '  ' + name + summary });
    }
  }

  // A test may live in a different module. Keep its own match if that is stronger.
  for (const [file, { rank }] of [...hits]) {
    const stem = path.parse(file).name.toLowerCase();
    for (const test of tests.get(stem) ?? []) {
      if (!hits.has(test) || hits.get(test).rank > rank + 1) {
        hits.set(test, { rank: rank + 1, text: test });
      }
    }
  }
  return [...hits.values()].sort((a, b) => a.rank - b.rank || a.text.localeCompare(b.text))
    .slice(0, 10).map(hit => hit.text);
}

module.exports = { findSymbol, findContract };
