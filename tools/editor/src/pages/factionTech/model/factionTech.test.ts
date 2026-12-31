import { describe, expect, it } from 'vitest';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { FACTION_TECH_RESOURCE, parseOverridesCsv, serializeOverridesCsv, setMarketOverride, setOverride, techRows } from './factionTech.ts';

const OVERRIDES_CSV = 'faction,market,tech,note,colour\niron_legion,,40,,red\nhegemony,yes,60,,\n';

describe(FACTION_TECH_RESOURCE, () => {
  it('saves the unchanged file byte for byte', () => {
    const text = readRepositoryFile('data/config/exiledSector/npc_faction_tech.csv', { stripByteOrderMark: true });
    expect(serializeOverridesCsv(parseOverridesCsv(text))).toBe(text);
  });

  it('keeps the row of a faction in place while its override is cleared and typed again', () => {
    const overrides = parseOverridesCsv(OVERRIDES_CSV);
    setOverride(overrides, 'iron_legion', null);
    setOverride(overrides, 'iron_legion', 45);
    expect(serializeOverridesCsv(overrides)).toBe(OVERRIDES_CSV.replace('40', '45'));
  });

  it('leaves a faction without market, tech and note out of the file', () => {
    const overrides = parseOverridesCsv(OVERRIDES_CSV);
    setOverride(overrides, 'iron_legion', null);
    setMarketOverride(overrides, 'pirates', true);
    setMarketOverride(overrides, 'pirates', null);
    expect(serializeOverridesCsv(overrides)).toBe('faction,market,tech,note,colour\nhegemony,yes,60,,\n');
  });

  it('keeps showing a faction that is not loaded while its override is empty', () => {
    const overrides = parseOverridesCsv(OVERRIDES_CSV);
    setOverride(overrides, 'iron_legion', null);
    expect(techRows([], overrides).map((row) => [row.faction.id, row.override, row.loaded])).toEqual([
      ['iron_legion', null, false],
      ['hegemony', 60, false],
    ]);
  });
});
