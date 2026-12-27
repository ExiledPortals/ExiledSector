import { produce } from 'immer';
import { describe, expect, it } from 'vitest';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import { parseBuildPlansCsv, parseSlotsCsv } from '../../npcPlans/model/plans.ts';
import {
  archetypeIds,
  archetypeProblems,
  archetypesUsing,
  blockingProblems,
  NEW_PLACEMENT_SHARE,
  placeSlot,
  removePlacement,
  serializeSlotLibrary,
  setShare,
  shareFromPercents,
  sharePercents,
  type SlotLibraryModel,
} from './slotLibrary.ts';

const { npcPlans } = repositoryVocabulary();
const PLANS_CSV = 'plan,slot,share,note\n' + 'siege,line,0.3-0.5,"file, note"\n' + 'siege,escort,rest,\n' + 'raid,line,rest,\n';
const SLOTS_CSV = 'slot,builds,tree_focus,officer_skills,buildaround,min_speed,note\n' + 'line,ballistic_line,,,,,\n' + 'escort,armoured_escort,,,,,\n' + 'picket,picket,,,,,\n';

function library(): SlotLibraryModel {
  return { plansFile: parseBuildPlansCsv(PLANS_CSV), slotsFile: parseSlotsCsv(SLOTS_CSV), shipBuilds: [], elitePlanIds: ['siege', 'raid', 'carriers'] };
}

describe('slot library', () => {
  it('lists the archetypes with slots first, then elite plans without any, and which archetypes use a slot', () => {
    const model = library();
    expect(archetypeIds(model)).toEqual(['siege', 'raid', 'carriers']);
    expect(archetypesUsing(model, 'line')).toEqual(['siege', 'raid']);
    expect(archetypesUsing(model, 'picket')).toEqual([]);
  });

  it('places a slot once per archetype, starting a new archetype at the end of the file', () => {
    const placed = produce(library(), (draft) => {
      placeSlot(draft, 'siege', 'picket');
      placeSlot(draft, 'siege', 'picket');
      placeSlot(draft, 'carriers', 'escort');
    });
    expect(serializeSlotLibrary(placed)['npc-build-plans']).toBe(
      'plan,slot,share,note\n' +
        'siege,line,0.3-0.5,"file, note"\n' +
        'siege,escort,rest,\n' +
        `siege,picket,${NEW_PLACEMENT_SHARE},\n` +
        'raid,line,rest,\n' +
        `carriers,escort,${NEW_PLACEMENT_SHARE},\n`,
    );
  });

  it('removes a placement and keeps the file note on whichever row comes first', () => {
    const removed = produce(library(), (draft) => {
      removePlacement(draft, 'siege', 0);
      removePlacement(draft, 'raid', 0);
    });
    expect(serializeSlotLibrary(removed)['npc-build-plans']).toBe('plan,slot,share,note\nsiege,escort,rest,"file, note"\n');
  });

  it('writes shares from whole percents and reads them back', () => {
    expect(shareFromPercents({ rest: false, min: 15, max: 30 }, npcPlans.restShare)).toBe('0.15-0.3');
    expect(shareFromPercents({ rest: false, min: 40, max: 40 }, npcPlans.restShare)).toBe('0.4');
    expect(shareFromPercents({ rest: false, min: 30, max: 10 }, npcPlans.restShare)).toBe('0.3');
    expect(shareFromPercents({ rest: true, min: 15, max: 30 }, npcPlans.restShare)).toBe(npcPlans.restShare);
    expect(sharePercents('0.15-0.3', npcPlans.restShare)).toEqual({ rest: false, min: 15, max: 30 });
    expect(sharePercents(npcPlans.restShare, npcPlans.restShare)).toEqual({ rest: true, min: 0, max: 0 });
    expect(sharePercents('lots', npcPlans.restShare)).toBeNull();
  });

  it('refuses two rest slots or an unreadable share, and warns when the shares cannot add up to a whole fleet', () => {
    const broken = produce(library(), (draft) => {
      setShare(draft, 'siege', 0, npcPlans.restShare);
      setShare(draft, 'raid', 0, 'lots');
    });
    expect(blockingProblems(broken, npcPlans)).toEqual([
      `siege: 2 slots take the ${npcPlans.restShare}, and the game keeps only the first`,
      `raid: line has share "lots", which is not min-max, one number or ${npcPlans.restShare}`,
    ]);
    const short = produce(library(), (draft) => setShare(draft, 'siege', 1, '0.2'));
    expect(archetypeProblems(short, 'siege', npcPlans)).toEqual([`The largest shares add up to only 70% and no slot takes the ${npcPlans.restShare}`]);
  });
});
