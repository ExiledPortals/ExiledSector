import { describe, expect, it } from 'vitest';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import type { BuildPlanFacts } from './facts.ts';
import { slotName } from './planNames.ts';
import { parseBuildPlansCsv, type BuildPlan, type PlanSlot } from './plans.ts';
import { fitsText, shareText, slotDetails, slotOverview } from './slotText.ts';
import { blankSlot } from './testSlots.ts';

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
  return blankSlot(fields);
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

  it('describes what the bar leaves out in one short line per topic', () => {
    const [beamAnchor, hilBrawler, , lineHolder] = planNamed('diktat_gaze_battery').slots;

    expect(slotDetails(beamAnchor, facts)).toEqual([
      { label: 'Damage', text: 'Beams for pressure; missiles for spike and armour cracking.' },
      { label: 'Tree', text: 'Artillery role, leans to beams, long range and shield' },
      { label: 'Officer', text: 'Gunnery Implants, Energy Weapon Mastery' },
    ]);
    expect(slotDetails(hilBrawler, facts)).toContainEqual({ label: 'Extras', text: 'Safety Overrides 70%' });
    expect(slotDetails(lineHolder, null).map((detail) => detail.text)).toEqual([
      'Ballistics for pressure, spike and armour cracking.',
      'Bastion role, leans to shield, point defense and armour',
      'Field Modulation',
    ]);
  });

  it('orders weighted lists by weight and names a slot that cracks no armour', () => {
    const slot = slotWith({
      main: 'strikecraft',
      role: '',
      pressure: '',
      spike: 'strikecraft',
      finisher: '',
      treeFocus: 'missile:1; strikecraft:2; ammo',
      officerSkills: 'helmsmanship:0; ordnance_expert:1',
      convertedHangar: '1',
    });

    expect(slotDetails(slot, facts)).toEqual([
      { label: 'Damage', text: 'Strikecraft for spike; no armour cracking.' },
      { label: 'Tree', text: 'Leans to strikecraft, missiles and ammo' },
      { label: 'Officer', text: 'Ordnance Expertise' },
      { label: 'Extras', text: 'Always Converted Hangar' },
    ]);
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
