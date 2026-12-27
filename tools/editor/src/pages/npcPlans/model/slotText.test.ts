import { describe, expect, it } from 'vitest';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import { slotBuilds, type BuildPlanFacts } from './facts.ts';
import { slotName } from './planNames.ts';
import { joinPlans, parseBuildPlansCsv, parseShipBuildsCsv, parseSlotsCsv, type BuildPlan, type ShipBuild } from './plans.ts';
import { shipBuildDetails, slotExtraDetails, slotOverview } from './slotText.ts';
import { blankShipBuild } from './testSlots.ts';

const { npcPlans } = repositoryVocabulary();
const plans = joinPlans(
  parseBuildPlansCsv(readRepositoryFile('data/config/exiledSector/npc_build_plans.csv')),
  parseSlotsCsv(readRepositoryFile('data/config/exiledSector/npc_slots.csv')),
);
const shipBuilds = new Map(parseShipBuildsCsv(readRepositoryFile('data/config/exiledSector/npc_ship_builds.csv')).records.map((build) => [build.id, build]));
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

function shipBuild(buildId: string): ShipBuild {
  const build = shipBuilds.get(buildId);
  if (!build) {
    throw new Error(`No Ship Build ${buildId}`);
  }
  return build;
}

function overviewLines(plan: BuildPlan): string[] {
  return plan.slots.map(
    (slot, slotIndex) => `${slotName(slot, slotIndex)}: ${slotOverview(slotBuilds(slot, shipBuilds), npcPlans)}`,
  );
}

describe('slot text', () => {
  it("reads each gaze battery slot as one overview line from its Ship Build", () => {
    expect(overviewLines(planNamed('diktat_gaze_battery'))).toEqual([
      'Beam anchor: cruisers and capitals, long range, beams with missiles.',
      'HIL brawler: destroyers and cruisers, close range, beams with non-beam energy weapons.',
      'Graviton escort: frigates, destroyers and cruisers, mid range, beams with missiles.',
      'Objective runner: frigates, mid range, ballistics with missiles; or frigates, mid range, non-beam energy weapons with missiles.',
    ]);
  });

  it('joins the overviews of a slot with several Ship Builds and names a slot with none', () => {
    expect(slotOverview([shipBuild('beam_artillery'), shipBuild('ballistic_line')], npcPlans)).toBe(
      'cruisers and capitals, long range, beams with missiles; or any hull, mid range, ballistics.',
    );
    expect(slotOverview([], npcPlans)).toBe('No Ship Build.');
  });

  it('describes what the bar leaves out of a Ship Build in one short line per topic', () => {
    expect(shipBuildDetails(shipBuild('beam_artillery'), facts)).toEqual([
      { label: 'Damage', text: 'Beams for pressure; missiles for spike and armour cracking.' },
      { label: 'Tree', text: 'Artillery role, anchor job, leans to beams, long range and shield' },
      { label: 'Officer', text: 'Gunnery Implants, Energy Weapon Mastery' },
    ]);
    expect(shipBuildDetails(shipBuild('ballistic_line'), null).map((detail) => detail.text)).toEqual([
      'Ballistics for pressure, spike and armour cracking.',
      'Bastion role, line job, leans to shield, point defense and armour',
      'Field Modulation',
    ]);
  });

  it('lists what a slot adds to its Ship Builds', () => {
    const [fireship] = planNamed('path_martyr_host').slots;
    const [, , gravitonEscort] = planNamed('diktat_gaze_battery').slots;

    expect(slotExtraDetails(fireship, facts)).toEqual([
      { label: 'Slot adds tree focus', text: 'Hull and high explosive' },
      { label: 'Slot adds officer skills', text: 'Damage Control' },
    ]);
    expect(slotExtraDetails(gravitonEscort, facts)).toEqual([]);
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
