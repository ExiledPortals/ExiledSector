import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import type { CsvRecords } from '../../../shared/csv.ts';
import { badShareMessage, parseShare, shareProblems, type ShareWords } from './planChecks.ts';
import { joinPlans, parseWeights, type BuildPlan, type BuildPlansModel, type PlanPlacements, type SlotDefinition } from './plans.ts';

export const NEW_PLACEMENT_SHARE = '0.15';
const PERCENT = 100;

export interface PlacementsModel {
  plansFile: BuildPlansModel;
  slotsFile: CsvRecords<SlotDefinition>;
}

export interface SharePercents {
  rest: boolean;
  target: number;
  optional: boolean;
}

export function archetypeIds(model: PlacementsModel, elitePlanIds: readonly string[]): string[] {
  const placedIds = model.plansFile.plans.map((plan) => plan.id);
  return [...placedIds, ...elitePlanIds.filter((planId) => !placedIds.includes(planId))];
}

export function joinedPlans(model: PlacementsModel): BuildPlan[] {
  return joinPlans(model.plansFile, model.slotsFile);
}

export function placementsOf(model: PlacementsModel, planId: string): PlanPlacements | undefined {
  return model.plansFile.plans.find((plan) => plan.id === planId);
}

export function joinedPlan(model: PlacementsModel, planId: string): BuildPlan {
  const placements = placementsOf(model, planId);
  return placements ? joinPlans({ table: model.plansFile.table, plans: [placements] }, model.slotsFile)[0] : { id: planId, slots: [] };
}

export function archetypesUsing(model: PlacementsModel, slotId: string): string[] {
  return model.plansFile.plans.filter((plan) => plan.placements.some((placement) => placement.slot === slotId)).map((plan) => plan.id);
}

export function slotsUsingBuildaround(model: PlacementsModel, buildaroundId: string): string[] {
  return model.slotsFile.records.filter((slot) => parseWeights(slot.buildaround).some((entry) => entry.id === buildaroundId)).map((slot) => slot.id);
}

export function placeSlot(model: PlacementsModel, planId: string, slotId: string): void {
  const placement = { cells: [], slot: slotId, share: NEW_PLACEMENT_SHARE, note: '' };
  const placements = placementsOf(model, planId);
  if (!placements) {
    model.plansFile.plans.push({ id: planId, placements: [placement] });
  } else if (!placements.placements.some((existing) => existing.slot === slotId)) {
    placements.placements.push(placement);
  }
}

export function removePlacement(model: PlacementsModel, planId: string, placementIndex: number): void {
  const fileNote = model.plansFile.plans[0]?.placements[0]?.note ?? '';
  const planIndex = model.plansFile.plans.findIndex((plan) => plan.id === planId);
  if (planIndex < 0) {
    return;
  }
  const placements = model.plansFile.plans[planIndex].placements;
  placements.splice(placementIndex, 1);
  if (placements.length === 0) {
    model.plansFile.plans.splice(planIndex, 1);
  }
  const firstPlacement = model.plansFile.plans[0]?.placements[0];
  if (firstPlacement && firstPlacement.note === '') {
    firstPlacement.note = fileNote;
  }
}

export function setShare(model: PlacementsModel, planId: string, placementIndex: number, share: string): void {
  const placement = placementsOf(model, planId)?.placements[placementIndex];
  if (placement) {
    placement.share = share;
  }
}

export function sharePercents(shareText: string, words: ShareWords): SharePercents | null {
  const share = parseShare(shareText, words);
  if (!share) {
    return null;
  }
  return { rest: share.rest, target: Math.round(share.target * PERCENT), optional: share.optional };
}

function fraction(percent: number): string {
  return String(Number((percent / PERCENT).toFixed(4)));
}

export function shareFromPercents(percents: SharePercents, words: ShareWords): string {
  if (percents.rest) {
    return words.restShare;
  }
  const target = fraction(Math.max(0, Math.min(PERCENT, percents.target)));
  return percents.optional ? `${target} ${words.optionalShare}` : target;
}

