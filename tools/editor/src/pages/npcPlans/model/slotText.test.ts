import { describe, expect, it } from 'vitest';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import type { BuildPlanFacts } from './facts.ts';
import { shipBuildDetails, slotExtraDetails, slotOverview } from './slotText.ts';
import { blankShipBuild, blankSlot } from './testSlots.ts';

const { npcPlans } = repositoryVocabulary();
const BEAM_ARTILLERY = blankShipBuild({
  id: 'beam_artillery',
  hulls: 'cruiser; capital',
  main: 'beam',
  complement: 'missile',
  range: 'long',
  role: 'artillery',
  job: 'anchor',
  pressure: 'beam',
  spike: 'missile',
  finisher: 'missile',
  treeFocus: 'beam:2; long_range:1.5; shield:1',
  officerSkills: 'gunnery_implants:2; energy_weapon_mastery:1.5',
});
const BALLISTIC_LINE = blankShipBuild({
  id: 'ballistic_line',
  role: 'bastion',
  job: 'line',
  pressure: 'ballistic',
  spike: 'ballistic',
  finisher: 'ballistic',
  treeFocus: 'shield:2; point_defense:1.5; armour:1',
  officerSkills: 'field_modulation:2',
});
const facts: BuildPlanFacts = {
  factions: [],
  hulls: {},
  weapons: {},
  wings: {},
  plans: {},
  skillNames: { gunnery_implants: 'Gunnery Implants', energy_weapon_mastery: 'Energy Weapon Mastery', ordnance_expert: 'Ordnance Expertise' },
};

describe('slot text', () => {
  it('reads a Ship Build as one overview line of its hulls, range and weapon groups', () => {
    expect(slotOverview([BEAM_ARTILLERY], npcPlans)).toBe('cruisers and capitals, long range, beams with missiles.');
    expect(slotOverview([blankShipBuild({ hulls: 'frigate', main: 'non_beam_energy', complement: 'beam; missile' })], npcPlans)).toBe(
      'frigates, mid range, non-beam energy weapons with beams and missiles.',
    );
  });

  it('joins the overviews of a slot with several Ship Builds and names a slot with none', () => {
    expect(slotOverview([BEAM_ARTILLERY, BALLISTIC_LINE], npcPlans)).toBe(
      'cruisers and capitals, long range, beams with missiles; or any hull, mid range, ballistics.',
    );
    expect(slotOverview([], npcPlans)).toBe('No Ship Build.');
  });

  it('describes what the bar leaves out of a Ship Build in one short line per topic', () => {
    expect(shipBuildDetails(BEAM_ARTILLERY, facts)).toEqual([
      { label: 'Damage', text: 'Beams for pressure; missiles for spike and armour cracking.' },
      { label: 'Tree', text: 'Artillery role, anchor job, leans to beams, long range and shield' },
      { label: 'Officer', text: 'Gunnery Implants, Energy Weapon Mastery' },
    ]);
    expect(shipBuildDetails(BALLISTIC_LINE, null).map((detail) => detail.text)).toEqual([
      'Ballistics for pressure, spike and armour cracking.',
      'Bastion role, line job, leans to shield, point defense and armour',
      'Field Modulation',
    ]);
  });

  it('lists what a slot adds to its Ship Builds', () => {
    expect(slotExtraDetails(blankSlot({ treeFocus: 'burst:0.5', officerSkills: 'target_analysis:1.5' }), facts)).toEqual([
      { label: 'Slot adds tree focus', text: 'Burst' },
      { label: 'Slot adds officer skills', text: 'Target Analysis' },
    ]);
    expect(slotExtraDetails(blankSlot({}), facts)).toEqual([]);
  });

  it('orders weighted lists by weight and names a build that cracks no armour', () => {
    const build = blankShipBuild({
      main: 'strikecraft',
      role: '',
      pressure: '',
      spike: 'strikecraft',
      finisher: '',
      treeFocus: 'missile:1; strikecraft:2; ammo',
      officerSkills: 'helmsmanship:0; ordnance_expert:1',
    });

    expect(shipBuildDetails(build, facts)).toEqual([
      { label: 'Damage', text: 'Strikecraft for spike; no armour cracking.' },
      { label: 'Tree', text: 'Leans to strikecraft, missiles and ammo' },
      { label: 'Officer', text: 'Ordnance Expertise' },
    ]);
  });
});
