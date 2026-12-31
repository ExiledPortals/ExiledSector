import type { DataFiles } from '../../../api/client.ts';
import type { Vocabulary } from '../../../api/vocabulary.ts';
import { compareText } from '../../../shared/arrays.ts';
import { csvCell, parseCsvTable, type CsvRecords } from '../../../shared/csv.ts';
import { techCell } from '../../../shared/techLine.ts';
import {
  FACTION_TECH_RESOURCE,
  factionsRolling,
  parseOverridesCsv,
  type FactionTechRow,
  type TechOverrides,
  type TechPlacement,
} from '../../factionTech/model/factionTech.ts';
import type { ModifierLine } from '../../items/model/modifiers.ts';
import { auraItemIds, aurasWithIds, aurasWithWeight, auraEntries, hullItemLinesOf } from './auras.ts';
import type { PlanCheckContext, PlanFaction } from './checkProblems.ts';
import type { PlacementsModel } from './placements.ts';
import { capitalise, titleCase } from './planNames.ts';
import {
  BUILD_PLANS_RESOURCE,
  BUILDAROUNDS_RESOURCE,
  ELITE_PLANS_RESOURCE,
  elitePlansOf,
  JOBS_RESOURCE,
  parseBuildaroundsCsv,
  parseBuildPlansCsv,
  parseElitePlansFile,
  parseShipBuildsCsv,
  parseSlotsCsv,
  ROLES_RESOURCE,
  serializeBuildaroundsCsv,
  serializeBuildPlansCsv,
  serializeElitePlansFile,
  SHIP_BUILDS_RESOURCE,
  SLOTS_RESOURCE,
  type Buildaround,
  type ElitePlanRecord,
  type ShipBuild,
} from './plans.ts';

export const SKILL_TYPES_RESOURCE = 'types';
const HULL_ITEMS_RESOURCE = 'hull-items';
const ITEM_MODIFIERS_RESOURCE = 'item-modifiers';
export const NPC_PLANS_RESOURCES = [
  BUILD_PLANS_RESOURCE,
  SLOTS_RESOURCE,
  SHIP_BUILDS_RESOURCE,
  BUILDAROUNDS_RESOURCE,
  ROLES_RESOURCE,
  JOBS_RESOURCE,
  ELITE_PLANS_RESOURCE,
  SKILL_TYPES_RESOURCE,
  HULL_ITEMS_RESOURCE,
  ITEM_MODIFIERS_RESOURCE,
  FACTION_TECH_RESOURCE,
];
export const VANILLA_FLEET_TYPES = ['patrolSmall', 'patrolMedium', 'patrolLarge', 'taskForce', 'raider', 'inspectionFleet'];

export interface NpcPlansModel extends PlacementsModel {
  shipBuildsFile: CsvRecords<ShipBuild>;
  buildaroundsFile: CsvRecords<Buildaround>;
  roleIds: string[];
  jobIds: string[];
  elitePlansFile: CsvRecords<ElitePlanRecord>;
  skillTypeNames: Map<string, string>;
  skillTypeIcons: Map<string, string>;
  hullItemLines: Map<string, ModifierLine[]>;
  techOverrides: TechOverrides;
  removedAuraWeights: Record<string, Record<string, string>>;
}

export interface AuraOwner {
  kind: 'archetype' | 'buildaround';
  id: string;
}

function idColumn(text: string, column: string): string[] {
  const table = parseCsvTable(text);
  return table.rows.map((cells) => csvCell(table, cells, column).trim()).filter((id) => id !== '');
}

interface SkillTypeEntry {
  id?: unknown;
  name?: unknown;
  icon?: unknown;
}

function skillTypeEntries(typesText: string): SkillTypeEntry[] {
  return (JSON.parse(typesText) as { skillTypes?: SkillTypeEntry[] }).skillTypes ?? [];
}

export function skillTypeNamesOf(typesText: string): Map<string, string> {
  const types = skillTypeEntries(typesText);
  return new Map(types.filter((type) => typeof type.id === 'string').map((type) => [String(type.id), typeof type.name === 'string' ? type.name : String(type.id)]));
}

export function skillTypeIconsOf(typesText: string): Map<string, string> {
  return new Map(
    skillTypeEntries(typesText)
      .filter((type) => typeof type.id === 'string' && typeof type.icon === 'string' && type.icon !== '')
      .map((type) => [String(type.id), String(type.icon)]),
  );
}

export function parseNpcPlansModel(files: DataFiles): NpcPlansModel {
  return {
    plansFile: parseBuildPlansCsv(files[BUILD_PLANS_RESOURCE].content),
    slotsFile: parseSlotsCsv(files[SLOTS_RESOURCE].content),
    shipBuildsFile: parseShipBuildsCsv(files[SHIP_BUILDS_RESOURCE].content),
    buildaroundsFile: parseBuildaroundsCsv(files[BUILDAROUNDS_RESOURCE].content),
    roleIds: idColumn(files[ROLES_RESOURCE].content, 'role'),
    jobIds: idColumn(files[JOBS_RESOURCE].content, 'job'),
    elitePlansFile: parseElitePlansFile(files[ELITE_PLANS_RESOURCE].content),
    skillTypeNames: skillTypeNamesOf(files[SKILL_TYPES_RESOURCE].content),
    skillTypeIcons: skillTypeIconsOf(files[SKILL_TYPES_RESOURCE].content),
    hullItemLines: hullItemLinesOf(files[HULL_ITEMS_RESOURCE].content, files[ITEM_MODIFIERS_RESOURCE].content),
    techOverrides: parseOverridesCsv(files[FACTION_TECH_RESOURCE].content),
    removedAuraWeights: {},
  };
}