function otherTargetsPercent(model: PlacementsModel, planId: string, placementIndex: number, words: ShareWords): number {
  const placements = placementsOf(model, planId)?.placements ?? [];
  const others = placements.filter((_, index) => index !== placementIndex).map((placement) => parseShare(placement.share, words));
  return Math.round(others.reduce((sum, share) => sum + (share && !share.rest ? share.target : 0), 0) * PERCENT);
}

export function restIndexOf(model: PlacementsModel, planId: string, words: ShareWords): number {
  return (placementsOf(model, planId)?.placements ?? []).findIndex((placement) => parseShare(placement.share, words)?.rest);
}

export function makeRest(model: PlacementsModel, planId: string, placementIndex: number, words: ShareWords): void {
  const placements = placementsOf(model, planId)?.placements;
  const placement = placements?.[placementIndex];
  if (!placements || !placement) {
    return;
  }
  const formerRest = placements[restIndexOf(model, planId, words)];
  const percents = sharePercents(placement.share, words);
  if (formerRest && formerRest !== placement && percents) {
    formerRest.share = shareFromPercents({ rest: false, target: percents.target, optional: false }, words);
  }
  placement.share = words.restShare;
}

export function clearRest(model: PlacementsModel, planId: string, placementIndex: number, words: ShareWords): void {
  const leftover = Math.max(0, PERCENT - otherTargetsPercent(model, planId, placementIndex, words));
  setShare(model, planId, placementIndex, shareFromPercents({ rest: false, target: leftover, optional: false }, words));
}

export type PlacementEdit = (recipe: (model: PlacementsModel) => void) => void;

export interface ShareTotals {
  target: number;
  rest: boolean;
}

export function shareTotals(model: PlacementsModel, planId: string, words: ShareWords): ShareTotals {
  return { target: otherTargetsPercent(model, planId, -1, words), rest: restIndexOf(model, planId, words) >= 0 };
}

export function shareTotalsText(totals: ShareTotals, placementCount: number): string {
  return placementCount === 0 ? 'No slots' : `Targets add up to ${totals.target}%${totals.rest ? ' plus the rest' : ''}`;
}

export function archetypeProblems(model: PlacementsModel, planId: string, npcPlans: NpcPlanVocabulary): string[] {
  const plan = joinedPlan(model, planId);
  const problems: string[] = [];
  const badShares = plan.slots.filter((slot) => parseShare(slot.share, npcPlans) === null);
  for (const slot of badShares) {
    problems.push(`${slot.slot} has ${badShareMessage(slot.share, npcPlans)}`);
  }
  for (const slot of plan.slots.filter((candidate) => !candidate.defined)) {
    problems.push(`${slot.slot} is not in npc_slots.csv`);
  }
  return [...problems, ...shareProblems(plan, npcPlans).map((found) => found.message)];
}

export function placementProblems(model: PlacementsModel, npcPlans: NpcPlanVocabulary): string[] {
  return model.plansFile.plans.flatMap((plan) => archetypeProblems(model, plan.id, npcPlans).map((found) => `${plan.id}: ${found}`));
}

export function blockingProblems(model: PlacementsModel, npcPlans: NpcPlanVocabulary): string[] {
  const problems: string[] = [];
  for (const plan of model.plansFile.plans) {
    const restSlots = plan.placements.filter((placement) => parseShare(placement.share, npcPlans)?.rest).length;
    if (restSlots > 1) {
      problems.push(`${plan.id}: ${restSlots} slots take the ${npcPlans.restShare}, and the game keeps only the first`);
    }
    for (const placement of plan.placements.filter((candidate) => parseShare(candidate.share, npcPlans) === null)) {
      problems.push(`${plan.id}: ${placement.slot} has ${badShareMessage(placement.share, npcPlans)}`);
    }
  }
  return problems;
}
