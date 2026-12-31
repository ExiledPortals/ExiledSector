import { describe, expect, it } from 'vitest';
import {
  corruptionPoolTierIssues,
  HULL_ITEM_CORRUPTION_POOL,
  parseCorruptionPoolCsv,
  parseImplicitsCsv,
  serializeCorruptionPoolCsv,
  serializeImplicitsCsv,
} from './implicits.ts';
import { corruptionReferences } from './modifierReferences.ts';
import { isRolled, modifierUsage, referenceIssues, renameModifierReferences, usedByText } from './modifierUsage.ts';
import { modifierById, parseModifiersCsv } from './modifiers.ts';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { repositoryVocabulary, testVocabulary } from '../../../test/testVocabulary.ts';

const CONFIG_FOLDER = 'data/config/exiledSector';

function readConfigFile(fileName: string): string {
  return readRepositoryFile(`${CONFIG_FOLDER}/${fileName}`, { stripByteOrderMark: true });
}

const vocabulary = testVocabulary({
  effects: [
    { name: 'ARMOR_PERCENT', statMode: 'PERCENT', lowerIsBetter: false },
    { name: 'FLUX_CAPACITY_PERCENT', statMode: 'PERCENT', lowerIsBetter: false },
  ],
  itemTypes: ['subroutine', 'hull_item'],
  hullItemTypes: [
    { id: 'subroutine', section: false },
    { id: 'armor_plating', section: true },
    { id: 'shield_generator', section: true },
  ],
});

const catalogue = modifierById(
  parseModifiersCsv(
    'id,affix,scopes,lines,name\n' +
      'ARMOR_PERCENT_IMPLICIT,implicit,hull_item,ARMOR_PERCENT:5:10,\n' +
      'HYBRID_ARMOR_FLUX_CAPACITY,implicit,hull_item,ARMOR_PERCENT:1:2; FLUX_CAPACITY_PERCENT:1:2,\n' +
      'FLUX_CAPACITY_PERCENT_IMPLICIT,implicit,subroutine,FLUX_CAPACITY_PERCENT:1:2,\n' +
      'ARMOR_PERCENT,prefix,subroutine;hull_item,ARMOR_PERCENT:1:2,Plated\n',
  ).modifiers,
);

describe('hull item implicits', () => {
  it('saving the unchanged file reproduces it byte for byte', () => {
    const text = readConfigFile('hull_item_implicits.csv');
    const realVocabulary = repositoryVocabulary();
    expect(serializeImplicitsCsv(parseImplicitsCsv(text, realVocabulary))).toBe(text);
  });

  it('offers a row for every ship section but never for subroutines, and saves only rows with implicits', () => {
    const model = parseImplicitsCsv('section,implicits\narmor_plating,@ARMOR_PERCENT_IMPLICIT\n', vocabulary);

    expect(model.rows.map((row) => row.section)).toEqual(['armor_plating', 'shield_generator']);
    expect(serializeImplicitsCsv(model)).toBe('section,implicits\narmor_plating,@ARMOR_PERCENT_IMPLICIT\n');
  });
});