export function serializeNpcPlansModel(model: NpcPlansModel): Record<string, string> {
  return {
    [BUILD_PLANS_RESOURCE]: serializeBuildPlansCsv(model.plansFile),
    [BUILDAROUNDS_RESOURCE]: serializeBuildaroundsCsv(model.buildaroundsFile),
    [ELITE_PLANS_RESOURCE]: serializeElitePlansFile(model.elitePlansFile),
  };
}

export function elitePlanIds(model: NpcPlansModel): string[] {
  return elitePlansOf(model.elitePlansFile).map((plan) => plan.id);
}

function elitePlanRecord(model: NpcPlansModel, planId: string): ElitePlanRecord | undefined {
  return model.elitePlansFile.records.find((candidate) => candidate.id.trim() === planId);
}

export function setSplashChance(model: NpcPlansModel, planId: string, splashChance: string): void {
  const record = elitePlanRecord(model, planId);
  if (record) {
    record.splashChance = splashChance;
  }
}

function buildaroundRecord(model: NpcPlansModel, buildaroundId: string): Buildaround | undefined {
  return model.buildaroundsFile.records.find((candidate) => candidate.id === buildaroundId);
}

export function setBuildaroundGrants(model: NpcPlansModel, buildaroundId: string, changes: Partial<Buildaround>): void {
  const record = buildaroundRecord(model, buildaroundId);
  if (record) {
    Object.assign(record, changes);
  }
}

function auraRecord(model: NpcPlansModel, owner: AuraOwner): Pick<Buildaround, 'auras'> | undefined {
  return owner.kind === 'archetype' ? elitePlanRecord(model, owner.id) : buildaroundRecord(model, owner.id);
}

export function pickAuras(model: NpcPlansModel, owner: AuraOwner, auraIds: readonly string[]): void {
  const record = auraRecord(model, owner);
  if (!record) {
    return;
  }
  const removedWeights = (model.removedAuraWeights[`${owner.kind} ${owner.id}`] ??= {});
  const listedAuras = auraEntries(record.auras);
  record.auras = aurasWithIds(record.auras, auraIds, removedWeights);
  for (const entry of listedAuras) {
    if (!auraIds.includes(entry.id)) {
      removedWeights[entry.id] = entry.weight;
    }
  }
}

export function setAuraWeight(model: NpcPlansModel, owner: AuraOwner, auraId: string, weight: string): void {
  const record = auraRecord(model, owner);
  if (record) {
    record.auras = aurasWithWeight(record.auras, auraId, weight);
  }
}

export function setTechPosition(model: NpcPlansModel, planId: string, position: number): void {
  const record = elitePlanRecord(model, planId);
  if (record) {
    record.tech = techCell(position);
  }
}

export function shipThemeTagIds(vocabulary: Vocabulary): string[] {
  return [...vocabulary.themeTagInfo.values()].filter((tag) => tag.scopes.includes('ship')).map((tag) => tag.id);
}

function byFirstId<Row extends { id: string }>(rows: readonly Row[]): Map<string, Row> {
  const byId = new Map<string, Row>();
  for (const row of rows) {
    if (row.id !== '' && !byId.has(row.id)) {
      byId.set(row.id, row);
    }
  }
  return byId;
}

function planFactionOf({ faction, loaded }: FactionTechRow): PlanFaction {
  return { id: faction.id, name: loaded ? capitalise(faction.name) : titleCase(faction.id), vanilla: loaded && faction.mod === undefined };
}

export function planCheckContext(model: NpcPlansModel, vocabulary: Vocabulary, techPlacement: TechPlacement | null): PlanCheckContext {
  const elitePlans = elitePlansOf(model.elitePlansFile);
  return {
    npcPlans: vocabulary.npcPlans,
    shipThemeTags: new Set(shipThemeTagIds(vocabulary)),
    roleIds: new Set(model.roleIds),
    jobIds: new Set(model.jobIds),
    auraIds: new Set(auraItemIds(model.hullItemLines)),
    elitePlans: new Map(elitePlans.map((plan) => [plan.id, plan])),
    factionsByPlan: new Map(techPlacement === null ? [] : elitePlans.map((plan) => [plan.id, factionsRolling(techPlacement, plan.tech).map(planFactionOf)])),
    shipBuilds: byFirstId(model.shipBuildsFile.records),
    buildarounds: byFirstId(model.buildaroundsFile.records),
    skillTypeNames: model.skillTypeNames,
  };
}

export function factionsOfPlan(context: PlanCheckContext, planId: string): readonly PlanFaction[] {
  return context.factionsByPlan.get(planId) ?? [];
}

export function vanillaFactionIdsOfPlan(context: PlanCheckContext, planId: string): string[] {
  return factionsOfPlan(context, planId)
    .filter((faction) => faction.vanilla)
    .map((faction) => faction.id);
}

export function weightedWeaponsOfPlan(context: PlanCheckContext, planId: string): string[] {
  return (context.elitePlans.get(planId)?.weaponWeights ?? []).map((entry) => entry.id);
}

export interface FactionOption {
  value: string;
  label: string;
}

export function factionOptions(factions: readonly { id: string; name: string }[]): FactionOption[] {
  const nameCounts = new Map<string, number>();
  factions.forEach((faction) => nameCounts.set(faction.name, (nameCounts.get(faction.name) ?? 0) + 1));
  return factions.map((faction) => ({ value: faction.id, label: (nameCounts.get(faction.name) ?? 0) > 1 ? `${faction.name} (${faction.id})` : faction.name }));
}

export function planFactionOptions(planIds: readonly string[], context: PlanCheckContext): FactionOption[] {
  const factionById = new Map(planIds.flatMap((planId) => factionsOfPlan(context, planId)).map((faction) => [faction.id, faction]));
  return factionOptions([...factionById.values()].sort((first, second) => compareText(first.id, second.id)));
}
