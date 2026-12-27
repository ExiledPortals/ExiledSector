import { produce } from 'immer';
import { describe, expect, it } from 'vitest';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import { parseBuildPlansCsv, parseSlotsCsv, serializeBuildPlansCsv } from './plans.ts';
import {
  archetypeIds,
  archetypeProblems,
  archetypesUsing,
  blockingProblems,
  clearRest,
  makeRest,
  placementsOf,
  restIndexOf,
  shareTotals,
  shareTotalsText,
  NEW_PLACEMENT_SHARE,
  placeSlot,
  removePlacement,
  setShare,
  shareFromPercents,
  sharePercents,
  type PlacementsModel,
} from './placements.ts';

const { npcPlans } = repositoryVocabulary();
const PLANS_CSV = 'plan,slot,share,note\n' + 'siege,line,0.4,"file, note"\n' + 'siege,escort,rest,\n' + 'siege,picket,0.1 optional,\n' + 'raid,line,rest,\n';
const SLOTS_CSV = 'slot,builds,tree_focus,officer_skills,buildaround,prefers_speed,note\n' + 'line,ballistic_line,,,,,\n' + 'escort,armoured_escort,,,,,\n' + 'picket,picket,,,,,\n';

const ELITE_PLAN_IDS = ['siege', 'raid', 'carriers'];

function library(): PlacementsModel {
  return { plansFile: parseBuildPlansCsv(PLANS_CSV), slotsFile: parseSlotsCsv(SLOTS_CSV) };
}

describe('slot placements', () => {
  it('lists the archetypes with slots first, then elite plans without any, and which archetypes use a slot', () => {
    const model = library();
    expect(archetypeIds(model, ELITE_PLAN_IDS)).toEqual(['siege', 'raid', 'carriers']);
    expect(archetypesUsing(model, 'line')).toEqual(['siege', 'raid']);
    expect(archetypesUsing(model, 'picket')).toEqual(['siege']);
    expect(archetypesUsing(model, 'escort')).toEqual(['siege']);
  });

  it('places a slot once per archetype, starting a new archetype at the end of the file', () => {
    const placed = produce(library(), (draft) => {
      placeSlot(draft, 'raid', 'picket');
      placeSlot(draft, 'raid', 'picket');
      placeSlot(draft, 'carriers', 'escort');
    });
    expect(serializeBuildPlansCsv(placed.plansFile)).toBe(
      'plan,slot,share,note\n' +
        'siege,line,0.4,"file, note"\n' +
        'siege,escort,rest,\n' +
        'siege,picket,0.1 optional,\n' +
        'raid,line,rest,\n' +
        `raid,picket,${NEW_PLACEMENT_SHARE},\n` +
        `carriers,escort,${NEW_PLACEMENT_SHARE},\n`,
    );
  });

  it('removes a placement and keeps the file note on whichever row comes first', () => {
    const removed = produce(library(), (draft) => {
      removePlacement(draft, 'siege', 0);
      removePlacement(draft, 'raid', 0);
    });
    expect(serializeBuildPlansCsv(removed.plansFile)).toBe('plan,slot,share,note\nsiege,escort,rest,"file, note"\nsiege,picket,0.1 optional,\n');
  });

  it('writes shares from whole percents and reads them back', () => {
    expect(shareFromPercents({ rest: false, target: 23, optional: false }, npcPlans)).toBe('0.23');
    expect(shareFromPercents({ rest: false, target: 8, optional: true }, npcPlans)).toBe(`0.08 ${npcPlans.optionalShare}`);
    expect(shareFromPercents({ rest: false, target: 140, optional: false }, npcPlans)).toBe('1');
    expect(shareFromPercents({ rest: true, target: 15, optional: false }, npcPlans)).toBe(npcPlans.restShare);
    expect(sharePercents(`0.15 ${npcPlans.optionalShare}`, npcPlans)).toEqual({ rest: false, target: 15, optional: true });
    expect(sharePercents(npcPlans.restShare, npcPlans)).toEqual({ rest: true, target: 0, optional: false });
    expect(sharePercents('0.15-0.3', npcPlans)).toBeNull();
  });

  it('moves the rest to another slot, handing that slot the target the new rest slot had', () => {
    const moved = produce(library(), (draft) => makeRest(draft, 'siege', 0, npcPlans));
    expect(placementsOf(moved, 'siege')?.placements.map((placement) => placement.share)).toEqual([npcPlans.restShare, '0.4', `0.1 ${npcPlans.optionalShare}`]);
    expect(restIndexOf(moved, 'siege', npcPlans)).toBe(0);
  });

  it('gives a slot that stops taking the rest what the other targets leave', () => {
    const cleared = produce(library(), (draft) => clearRest(draft, 'siege', 1, npcPlans));
    expect(placementsOf(cleared, 'siege')?.placements[1].share).toBe('0.5');
    expect(restIndexOf(cleared, 'siege', npcPlans)).toBe(-1);
    expect(shareTotalsText(shareTotals(cleared, 'siege', npcPlans), 3)).toBe('Targets add up to 100%');
    expect(shareTotalsText(shareTotals(library(), 'siege', npcPlans), 3)).toBe('Targets add up to 50% plus the rest');
  });

  it('refuses two rest slots or an unreadable share, and warns when the shares cannot add up to a whole fleet', () => {
    const broken = produce(library(), (draft) => {
      setShare(draft, 'siege', 0, npcPlans.restShare);
      setShare(draft, 'raid', 0, 'lots');
    });
    expect(blockingProblems(broken, npcPlans)).toEqual([
      `siege: 2 slots take the ${npcPlans.restShare}, and the game keeps only the first`,
      `raid: line has share "lots", which is not a number from 0 to 1, that number followed by ${npcPlans.optionalShare}, or ${npcPlans.restShare}`,
    ]);
    const short = produce(library(), (draft) => setShare(draft, 'siege', 1, '0.2'));
    expect(archetypeProblems(short, 'siege', npcPlans)).toEqual([`The targets add up to only 70% and no slot takes the ${npcPlans.restShare}`]);
  });
});
