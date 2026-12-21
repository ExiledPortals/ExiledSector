import type { DataFiles } from '../../../api/client.ts';
import type { Vocabulary } from '../../../api/vocabulary.ts';
import { compareText } from '../../../shared/arrays.ts';
import { csvCell, parseCsvTable } from '../../../shared/csv.ts';
import type { PlanCheckContext } from './planChecks.ts';
import {
  BUILD_PLANS_RESOURCE,
  FLEET_THEMES_RESOURCE,
  JOBS_RESOURCE,
  parseBuildPlansCsv,
  planFactionIds,
  ROLES_RESOURCE,
  themeFactionIds,
  themeFleetTypeIds,
  type BuildPlansModel,
} from './plans.ts';

export const NPC_PLANS_RESOURCES = [BUILD_PLANS_RESOURCE, ROLES_RESOURCE, JOBS_RESOURCE, FLEET_THEMES_RESOURCE];
export const VANILLA_FLEET_TYPES = ['patrolSmall', 'patrolMedium', 'patrolLarge', 'taskForce', 'raider', 'inspectionFleet'];

export interface NpcPlansModel {
  plansFile: BuildPlansModel;
  roleIds: string[];
  jobIds: string[];
  factionsByTheme: Record<string, string[]>;
  fleetTypesByTheme: Record<string, string[]>;
}

function idColumn(text: string, column: string): string[] {
  const table = parseCsvTable(text);
  return table.rows.map((cells) => csvCell(table, cells, column).trim()).filter((id) => id !== '');
}

export function parseNpcPlansModel(files: DataFiles): NpcPlansModel {
  const themesText = files[FLEET_THEMES_RESOURCE].content;
  return {
    plansFile: parseBuildPlansCsv(files[BUILD_PLANS_RESOURCE].content),
    roleIds: idColumn(files[ROLES_RESOURCE].content, 'role'),
    jobIds: idColumn(files[JOBS_RESOURCE].content, 'job'),
    factionsByTheme: Object.fromEntries(themeFactionIds(themesText)),
    fleetTypesByTheme: Object.fromEntries(themeFleetTypeIds(themesText)),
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
    factionsByTheme: new Map(Object.entries(model.factionsByTheme)),
  };
}

export function factionsOfPlan(context: PlanCheckContext, planId: string): string[] {
  return planFactionIds(planId, context.factionsByTheme, context.npcPlans.defaultPlanSuffix);
}

export function fleetTypesOfPlan(model: NpcPlansModel, planId: string): string[] {
  const themeFleetTypes = model.fleetTypesByTheme[planId];
  return themeFleetTypes && themeFleetTypes.length > 0 ? themeFleetTypes : VANILLA_FLEET_TYPES;
}

export function planFactionOptions(model: NpcPlansModel, context: PlanCheckContext): string[] {
  return [...new Set(model.plansFile.plans.flatMap((plan) => factionsOfPlan(context, plan.id)))].sort(compareText);
}

export function isFileNote(planIndex: number, slotIndex: number): boolean {
  return planIndex === 0 && slotIndex === 0;
}
