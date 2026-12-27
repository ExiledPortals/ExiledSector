import type { DataFiles } from '../../../api/client.ts';
import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import type { CsvRecords } from '../../../shared/csv.ts';
import { parseShare, shareProblems } from '../../npcPlans/model/planChecks.ts';
import {
  BUILD_PLANS_RESOURCE,
  ELITE_PLANS_RESOURCE,
  joinPlans,
  parseBuildPlansCsv,
  parseElitePlansCsv,
  parseShipBuildsCsv,
  parseSlotsCsv,
  serializeBuildPlansCsv,
  SHIP_BUILDS_RESOURCE,
  SLOTS_RESOURCE,
  type BuildPlan,
  type BuildPlansModel,
  type PlanPlacements,
  type ShipBuild,
  type SlotDefinition,
} from '../../npcPlans/model/plans.ts';

export const SLOT_LIBRARY_RESOURCES = [BUILD_PLANS_RESOURCE, SLOTS_RESOURCE, SHIP_BUILDS_RESOURCE, ELITE_PLANS_RESOURCE];
export const NEW_PLACEMENT_SHARE = '0.1-0.2';
const PERCENT = 100;

export interface SlotLibraryModel {
  plansFile: BuildPlansModel;
  slotsFile: CsvRecords<SlotDefinition>;
  shipBuilds: ShipBuild[];
  elitePlanIds: string[];
}

export interface SharePercents {
  rest: boolean;
  min: number;
  max: number;
}

export function parseSlotLibrary(files: DataFiles): SlotLibraryModel {
  return {
    plansFile: parseBuildPlansCsv(files[BUILD_PLANS_RESOURCE].content),
    slotsFile: parseSlotsCsv(files[SLOTS_RESOURCE].content),
    shipBuilds: parseShipBuildsCsv(files[SHIP_BUILDS_RESOURCE].content).records,
    elitePlanIds: parseElitePlansCsv(files[ELITE_PLANS_RESOURCE].content).map((plan) => plan.id),
  };
}

export function serializeSlotLibrary(model: SlotLibraryModel): Record<string, string> {
  return { [BUILD_PLANS_RESOURCE]: serializeBuildPlansCsv(model.plansFile) };
}

export function archetypeIds(model: SlotLibraryModel): string[] {
  const placedIds = model.plansFile.plans.map((plan) => plan.id);
  return [...placedIds, ...model.elitePlanIds.filter((planId) => !placedIds.includes(planId))];
}

export function placementsOf(model: SlotLibraryModel, planId: string): PlanPlacements | undefined {
  return model.plansFile.plans.find((plan) => plan.id === planId);
}

export function joinedPlan(model: SlotLibraryModel, planId: string): BuildPlan {
  const placements = placementsOf(model, planId);
  return placements ? joinPlans({ table: model.plansFile.table, plans: [placements] }, model.slotsFile)[0] : { id: planId, slots: [] };
}

export function archetypesUsing(model: SlotLibraryModel, slotId: string): string[] {
  return model.plansFile.plans.filter((plan) => plan.placements.some((placement) => placement.slot === slotId)).map((plan) => plan.id);
}

export function placeSlot(model: SlotLibraryModel, planId: string, slotId: string): void {
  const placement = { cells: [], slot: slotId, share: NEW_PLACEMENT_SHARE, note: '' };
  const placements = placementsOf(model, planId);
  if (!placements) {
    model.plansFile.plans.push({ id: planId, placements: [placement] });
  } else if (!placements.placements.some((existing) => existing.slot === slotId)) {
    placements.placements.push(placement);
  }
}

export function removePlacement(model: SlotLibraryModel, planId: string, placementIndex: number): void {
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

export function setShare(model: SlotLibraryModel, planId: string, placementIndex: number, share: string): void {
  const placement = placementsOf(model, planId)?.placements[placementIndex];
  if (placement) {
    placement.share = share;
  }
}

export function sharePercents(shareText: string, restShare: string): SharePercents | null {
  const share = parseShare(shareText, restShare);
  if (!share) {
    return null;
  }
  return share.rest ? { rest: true, min: 0, max: 0 } : { rest: false, min: Math.round(share.min * PERCENT), max: Math.round(share.max * PERCENT) };
}

function fraction(percent: number): string {
  return String(Number((percent / PERCENT).toFixed(4)));
}

export function shareFromPercents(percents: SharePercents, restShare: string): string {
  if (percents.rest) {
    return restShare;
  }
  const min = Math.max(0, Math.min(PERCENT, percents.min));
  const max = Math.max(min, Math.min(PERCENT, percents.max));
  return min === max ? fraction(min) : `${fraction(min)}-${fraction(max)}`;
}

export function archetypeProblems(model: SlotLibraryModel, planId: string, npcPlans: NpcPlanVocabulary): string[] {
  const plan = joinedPlan(model, planId);
  const problems: string[] = [];
  const badShares = plan.slots.filter((slot) => parseShare(slot.share, npcPlans.restShare) === null);
  for (const slot of badShares) {
    problems.push(`${slot.slot} has share "${slot.share}", which is not min-max, one number or ${npcPlans.restShare}`);
  }
  for (const slot of plan.slots.filter((candidate) => !candidate.defined)) {
    problems.push(`${slot.slot} is not in npc_slots.csv`);
  }
  return [...problems, ...shareProblems(plan, npcPlans).map((found) => found.message)];
}

export function libraryProblems(model: SlotLibraryModel, npcPlans: NpcPlanVocabulary): string[] {
  return model.plansFile.plans.flatMap((plan) => archetypeProblems(model, plan.id, npcPlans).map((found) => `${plan.id}: ${found}`));
}

export function blockingProblems(model: SlotLibraryModel, npcPlans: NpcPlanVocabulary): string[] {
  const problems: string[] = [];
  for (const plan of model.plansFile.plans) {
    const restSlots = plan.placements.filter((placement) => parseShare(placement.share, npcPlans.restShare)?.rest).length;
    if (restSlots > 1) {
      problems.push(`${plan.id}: ${restSlots} slots take the ${npcPlans.restShare}, and the game keeps only the first`);
    }
    for (const placement of plan.placements.filter((candidate) => parseShare(candidate.share, npcPlans.restShare) === null)) {
      problems.push(`${plan.id}: ${placement.slot} has share "${placement.share}", which is not min-max, one number or ${npcPlans.restShare}`);
    }
  }
  return problems;
}