describe('subroutine corruption pool', () => {
  it('saving the unchanged file reproduces it byte for byte', () => {
    const text = readConfigFile('subroutine_corruption_implicits.csv');
    expect(serializeCorruptionPoolCsv(parseCorruptionPoolCsv(text))).toBe(text);
  });

  it('keeps a row listing several references as written instead of dropping any', () => {
    const text = 'implicit\n@FLUX_CAPACITY_PERCENT_IMPLICIT; @ARMOR_PERCENT_IMPLICIT\n';
    const model = parseCorruptionPoolCsv(text);

    expect(serializeCorruptionPoolCsv(model)).toBe(text);
  });

  it('counts pool entries as uses, renames them and reports dangling references', () => {
    const pool = parseCorruptionPoolCsv('implicit\n@FLUX_CAPACITY_PERCENT_IMPLICIT\n');
    const usage = modifierUsage(corruptionReferences([pool]));

    expect(isRolled(usage.get('FLUX_CAPACITY_PERCENT_IMPLICIT'))).toBe(true);
    expect(usedByText(usage.get('FLUX_CAPACITY_PERCENT_IMPLICIT'))).toBe('Subroutine corruption pool');
    const scopedToHullItems = parseModifiersCsv('id,affix,scopes,lines,name\nFLUX_CAPACITY_PERCENT_IMPLICIT,implicit,hull_item,FLUX_CAPACITY_PERCENT:1:2,\n');
    expect(referenceIssues(corruptionReferences([pool]), modifierById(scopedToHullItems.modifiers))).toEqual([
      'Subroutine corruption pool lists FLUX_CAPACITY_PERCENT_IMPLICIT, which does not list subroutine in its item types',
    ]);

    expect(renameModifierReferences(corruptionReferences([pool]), 'FLUX_CAPACITY_PERCENT_IMPLICIT', 'FLUX_CAPACITY_PERCENT_SUBROUTINE_IMPLICIT')).toBe(1);
    expect(pool.entries.map((entry) => entry.implicit)).toEqual([{ modifierId: 'FLUX_CAPACITY_PERCENT_SUBROUTINE_IMPLICIT' }]);
    expect(referenceIssues(corruptionReferences([pool]), catalogue)).toEqual([
      'Subroutine corruption pool lists FLUX_CAPACITY_PERCENT_SUBROUTINE_IMPLICIT, which is not a modifier',
    ]);
  });
});

describe('corruption pool tier overrides', () => {
  it('reads hand-made tier rows, keeps a blank override blank and adds a column only once an override is set', () => {
    const text = 'implicit,tier_2,tier_3\n@ARMOR_PERCENT_IMPLICIT,,@ARMOR_PERCENT_BIG_IMPLICIT\n@HULL_PERCENT_IMPLICIT,,\n';
    const model = parseCorruptionPoolCsv(text, HULL_ITEM_CORRUPTION_POOL);
    const older = parseCorruptionPoolCsv('implicit\n@ARMOR_PERCENT_IMPLICIT\n', HULL_ITEM_CORRUPTION_POOL);

    expect(model.entries.map((entry) => entry.tierOverrides)).toEqual([{ tier_3: { modifierId: 'ARMOR_PERCENT_BIG_IMPLICIT' } }, {}]);
    expect(serializeCorruptionPoolCsv(model)).toBe(text);
    expect(serializeCorruptionPoolCsv(older)).toBe('implicit\n@ARMOR_PERCENT_IMPLICIT\n');
    older.entries[0].tierOverrides.tier_2 = { modifierId: 'ARMOR_PERCENT_MID_IMPLICIT' };
    expect(serializeCorruptionPoolCsv(older)).toBe('implicit,tier_2\n@ARMOR_PERCENT_IMPLICIT,@ARMOR_PERCENT_MID_IMPLICIT\n');
  });

  it('reads and keeps the tier a row starts at', () => {
    const text = 'implicit,first_tier,tier_2,tier_3\n@ARMOR_PERCENT_IMPLICIT,,,\n@AURA_IMPLICIT,2,,@AURA_BIG_IMPLICIT\n';
    const model = parseCorruptionPoolCsv(text, HULL_ITEM_CORRUPTION_POOL);

    expect(model.entries.map((entry) => entry.firstTier)).toEqual(['', '2']);
    expect(serializeCorruptionPoolCsv(model)).toBe(text);
    model.entries[0].firstTier = '3';
    expect(serializeCorruptionPoolCsv(model)).toBe('implicit,first_tier,tier_2,tier_3\n@ARMOR_PERCENT_IMPLICIT,3,,\n@AURA_IMPLICIT,2,,@AURA_BIG_IMPLICIT\n');
  });

  it('counts, renames and checks the hand-made tier rows like the base entry', () => {
    const pool = parseCorruptionPoolCsv('implicit,tier_3\n@ARMOR_PERCENT_IMPLICIT,@ARMOR_PERCENT_BIG_IMPLICIT\n', HULL_ITEM_CORRUPTION_POOL);

    expect(usedByText(modifierUsage(corruptionReferences([pool])).get('ARMOR_PERCENT_BIG_IMPLICIT'))).toBe('Hull item corruption pool');
    expect(renameModifierReferences(corruptionReferences([pool]), 'ARMOR_PERCENT_BIG_IMPLICIT', 'ARMOR_PERCENT_HUGE_IMPLICIT')).toBe(1);
    expect(serializeCorruptionPoolCsv(pool)).toBe('implicit,tier_3\n@ARMOR_PERCENT_IMPLICIT,@ARMOR_PERCENT_HUGE_IMPLICIT\n');
    expect(referenceIssues(corruptionReferences([pool]), catalogue)).toContain('Hull item corruption pool lists ARMOR_PERCENT_HUGE_IMPLICIT, which is not a modifier');
  });

  it('flags a hand-made tier that lacks an effect of its base', () => {
    const pool = parseCorruptionPoolCsv('implicit,tier_2,tier_3\n@HYBRID_ARMOR_FLUX_CAPACITY,@ARMOR_PERCENT_IMPLICIT,@HYBRID_ARMOR_FLUX_CAPACITY\n', HULL_ITEM_CORRUPTION_POOL);

    expect(corruptionPoolTierIssues([pool], catalogue)).toEqual([
      'Hull item corruption pool uses ARMOR_PERCENT_IMPLICIT for tier 2 of HYBRID_ARMOR_FLUX_CAPACITY, but it lacks FLUX_CAPACITY_PERCENT',
    ]);
  });

  it('flags a modifier that takes the id of a generated tier, but not of a tier the row skips or makes by hand', () => {
    const tierIds = ['ARMOR_PERCENT_IMPLICIT_TIER_2', 'ARMOR_PERCENT_IMPLICIT_TIER_3'];
    const withTiers = modifierById(
      parseModifiersCsv(`id,affix,scopes,lines,name\n${['ARMOR_PERCENT_IMPLICIT', ...tierIds].map((id) => `${id},implicit,hull_item,ARMOR_PERCENT:5:10,\n`).join('')}`).modifiers,
    );
    const issuesOf = (rows: string) => corruptionPoolTierIssues([parseCorruptionPoolCsv(`implicit,first_tier,tier_2,tier_3\n${rows}\n`, HULL_ITEM_CORRUPTION_POOL)], withTiers);

    expect(issuesOf('@ARMOR_PERCENT_IMPLICIT,,,@ARMOR_PERCENT_IMPLICIT_TIER_3')).toEqual([
      'Hull item corruption pool generates ARMOR_PERCENT_IMPLICIT_TIER_2 for tier 2 of ARMOR_PERCENT_IMPLICIT, but a modifier already has that id; rename that modifier or list it in the tier_2 column',
    ]);
    expect(issuesOf('@ARMOR_PERCENT_IMPLICIT,2,,@ARMOR_PERCENT_IMPLICIT_TIER_3')).toEqual([]);
    expect(issuesOf('@ARMOR_PERCENT_IMPLICIT,3,,')).toEqual([]);
  });
});

