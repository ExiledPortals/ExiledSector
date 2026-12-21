import { describe, expect, it } from 'vitest';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import type { BuildPlanFacts } from './facts.ts';
import { parseShare, planIssues, type PlanCheckContext } from './planChecks.ts';
import { newSlot, type BuildPlan, type PlanSlot } from './plans.ts';

const vocabulary = repositoryVocabulary();
const context: PlanCheckContext = {
  npcPlans: vocabulary.npcPlans,
  shipThemeTags: new Set(['ballistic', 'energy', 'beam', 'missile', 'armour', 'strikecraft']),
  roleIds: new Set(['artillery', 'brawler', 'carrier']),
  jobIds: new Set(['anchor', 'line', 'pure_carrier']),
  factionsByTheme: new Map([['hegemony_siege_line', ['hegemony']]]),
};

function slot(fields: Partial<PlanSlot>): PlanSlot {
  return { ...newSlot('line'), role: 'brawler', job: 'line', share: 'rest', ...fields };
}

function messages(plan: BuildPlan, facts: BuildPlanFacts | null = null): string[] {
  return planIssues(plan, [plan], context, facts).map((issue) => (issue.slotIndex === null ? issue.message : `${issue.slotIndex}: ${issue.message}`));
}

describe('build plan checks', () => {
  it('reads shares as ranges, single numbers or the rest', () => {
    expect(parseShare('0.2-0.4', 'rest')).toEqual({ min: 0.2, max: 0.4, rest: false });
    expect(parseShare(' 0.3 ', 'rest')).toEqual({ min: 0.3, max: 0.3, rest: false });
    expect(parseShare('rest', 'rest')).toEqual({ min: 0, max: 1, rest: true });
    expect(parseShare('', 'rest')).toBeNull();
    expect(parseShare('0.5-0.2', 'rest')).toBeNull();
    expect(parseShare('0.5-1.2', 'rest')).toBeNull();
  });

  it('passes a plan whose slots use known ids and shares that can make up the fleet', () => {
    const plan: BuildPlan = {
      id: 'hegemony_siege_line',
      slots: [
        slot({ slot: 'gun', share: '0.3-0.5', complement: 'missile', spike: 'missile', treeFocus: 'ballistic:2; long_range:1', officerSkills: 'ballistic_mastery:2' }),
        slot({ slot: 'line', share: 'rest', hulls: 'cruiser; no_phase', safetyOverrides: '0.5' }),
      ],
    };
    expect(messages(plan)).toEqual([]);
  });

  it('names every unknown id, bad value and group the slot does not mount', () => {
    const plan: BuildPlan = {
      id: 'hegemony_siege_line',
      slots: [
        slot({
          slot: 'gun',
          hulls: 'cruiser; wings; no_shields',
          share: '0.6',
          main: 'railgun',
          complement: 'missile; lasers',
          range: 'far',
          role: 'sniper',
          job: '',
          pressure: 'beam',
          treeFocus: 'energy:2; sparkle:1; armour:x',
          officerSkills: 'helmsmanship:1; gunnery:2',
          safetyOverrides: '1.5',
        }),
        slot({ slot: 'gun', share: '0.5' }),
      ],
    };
    expect(messages(plan)).toEqual([
      'The minimum shares add up to 110%, over 100%',
      '0: Hulls names wings, which is not a hull size or a hull fact',
      '0: Hulls names no_shields, which is not a hull size or a hull fact',
      '0: Main group "railgun" is not one of ballistic, non_beam_energy, beam, missile, strikecraft, so the game skips the slot',
      '0: Complement names lasers, which is not one of ballistic, non_beam_energy, beam, missile, strikecraft',
      "0: Pressure names beam, which is not the slot's main or complement group",
      "0: Tree focus weights energy, which is not the slot's main or complement group",
      '0: Range "far" is not one of close, mid, long',
      '0: Role sniper is not in npc_roles.csv',
      '0: The slot has no job',
      '0: Tree focus names sparkle, which is not a ship theme tag or NPC tag',
      '0: Tree focus entry "armour:x" needs id:weight with a weight of 0 or more',
      '0: Officer skills names gunnery, which is not a managed officer skill',
      '0: Safety overrides is 1.5, which is not a chance from 0 to 1',
      '1: An earlier slot of the plan is also called gun, so the game skips this one',
    ]);
  });

  it('flags shares that cannot fill the fleet, a second rest slot and plan ids that match no theme or faction', () => {
    expect(messages({ id: 'mystery_fleet', slots: [slot({ slot: 'a', share: '0.2-0.4' }), slot({ slot: 'b', share: '0.1-0.3' })] })).toEqual([
      'mystery_fleet is neither a theme in npc_fleet_themes.csv nor <faction>_default',
      'The maximum shares add up to only 70%, under 100%, and no slot takes the rest',
    ]);
    expect(messages({ id: 'pirates_default', slots: [slot({ slot: 'a' }), slot({ slot: 'b' })] })).toEqual([
      '2 slots take the rest share; the game keeps only the first',
    ]);
  });

  it('flags slots no known hull fits and main groups the factions know nothing for once the facts arrive', () => {
    const plan: BuildPlan = {
      id: 'hegemony_siege_line',
      slots: [slot({ slot: 'phase_beam', main: 'beam', hulls: 'phase' }), slot({ slot: 'carrier', main: 'strikecraft', role: 'carrier', job: 'pure_carrier' })],
    };
    const facts: BuildPlanFacts = {
      factions: ['hegemony', 'pirates'],
      hulls: {},
      weapons: {},
      wings: {},
      plans: {
        hegemony_siege_line: {
          knownHulls: ['condor'],
          slots: {
            phase_beam: { hulls: [], groups: { beam: [] } },
            carrier: { hulls: ['condor'], groups: { strikecraft: [] } },
          },
        },
      },
    };
    expect(messages(plan, facts)).toEqual([
      '2 slots take the rest share; the game keeps only the first',
      '0: No hull hegemony knows fits this slot',
      '0: hegemony knows no beam weapon for its main group',
      '1: hegemony knows no fighter wing for its main group',
    ]);
    expect(messages({ id: 'tritachyon_default', slots: [slot({})] }, facts)).toEqual(['tritachyon is not a vanilla faction']);
  });
});
