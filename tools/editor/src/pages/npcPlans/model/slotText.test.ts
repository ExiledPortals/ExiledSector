import { describe, expect, it } from 'vitest';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import type { BuildPlanFacts } from './facts.ts';
import { slotName } from './planNames.ts';
import { newSlot, parseBuildPlansCsv, type BuildPlan, type PlanSlot } from './plans.ts';
import { fitsText, shareText, slotOverview, slotSummary } from './slotText.ts';

const { npcPlans } = repositoryVocabulary();
const plans = parseBuildPlansCsv(readRepositoryFile('data/config/exiledSector/npc_build_plans.csv')).plans;
const facts: BuildPlanFacts = {
  factions: [],
  hulls: {},
  weapons: {},
  wings: {},
  plans: {},
  factionNames: {},
  skillNames: { gunnery_implants: 'Gunnery Implants', energy_weapon_mastery: 'Energy Weapon Mastery', ordnance_expert: 'Ordnance Expertise' },
};

function planNamed(planId: string): BuildPlan {
  const plan = plans.find((candidate) => candidate.id === planId);
  if (!plan) {
    throw new Error(`No plan ${planId}`);
  }
  return plan;
}

function overviewLines(plan: BuildPlan): string[] {
  return plan.slots.map((slot, slotIndex) => `${slotName(slot, slotIndex)}, ${shareText(slot.share, npcPlans.restShare)}: ${slotOverview(slot, npcPlans)}`);
}

function slotWith(fields: Partial<PlanSlot>): PlanSlot {
  return { ...newSlot('test'), ...fields };
}

describe('slot text', () => {
  it('reads each gaze battery slot as one overview line', () => {
    expect(overviewLines(planNamed('diktat_gaze_battery'))).toEqual([
      'Beam anchor, 30-50%: cruisers and capitals, long range, beams with missiles.',
      'HIL brawler, 15-30%: destroyers and cruisers, close range, beams with non-beam energy weapons.',
      'Graviton escort, 20-35%: frigates and destroyers, mid range, beams with missiles.',
      'Line holder, the rest: any hull with no energy slots, mid range, ballistics.',
    ]);
  });

  it('describes a slot in plain sentences from its fields', () => {
    const [beamAnchor, hilBrawler, , lineHolder] = planNamed('diktat_gaze_battery').slots;

    expect(slotSummary(beamAnchor, npcPlans, facts)).toBe(
      'A cruiser or capital that fights at long range with beams, plus missiles. Its beams build flux pressure, missiles give it spike, and missiles crack armour. ' +
        'Its tree takes the artillery role and leans to beams, long range and shield. Its officer takes Gunnery Implants and Energy Weapon Mastery.',
    );
    expect(slotSummary(hilBrawler, npcPlans, facts)).toContain('It runs Safety Overrides 70% of the time.');
    expect(slotSummary(lineHolder, npcPlans, null)).toBe(
      'Any hull with no energy slots that fights at mid range with ballistics. Its ballistics build flux pressure, ballistics give it spike, and ballistics crack armour. ' +
        'Its tree takes the bastion role and leans to shield, point defense and armour. Its officer takes Field Modulation.',
    );
  });

  it('orders weighted lists by weight and names what the slot leaves out', () => {
    const slot = slotWith({
      hulls: 'bays; missile_slots; no_shield',
      main: 'strikecraft',
      complement: 'missile; non_beam_energy',
      range: '',
      role: '',
      pressure: '',
      spike: 'strikecraft',
      finisher: '',
      treeFocus: 'missile:1; strikecraft:2; ammo',
      officerSkills: 'helmsmanship:0; ordnance_expert:1',
      convertedHangar: '1',
    });

    expect(slotSummary(slot, npcPlans, facts)).toBe(
      'Any hull with fighter bays, missile slots and no shield that fights with strikecraft, plus missiles and non-beam energy weapons. ' +
        'Its strikecraft give it spike, and nothing cracks armour. Its tree leans to strikecraft, missiles and ammo. Its officer takes Ordnance Expertise. ' +
        'It always takes a Converted Hangar.',
    );
    expect(slotSummary(slotWith({ pressure: '', spike: '', finisher: '' }), npcPlans, null)).toContain('Nothing cracks armour.');
  });

  it('lists the first fitting hulls by name and counts the rest', () => {
    const hulls = ['Odyssey', 'Champion', 'Paragon', 'Conquest', 'Onslaught'].sort().map((name) => ({ id: name.toLowerCase(), name }));
    expect(fitsText(hulls)).toBe('Fits Champion, Conquest, Odyssey +2');
    expect(fitsText(hulls.slice(0, 2))).toBe('Fits Champion, Conquest');
    expect(fitsText([])).toBe('');
    expect(shareText('0.3', 'rest')).toBe('30%');
    expect(shareText('', 'rest')).toBe('no share');
    expect(shareText('lots', 'rest')).toBe('share "lots"');
  });
});
