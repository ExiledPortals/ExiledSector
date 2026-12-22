import { csvCell, parseCsvTable, serializeCsvRecords, splitList, type CsvColumn, type CsvTable } from '../../../shared/csv.ts';

export const BUILD_PLANS_RESOURCE = 'npc-build-plans';
export const ROLES_RESOURCE = 'npc-roles';
export const JOBS_RESOURCE = 'npc-jobs';
export const ELITE_PLANS_RESOURCE = 'npc-elite-plans';
export const ANY_FACTION = 'any';
const WEIGHT_SEPARATOR = ':';

export interface PlanSlot {
  cells: string[];
  slot: string;
  hulls: string;
  share: string;
  main: string;
  complement: string;
  range: string;
  role: string;
  job: string;
  pressure: string;
  spike: string;
  finisher: string;
  treeFocus: string;
  officerSkills: string;
  safetyOverrides: string;
  convertedHangar: string;
  note: string;
}

interface PlanRow extends PlanSlot {
  id: string;
}

export interface BuildPlan {
  id: string;
  slots: PlanSlot[];
}

export interface BuildPlansModel {
  table: CsvTable;
  plans: BuildPlan[];
}

export interface WeightedEntry {
  id: string;
  weight: string;
}

export interface ElitePlan {
  id: string;
  factions: WeightedEntry[];
  volumes: WeightedEntry[];
  weaponWeights: WeightedEntry[];
  roles: WeightedEntry[];
  weaponBias: WeightedEntry[];
  treeFocus: WeightedEntry[];
  officerSkills: WeightedEntry[];
  safetyOverrides: string;
}

type ElitePlanRow = Record<keyof Omit<ElitePlan, 'safetyOverrides'>, string> & { safetyOverrides: string; note: string };

export const PLAN_COLUMNS: readonly CsvColumn<PlanRow>[] = [
  { column: 'plan', field: 'id' },
  { column: 'slot', field: 'slot' },
  { column: 'hulls', field: 'hulls' },
  { column: 'share', field: 'share' },
  { column: 'main', field: 'main' },
  { column: 'complement', field: 'complement' },
  { column: 'range', field: 'range' },
  { column: 'role', field: 'role' },
  { column: 'job', field: 'job' },
  { column: 'pressure', field: 'pressure' },
  { column: 'spike', field: 'spike' },
  { column: 'finisher', field: 'finisher' },
  { column: 'tree_focus', field: 'treeFocus' },
  { column: 'officer_skills', field: 'officerSkills' },
  { column: 'safety_overrides', field: 'safetyOverrides' },
  { column: 'converted_hangar', field: 'convertedHangar' },
  { column: 'note', field: 'note' },
];

export function parseBuildPlansCsv(text: string): BuildPlansModel {
  const table = parseCsvTable(text);
  const plans: BuildPlan[] = [];
  for (const cells of table.rows) {
    const row = Object.fromEntries(PLAN_COLUMNS.map((column) => [column.field, csvCell(table, cells, column.column).trim()])) as unknown as PlanRow;
    const { id: planId, ...slotFields } = row;
    const slot: PlanSlot = { ...slotFields, cells };
    const lastPlan = plans[plans.length - 1];
    if (lastPlan && lastPlan.id === planId) {
      lastPlan.slots.push(slot);
    } else {
      plans.push({ id: planId, slots: [slot] });
    }
  }
  return { table, plans };
}

export function serializeBuildPlansCsv(model: BuildPlansModel): string {
  const rows = model.plans.flatMap((plan) => plan.slots.map((slot): PlanRow => ({ ...slot, id: plan.id })));
  return serializeCsvRecords(model.table, rows, PLAN_COLUMNS);
}

export function parseWeights(text: string): WeightedEntry[] {
  return splitList(text).map((entry) => {
    const separator = entry.indexOf(WEIGHT_SEPARATOR);
    return separator < 0 ? { id: entry, weight: '' } : { id: entry.slice(0, separator).trim(), weight: entry.slice(separator + 1).trim() };
  });
}

export const ELITE_PLAN_COLUMNS: readonly CsvColumn<ElitePlanRow>[] = [
  { column: 'plan', field: 'id' },
  { column: 'factions', field: 'factions' },
  { column: 'volumes', field: 'volumes' },
  { column: 'weapon_weights', field: 'weaponWeights' },
  { column: 'roles', field: 'roles' },
  { column: 'weapon_bias', field: 'weaponBias' },
  { column: 'tree_focus', field: 'treeFocus' },
  { column: 'officer_skills', field: 'officerSkills' },
  { column: 'safety_overrides', field: 'safetyOverrides' },
  { column: 'note', field: 'note' },
];

export function parseElitePlansCsv(text: string): ElitePlan[] {
  const table = parseCsvTable(text);
  const plans: ElitePlan[] = [];
  for (const cells of table.rows) {
    const row = Object.fromEntries(ELITE_PLAN_COLUMNS.map((column) => [column.field, csvCell(table, cells, column.column).trim()])) as unknown as ElitePlanRow;
    if (row.id !== '') {
      plans.push({
        id: row.id,
        factions: parseWeights(row.factions),
        volumes: parseWeights(row.volumes),
        weaponWeights: parseWeights(row.weaponWeights),
        roles: parseWeights(row.roles),
        weaponBias: parseWeights(row.weaponBias),
        treeFocus: parseWeights(row.treeFocus),
        officerSkills: parseWeights(row.officerSkills),
        safetyOverrides: row.safetyOverrides,
      });
    }
  }
  return plans;
}

export function namedFactionIds(plan: ElitePlan): string[] {
  return plan.factions.map((entry) => entry.id).filter((factionId) => factionId !== ANY_FACTION);
}

export function rollsForAnyFaction(plan: ElitePlan): boolean {
  return plan.factions.some((entry) => entry.id === ANY_FACTION);
}
