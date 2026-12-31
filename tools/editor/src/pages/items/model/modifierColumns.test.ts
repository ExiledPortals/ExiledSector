import { describe, expect, it } from 'vitest';
import {
  ENGRAMS_FILE,
  ID_ALIASES_FILE,
  modifierFileIds,
  parseModifierColumnsCsv,
  PREFIX_REWARDS_FILE,
  serializeModifierColumnsCsv,
} from './modifierColumns.ts';
import { columnReferences } from './modifierReferences.ts';
import {
  isReferenced,
  isRolled,
  modifierUsage,
  referenceIssues,
  referencingFileNames,
  renameModifierReferences,
  usageGroups,
  usageRollSource,
  usedByText,
} from './modifierUsage.ts';
import { modifierById, parseModifiersCsv } from './modifiers.ts';

const ENGRAMS_CSV =
  'id,name,hull_item,unlocked_weapon,unlocked_lpc,min_tier,note\r\n' +
  'debris,Anomalous Debris,HULL_MULT_DEBRIS,UNLOCKED_WEAPON_DEBRIS,UNLOCKED_LPC_DEBRIS,3,"keep, this"\r\n' +
  'husk,Husk,ARMOR_FLAT_HUSK,,,1,\r\n';
const REWARDS_CSV = 'id,difficulty,item_quantity\nCHART_FLEETS,4,10\nCHART_BOSS,8,20\n';
const ALIASES_CSV = 'alias,id\nHULL_OLD,HULL_MULT_DEBRIS\nHULL_OLDER,HULL_MULT_DEBRIS\nARMOR_OLD,ARMOR_FLAT_HUSK\n';

describe('files that name modifiers in plain columns', () => {
  it('renames a modifier in engrams.csv and keeps every other cell', () => {
    const engrams = parseModifierColumnsCsv(ENGRAMS_CSV, ENGRAMS_FILE);

    expect(renameModifierReferences(columnReferences(engrams), 'HULL_MULT_DEBRIS', 'HULL_MULT_WRECK')).toBe(1);
    expect(serializeModifierColumnsCsv(engrams)).toBe(ENGRAMS_CSV.replace('HULL_MULT_DEBRIS', 'HULL_MULT_WRECK'));
  });

  it('renames the modifier a star_chart_prefix_rewards.csv row is keyed by', () => {
    const rewards = parseModifierColumnsCsv(REWARDS_CSV, PREFIX_REWARDS_FILE);

    expect(renameModifierReferences(columnReferences(rewards), 'CHART_FLEETS', 'CHART_EXTRA_FLEETS')).toBe(1);
    expect(serializeModifierColumnsCsv(rewards)).toBe(REWARDS_CSV.replace('CHART_FLEETS', 'CHART_EXTRA_FLEETS'));
  });

  it('points every older alias at the new id of its target', () => {
    const aliases = parseModifierColumnsCsv(ALIASES_CSV, ID_ALIASES_FILE);

    expect(renameModifierReferences(columnReferences(aliases), 'HULL_MULT_DEBRIS', 'HULL_MULT_WRECK')).toBe(2);
    expect(serializeModifierColumnsCsv(aliases)).toBe(ALIASES_CSV.replaceAll('HULL_MULT_DEBRIS', 'HULL_MULT_WRECK'));
  });

  it('counts an engram as a roll source, but not a reward row or an alias', () => {
    const usage = modifierUsage([
      ...columnReferences(parseModifierColumnsCsv(ENGRAMS_CSV, ENGRAMS_FILE)),
      ...columnReferences(parseModifierColumnsCsv('alias,id\nHULL_OLD,HULL_MULT_DEBRIS\nCREW_OLD,CREW_PERCENT\n', ID_ALIASES_FILE)),
      ...columnReferences(parseModifierColumnsCsv(REWARDS_CSV, PREFIX_REWARDS_FILE)),
    ]);

    expect(usageGroups(usage.get('HULL_MULT_DEBRIS'))).toEqual([
      { kind: 'engram', owners: ['Anomalous Debris'] },
      { kind: 'alias', owners: ['Older id HULL_OLD in modifier_id_aliases.csv'] },
    ]);
    expect(usageRollSource(usage.get('HULL_MULT_DEBRIS'))).toBe('engram');
    expect(isRolled(usage.get('HULL_MULT_DEBRIS'))).toBe(true);
    for (const id of ['CREW_PERCENT', 'CHART_BOSS']) {
      expect(isRolled(usage.get(id)), id).toBe(false);
      expect(isReferenced(usage.get(id)), id).toBe(true);
    }
    expect(usedByText(usage.get('CHART_BOSS'))).toBe('star_chart_prefix_rewards.csv');
  });

  it('lists only the files that name the modifier', () => {
    const references = [
      ...columnReferences(parseModifierColumnsCsv(ENGRAMS_CSV, ENGRAMS_FILE)),
      ...columnReferences(parseModifierColumnsCsv(ALIASES_CSV, ID_ALIASES_FILE)),
    ];

    expect(referencingFileNames(references, 'HULL_MULT_DEBRIS')).toEqual(['engrams.csv', 'modifier_id_aliases.csv']);
    expect(referencingFileNames(references, 'UNLOCKED_LPC_DEBRIS')).toEqual(['engrams.csv']);
    expect(referencingFileNames(references, 'ELSEWHERE')).toEqual([]);
  });

  it('reports a missing or wrong modifier, but not one another modifier file holds', () => {
    const catalogue = modifierById(
      parseModifiersCsv('id,affix,scopes,lines,name\nHULL_MULT_DEBRIS,implicit,hull_item,HULL_MULT:1:2,\nARMOR_FLAT_HUSK,prefix,doctrine,ARMOR_FLAT:1:2,\n').modifiers,
    );
    const otherFiles = new Map([['UNLOCKED_WEAPON_DEBRIS', 'weapon_modifiers.csv']]);

    expect(referenceIssues(columnReferences(parseModifierColumnsCsv(ENGRAMS_CSV, ENGRAMS_FILE)), catalogue, otherFiles)).toEqual([
      'Anomalous Debris lists HULL_MULT_DEBRIS as a prefix or suffix, but it is an implicit',
      'Anomalous Debris lists UNLOCKED_LPC_DEBRIS, which is not a modifier',
      'Husk lists ARMOR_FLAT_HUSK, which does not list hull_item in its item types',
    ]);
    expect(referenceIssues(columnReferences(parseModifierColumnsCsv('alias,id\nOLD,GONE\n', ID_ALIASES_FILE)), catalogue)).toEqual([
      'Older id OLD in modifier_id_aliases.csv lists GONE, which is not a modifier',
    ]);
  });

  it('reads the ids of a modifier file the page does not edit', () => {
    expect(modifierFileIds('id,affix,lines\nUNLOCKED_WEAPON_DEBRIS,prefix,X:1:2\n,,\nOTHER,suffix,Y:1:2\n')).toEqual(['UNLOCKED_WEAPON_DEBRIS', 'OTHER']);
  });
});
