import { describe, expect, it } from 'vitest';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import type { BuildPlanFacts } from './facts.ts';
import { factionName, groupName, hullNeeds, hullsPhrase, hullTokenName, humanise, planName, skillName, slotName } from './planNames.ts';
import { blankSlot } from './testSlots.ts';

const { npcPlans } = repositoryVocabulary();
const facts: BuildPlanFacts = {
  factions: [],
  hulls: {},
  weapons: {},
  wings: {},
  plans: {},
  factionNames: { tritachyon: 'Tri-Tachyon', pirates: 'pirates' },
  skillNames: { ordnance_expert: 'Ordnance Expertise' },
};

describe('plan names', () => {
  it('names plans by the fleet name the theme gives, a faction default or the humanised id', () => {
    expect(planName('diktat_gaze_battery', npcPlans, null)).toBe('Gaze Battery');
    expect(planName('tritachyon_default', npcPlans, facts)).toBe('Tri-Tachyon default');
    expect(planName('pirates_default', npcPlans, facts)).toBe('Pirates default');
    expect(planName('sindrian_diktat_default', npcPlans, null)).toBe('Sindrian Diktat default');
    expect(planName('new_plan', npcPlans, null)).toBe('New plan');
  });

  it('names slots, groups, hull needs, factions and skills for people', () => {
    expect(slotName(blankSlot({ slot: 'hil_brawler' }), 0)).toBe('HIL brawler');
    expect(slotName(blankSlot({ slot: '' }), 2)).toBe('Slot 3');
    expect(humanise('dmod_tank')).toBe('D-mod tank');
    expect(npcPlans.groups.map(groupName)).toEqual(['Ballistic', 'Energy (non-beam)', 'Beam', 'Missile', 'Strikecraft']);
    expect(['capital', 'bays', 'no_energy_slots', 'no_shield', 'phase'].map((token) => hullTokenName(token, npcPlans))).toEqual([
      'Capital',
      'Fighter bays',
      'No energy slots',
      'No shield',
      'Phase cloak',
    ]);
    const needs = hullNeeds(['shield', 'cruiser', 'capital', 'no_phase'], npcPlans);
    expect(hullsPhrase(needs, 'many')).toBe('cruisers and capitals with a shield and no phase cloak');
    expect(hullsPhrase(needs, 'one')).toBe('a cruiser or capital with a shield and no phase cloak');
    expect(factionName(facts, 'tritachyon')).toBe('Tri-Tachyon');
    expect(factionName(null, 'lions_guard')).toBe('Lions Guard');
    expect(skillName(facts, 'ordnance_expert')).toBe('Ordnance Expertise');
    expect(skillName(null, 'gunnery_implants')).toBe('Gunnery Implants');
  });
});
