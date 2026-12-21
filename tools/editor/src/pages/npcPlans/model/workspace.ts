import type { DataFiles } from '../../../api/client.ts';
import type { Vocabulary } from '../../../api/vocabulary.ts';
import { compareText } from '../../../shared/arrays.ts';
import type { PlanCheckContext } from './planChecks.ts';
import {
  BUILD_PLANS_FILE_NAME,
  BUILD_PLANS_RESOURCE,
  FLEET_THEMES_RESOURCE,
  idColumn,
  JOBS_RESOURCE,
  parseBuildPlansCsv,
  planFactionIds,
  ROLES_RESOURCE,
  serializeBuildPlansCsv,
  themeFactionIds,
  type BuildPlansModel,
} from './plans.ts';

export const NPC_PLANS_RESOURCES = [BUILD_PLANS_RESOURCE, ROLES_RESOURCE, JOBS_RESOURCE, FLEET_THEMES_RESOURCE];

export interface NpcPlansModel {
  plansFile: BuildPlansModel;
  roleIds: string[];
  jobIds: string[];
  factionsByTheme: Record<string, string[]>;
}

export function parseNpcPlansModel(files: DataFiles): NpcPlansModel {
  return {
    plansFile: parseBuildPlansCsv(files[BUILD_PLANS_RESOURCE].content),
    roleIds: idColumn(files[ROLES_RESOURCE].content, 'role'),
    jobIds: idColumn(files[JOBS_RESOURCE].content, 'job'),
    factionsByTheme: Object.fromEntries(themeFactionIds(files[FLEET_THEMES_RESOURCE].content)),
  };
}

export function npcPlansFiles(model: NpcPlansModel): Record<string, string> {
  return { [BUILD_PLANS_RESOURCE]: serializeBuildPlansCsv(model.plansFile) };
}

export function savedNpcPlansMessage(): string {
  return `Saved ${BUILD_PLANS_FILE_NAME}`;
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

export function planFactionOptions(model: NpcPlansModel, context: PlanCheckContext): string[] {
  return [...new Set(model.plansFile.plans.flatMap((plan) => factionsOfPlan(context, plan.id)))].sort(compareText);
}
