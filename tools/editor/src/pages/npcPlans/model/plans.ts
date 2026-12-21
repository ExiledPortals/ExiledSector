import { csvCell, parseCsvTable, serializeCsvRecords, splitList, type CsvColumn, type CsvTable } from '../../../shared/csv.ts';
import { moveItem } from '../../../shared/arrays.ts';

export const BUILD_PLANS_RESOURCE = 'npc-build-plans';
export const ROLES_RESOURCE = 'npc-roles';
export const JOBS_RESOURCE = 'npc-jobs';
export const FLEET_THEMES_RESOURCE = 'npc-fleet-themes';
export const BUILD_PLANS_FILE_NAME = 'npc_build_plans.csv';
const WEIGHT_SEPARATOR = ':';
const LIST_JOINER = '; ';
const COPY_SUFFIX = '_copy';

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

export function formatWeights(entries: readonly WeightedEntry[]): string {
  return entries
    .filter((entry) => entry.id.trim() !== '')
    .map((entry) => (entry.weight.trim() === '' ? entry.id.trim() : `${entry.id.trim()}${WEIGHT_SEPARATOR}${entry.weight.trim()}`))
    .join(LIST_JOINER);
}

export function joinList(entries: readonly string[]): string {
  return entries.filter((entry) => entry.trim() !== '').join(LIST_JOINER);
}

export function themeFactionIds(themesText: string): Map<string, string[]> {
  const table = parseCsvTable(themesText);
  const factionsByTheme = new Map<string, string[]>();
  for (const cells of table.rows) {
    const themeId = csvCell(table, cells, 'theme').trim();
    if (themeId !== '') {
      factionsByTheme.set(
        themeId,
        parseWeights(csvCell(table, cells, 'factions')).map((entry) => entry.id),
      );
    }
  }
  return factionsByTheme;
}

export function idColumn(text: string, column: string): string[] {
  const table = parseCsvTable(text);
  return table.rows.map((cells) => csvCell(table, cells, column).trim()).filter((id) => id !== '');
}

export function planFactionIds(planId: string, factionsByTheme: ReadonlyMap<string, readonly string[]>, defaultSuffix: string): string[] {
  const themeFactions = factionsByTheme.get(planId);
  if (themeFactions) {
    return themeFactions.slice();
  }
  return planId.endsWith(defaultSuffix) && planId.length > defaultSuffix.length ? [planId.slice(0, -defaultSuffix.length)] : [];
}

export function newSlot(slotId: string): PlanSlot {
  return {
    cells: [],
    slot: slotId,
    hulls: '',
    share: '',
    main: 'ballistic',
    complement: '',
    range: 'mid',
    role: '',
    job: '',
    pressure: '',
    spike: '',
    finisher: '',
    treeFocus: '',
    officerSkills: '',
    safetyOverrides: '',
    convertedHangar: '',
    note: '',
  };
}

export function unusedId(baseId: string, takenIds: readonly string[]): string {
  if (!takenIds.includes(baseId)) {
    return baseId;
  }
  let counter = 2;
  while (takenIds.includes(`${baseId}_${counter}`)) {
    counter++;
  }
  return `${baseId}_${counter}`;
}

function copiedSlot(slot: PlanSlot, slotId: string): PlanSlot {
  return { ...slot, cells: slot.cells.slice(), slot: slotId, note: '' };
}

export function addPlan(plans: BuildPlan[], planId: string): number {
  plans.push({ id: unusedId(planId, plans.map((plan) => plan.id)), slots: [newSlot('main')] });
  return plans.length - 1;
}

export function copyPlan(plans: BuildPlan[], planIndex: number): number {
  const source = plans[planIndex];
  const copyId = unusedId(`${source.id}${COPY_SUFFIX}`, plans.map((plan) => plan.id));
  plans.splice(planIndex + 1, 0, { id: copyId, slots: source.slots.map((slot) => copiedSlot(slot, slot.slot)) });
  return planIndex + 1;
}

export function removePlan(plans: BuildPlan[], planIndex: number): void {
  plans.splice(planIndex, 1);
}

export function movePlan(plans: BuildPlan[], from: number, to: number): void {
  moveItem(plans, from, to);
}

export function addSlot(plan: BuildPlan): number {
  plan.slots.push(newSlot(unusedId('slot', plan.slots.map((slot) => slot.slot))));
  return plan.slots.length - 1;
}

export function copySlot(plan: BuildPlan, slotIndex: number): number {
  const source = plan.slots[slotIndex];
  const slotId = unusedId(`${source.slot}${COPY_SUFFIX}`, plan.slots.map((slot) => slot.slot));
  plan.slots.splice(slotIndex + 1, 0, copiedSlot(source, slotId));
  return slotIndex + 1;
}

export function removeSlot(plan: BuildPlan, slotIndex: number): void {
  plan.slots.splice(slotIndex, 1);
}

export function moveSlot(plan: BuildPlan, from: number, to: number): void {
  moveItem(plan.slots, from, to);
}
