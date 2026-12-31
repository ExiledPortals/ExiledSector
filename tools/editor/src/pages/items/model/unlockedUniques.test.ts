import { describe, expect, it } from 'vitest';
import { modifierById, parseModifiersCsv } from './modifiers.ts';
import { parseUnlockedUniquesCsv, repeatedUniqueLineIssues, UNLOCKED_UNIQUES_FILES } from './unlockedUniques.ts';

const catalogue = modifierById(
  parseModifiersCsv(
    'id,affix,scopes,lines,name\n' +
      'DAMAGE_STORM,unique,unlocked_weapon,DAMAGE:1:2,\n' +
      'DAMAGE_ION,unique,unlocked_weapon,DAMAGE:3:4,\n' +
      'RANGE_STORM,unique,unlocked_weapon,RANGE:1:2,\n' +
      'HYBRID_DAMAGE_RANGE,unique,unlocked_weapon,DAMAGE:1:2; RANGE:1:2,\n',
  ).modifiers,
);

function issuesOf(lines: string): string[] {
  return repeatedUniqueLineIssues([parseUnlockedUniquesCsv(`id,lines\nstorm,${lines}\n`, UNLOCKED_UNIQUES_FILES[0])], catalogue);
}

describe('unique weapon and LPC lines', () => {
  it('flags a repeated modifier and two single lines with one effect, as the game does', () => {
    expect(issuesOf('@DAMAGE_STORM; @RANGE_STORM')).toEqual([]);
    expect(issuesOf('@DAMAGE_STORM; @HYBRID_DAMAGE_RANGE')).toEqual([]);
    expect(issuesOf('@DAMAGE_STORM; @DAMAGE_STORM')).toEqual(['storm lists DAMAGE_STORM more than once']);
    expect(issuesOf('@DAMAGE_STORM; @DAMAGE_ION')).toEqual(['storm lists DAMAGE twice, as DAMAGE_STORM and DAMAGE_ION']);
  });
});
