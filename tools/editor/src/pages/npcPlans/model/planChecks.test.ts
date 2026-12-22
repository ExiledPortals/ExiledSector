import { describe, expect, it } from 'vitest';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import type { BuildPlanFacts } from './facts.ts';
import { parseShare, planIssues, type PlanCheckContext } from './planChecks.ts';
import type { BuildPlan, ElitePlan, PlanSlot, WeightedEntry } from './plans.ts';
import { blankSlot } from './testSlots.ts';

const vocabulary = repositoryVocabulary();
const context: PlanCheckContext = {
  npcPlans: vocabulary.npcPlans,
  shipThemeTags: new Set(['ballistic', 'energy', 'beam', 'missile', 'armour', 'strikecraft']),
  roleIds: new Set(['artillery', 'brawler', 'carrier']),
  jobIds: new Set(['anchor', 'line', 'pure_carrier']),
  elitePlans: new Map([
    ['hegemony_siege_line', elitePlan('hegemony_siege_line', [{ id: 'hellbore', weight: '2' }])],
    [
      'odd_weights',
      elitePlan('odd_weights', [
        { id: 'gauss', weight: '1.5' },
        { id: 'not_a_gun', weight: '2' },
        { id: 'hellbore', weight: '0' },
      ]),
    ],
  ]),
};

function elitePlan(id: string, weaponWeights: WeightedEntry[]): ElitePlan {
  return {
    id,
    factions: [{ id: 'hegemony', weight: '1' }],
    volumes: [],
    weaponWeights,
    roles: [],
    weaponBias: [],
    treeFocus: [],
    officerSkills: [],
    safetyOverrides: '',
  };
}

function slot(fields: Partial<PlanSlot>): PlanSlot {
  return blankSlot({ slot: 'line', role: 'brawler', job: 'line', share: 'rest', ...fields });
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
      'The smallest shares already add up to 110%',
      '0: Hulls "wings" is not a hull size or hull fact',
      '0: Hulls "no_shields" is not a hull size or hull fact',
      '0: Main group "railgun" is not a weapon group, so the game skips the slot',
      '0: Complement "lasers" is not a weapon group',
      "0: Pressure uses beams, which the slot doesn't mount",
      "0: Tree focus leans to energy, which the slot doesn't mount",
      '0: Range "far" is not close, mid or long',
      '0: Role "sniper" is not in npc_roles.csv',
      '0: No job',
      '0: Tree focus "sparkle" is not a theme or NPC tag',
      '0: Tree focus entry "armour:x" needs a weight of 0 or more',
      '0: Officer skill "gunnery" is not one the NPC builder manages',
      '0: Safety Overrides chance 1.5 is not from 0 to 1',
      '1: A slot above is also gun, so the game skips this one',
    ]);
  });

  it('flags shares that cannot fill the fleet, a second rest slot and plan ids that match no elite plan', () => {
    expect(messages({ id: 'mystery_fleet', slots: [slot({ slot: 'a', share: '0.2-0.4' }), slot({ slot: 'b', share: '0.1-0.3' })] })).toEqual([
      'mystery_fleet is not an elite plan in npc_elite_plans.csv, so no fleet uses it',
      'The largest shares add up to only 70% and no slot takes the rest',
    ]);
    expect(messages({ id: 'hegemony_siege_line', slots: [slot({ slot: 'a' }), slot({ slot: 'b' })] })).toEqual([
      '2 slots take the rest; the game keeps only the first',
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
      factionNames: { hegemony: 'Hegemony' },
      skillNames: {},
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
      '2 slots take the rest; the game keeps only the first',
      '0: No Hegemony hull fits',
      '0: Hegemony knows no beams',
      '1: Hegemony knows no fighter wings',
    ]);
    expect(planIssues(plan, [plan], context, facts).map((issue) => issue.short)).toEqual([
      'two rest slots',
      'no hull fits',
      'no known beams',
      'no known fighter wings',
    ]);
    const weaponFacts: BuildPlanFacts = {
      ...facts,
      weapons: { hellbore: { name: 'Hellbore Cannon', group: 'ballistic', type: 'BALLISTIC', size: 'LARGE', range: 900, damageType: 'HIGH_EXPLOSIVE', pointDefense: false } },
    };
    expect(messages({ id: 'odd_weights', slots: [slot({})] }, weaponFacts)).toEqual([
      'Weapon weight "gauss:1.5" is not a whole number, so the game skips it',
      'Weapon weight names not_a_gun, which is not a vanilla weapon',
    ]);
  });
});