describe('hull item corruption pool', () => {
  it('saving the unchanged file reproduces it byte for byte', () => {
    const text = readConfigFile('hull_item_corruption_implicits.csv');
    expect(serializeCorruptionPoolCsv(parseCorruptionPoolCsv(text, HULL_ITEM_CORRUPTION_POOL))).toBe(text);
  });

  it('counts each pool by name and as a use by its item type', () => {
    const subroutinePool = parseCorruptionPoolCsv('implicit\n@ARMOR_PERCENT_IMPLICIT\n');
    const hullItemPool = parseCorruptionPoolCsv('implicit\n@ARMOR_PERCENT_IMPLICIT\n', HULL_ITEM_CORRUPTION_POOL);
    const usage = modifierUsage(corruptionReferences([subroutinePool, hullItemPool]));

    expect(usedByText(usage.get('ARMOR_PERCENT_IMPLICIT'))).toBe('Subroutine corruption pool, Hull item corruption pool');
    expect(corruptionReferences([subroutinePool, hullItemPool]).map((reference) => reference.itemType)).toEqual(['subroutine', 'hull_item']);
    expect(renameModifierReferences(corruptionReferences([subroutinePool, hullItemPool]), 'ARMOR_PERCENT_IMPLICIT', 'ARMOR_PERCENT_CORRUPTION_IMPLICIT')).toBe(2);
    expect(referenceIssues(corruptionReferences([hullItemPool]), catalogue)).toEqual([
      'Hull item corruption pool lists ARMOR_PERCENT_CORRUPTION_IMPLICIT, which is not a modifier',
    ]);
  });
});
