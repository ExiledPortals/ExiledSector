import { csvCell, parseCsvTable, serializeCsvRecords, splitList, type CsvColumn, type CsvTable } from '../../../shared/csv.ts';

export const BUILD_PLANS_RESOURCE = 'npc-build-plans';
export const ROLES_RESOURCE = 'npc-roles';
export const JOBS_RESOURCE = 'npc-jobs';
export const FLEET_THEMES_RESOURCE = 'npc-fleet-themes';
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

function themeColumnIds(themesText: string, column: string): Map<string, string[]> {
  const table = parseCsvTable(themesText);
  const idsByTheme = new Map<string, string[]>();
  for (const cells of table.rows) {
    const themeId = csvCell(table, cells, 'theme').trim();
    if (themeId !== '') {
      idsByTheme.set(
        themeId,
        parseWeights(csvCell(table, cells, column)).map((entry) => entry.id),
      );
    }
  }
  return idsByTheme;
}

export function themeFactionIds(themesText: string): Map<string, string[]> {
  return themeColumnIds(themesText, 'factions');
}

export function themeFleetTypeIds(themesText: string): Map<string, string[]> {
  return themeColumnIds(themesText, 'fleet_types');
}

export function planFactionIds(planId: string, factionsByTheme: ReadonlyMap<string, readonly string[]>, defaultSuffix: string): string[] {
  const themeFactions = factionsByTheme.get(planId);
  if (themeFactions) {
    return themeFactions.slice();
  }
  return planId.endsWith(defaultSuffix) && planId.length > defaultSuffix.length ? [planId.slice(0, -defaultSuffix.length)] : [];
}
