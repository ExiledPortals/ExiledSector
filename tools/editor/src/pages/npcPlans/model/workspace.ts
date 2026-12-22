import type { DataFiles } from '../../../api/client.ts';
import type { Vocabulary } from '../../../api/vocabulary.ts';
import { compareText } from '../../../shared/arrays.ts';
import { csvCell, parseCsvTable } from '../../../shared/csv.ts';
import type { PlanCheckContext } from './planChecks.ts';
import {
  BUILD_PLANS_RESOURCE,
  ELITE_PLANS_RESOURCE,
  JOBS_RESOURCE,
  namedFactionIds,
  parseBuildPlansCsv,
  parseElitePlansCsv,
  ROLES_RESOURCE,
  rollsForAnyFaction,
  type BuildPlansModel,
  type ElitePlan,
} from './plans.ts';

export const NPC_PLANS_RESOURCES = [BUILD_PLANS_RESOURCE, ROLES_RESOURCE, JOBS_RESOURCE, ELITE_PLANS_RESOURCE];
export const VANILLA_FLEET_TYPES = ['patrolSmall', 'patrolMedium', 'patrolLarge', 'taskForce', 'raider', 'inspectionFleet'];

export interface NpcPlansModel {
  plansFile: BuildPlansModel;
  roleIds: string[];
  jobIds: string[];
  elitePlans: ElitePlan[];
}

function idColumn(text: string, column: string): string[] {
  const table = parseCsvTable(text);
  return table.rows.map((cells) => csvCell(table, cells, column).trim()).filter((id) => id !== '');
}

export function parseNpcPlansModel(files: DataFiles): NpcPlansModel {
  return {
    plansFile: parseBuildPlansCsv(files[BUILD_PLANS_RESOURCE].content),
    roleIds: idColumn(files[ROLES_RESOURCE].content, 'role'),
    jobIds: idColumn(files[JOBS_RESOURCE].content, 'job'),
    elitePlans: parseElitePlansCsv(files[ELITE_PLANS_RESOURCE].content),
  };
}

export function shipThemeTagIds(vocabulary: Vocabulary): string[] {
  return [...vocabulary.themeTagInfo.values()].filter((tag) => tag.scopes.includes('ship')).map((tag) => tag.id);
}

export function planCheckContext(model: NpcPlansModel, vocabulary: Vocabulary): PlanCheckContext {
  return {
    npcPlans: vocabulary.npcPlans,
    shipThemeTags: new Set(shipThemeTagIds(vocabulary)),
    roleIds: new Set(model.roleIds),
    jobIds: new Set(model.jobIds),
    elitePlans: new Map(model.elitePlans.map((plan) => [plan.id, plan])),
  };
}

export function factionsOfPlan(context: PlanCheckContext, planId: string): string[] {
  const elitePlan = context.elitePlans.get(planId);
  return elitePlan ? namedFactionIds(elitePlan) : [];
}

export function rollsForAnyFactionOf(context: PlanCheckContext, planId: string): boolean {
  const elitePlan = context.elitePlans.get(planId);
  return elitePlan ? rollsForAnyFaction(elitePlan) : false;
}

export function weightedWeaponsOfPlan(context: PlanCheckContext, planId: string): string[] {
  return (context.elitePlans.get(planId)?.weaponWeights ?? []).map((entry) => entry.id);
}

export function planFactionOptions(model: NpcPlansModel, context: PlanCheckContext): string[] {
  return [...new Set(model.plansFile.plans.flatMap((plan) => factionsOfPlan(context, plan.id)))].sort(compareText);
}

export function isFileNote(planIndex: number, slotIndex: number): boolean {
  return planIndex === 0 && slotIndex === 0;
}
