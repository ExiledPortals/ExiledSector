import { csvCell, parseCsvRecords, parseCsvTable, serializeCsvRecords, splitList, type CsvColumn, type CsvRecord, type CsvRecords, type CsvTable } from '../../../shared/csv.ts';

export const BUILD_PLANS_RESOURCE = 'npc-build-plans';
export const SLOTS_RESOURCE = 'npc-slots';
export const SHIP_BUILDS_RESOURCE = 'npc-ship-builds';
export const BUILDAROUNDS_RESOURCE = 'npc-buildarounds';
export const ROLES_RESOURCE = 'npc-roles';
export const JOBS_RESOURCE = 'npc-jobs';
export const ELITE_PLANS_RESOURCE = 'npc-elite-plans';
export const ANY_FACTION = 'any';

export const WEAPON_BIAS_TAGS = [
  'long_range',
  'short_range',
  'point_defense',
  'anti_fighter',
  'strike',
  'burst',
  'sustain',
  'shield_pressure',
  'armour_cracking',
  'disable',
  'ballistic',
  'energy',
  'beam',
  'missile',
];
const WEIGHT_SEPARATOR = ':';

export interface SlotDefinition extends CsvRecord {
  builds: string;
  treeFocus: string;
  officerSkills: string;
  buildaround: string;
  prefersSpeed: string;
  note: string;
}

export interface PlanSlot {
  slot: string;
  share: string;
  defined: boolean;
  builds: string;
  treeFocus: string;
  officerSkills: string;
  buildaround: string;
  prefersSpeed: string;
  note: string;
}

export interface BuildPlan {
  id: string;
  slots: PlanSlot[];
}

export interface SlotPlacement {
  cells: string[];
  slot: string;
  share: string;
  note: string;
}

interface PlacementRow extends SlotPlacement {
  id: string;
}

export interface PlanPlacements {
  id: string;
  placements: SlotPlacement[];
}

export interface BuildPlansModel {
  table: CsvTable;
  plans: PlanPlacements[];
}

export interface ShipBuild extends CsvRecord {
  hulls: string;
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
  note: string;
}

export interface Buildaround extends CsvRecord {
  nodes: string;
  wings: string;
  personality: string;
  weapons: string;
  lean: string;
  treeFocus: string;
  officerSkills: string;
  affinity: string;
  hulls: string;
  root: string;
  wingRole: string;
  dMods: string;
  preferredHullMods: string;
  note: string;
}

export interface WeightedEntry {
  id: string;
  weight: string;
}

export interface ElitePlan {
  id: string;
  factions: WeightedEntry[];
  volumes: WeightedEntry[];
  tech: string;
  weaponWeights: WeightedEntry[];
  roles: WeightedEntry[];
  weaponBias: WeightedEntry[];
  treeFocus: WeightedEntry[];
  officerSkills: WeightedEntry[];
  splashChance: string;
}

export interface ElitePlanRecord extends CsvRecord {
  factions: string;
  volumes: string;
  tech: string;
  weaponWeights: string;
  roles: string;
  weaponBias: string;
  treeFocus: string;
  officerSkills: string;
  splashChance: string;
  note: string;
}

export const PLAN_COLUMNS: readonly CsvColumn<PlacementRow>[] = [
  { column: 'plan', field: 'id' },
  { column: 'slot', field: 'slot' },
  { column: 'share', field: 'share' },
  { column: 'note', field: 'note' },
];

export const SLOT_COLUMNS: readonly CsvColumn<SlotDefinition>[] = [
  { column: 'slot', field: 'id' },
  { column: 'builds', field: 'builds' },
  { column: 'tree_focus', field: 'treeFocus' },
  { column: 'officer_skills', field: 'officerSkills' },
  { column: 'buildaround', field: 'buildaround' },
  { column: 'prefers_speed', field: 'prefersSpeed' },
  { column: 'note', field: 'note' },
];

export const SHIP_BUILD_COLUMNS: readonly CsvColumn<ShipBuild>[] = [
  { column: 'build', field: 'id' },
  { column: 'hulls', field: 'hulls' },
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
  { column: 'note', field: 'note' },
];

export const BUILDAROUND_COLUMNS: readonly CsvColumn<Buildaround>[] = [
  { column: 'buildaround', field: 'id' },
  { column: 'nodes', field: 'nodes' },
  { column: 'wings', field: 'wings' },
  { column: 'personality', field: 'personality' },
  { column: 'weapons', field: 'weapons' },
  { column: 'lean', field: 'lean' },
  { column: 'tree_focus', field: 'treeFocus' },
  { column: 'officer_skills', field: 'officerSkills' },
  { column: 'affinity', field: 'affinity' },
  { column: 'hulls', field: 'hulls' },
  { column: 'root', field: 'root' },
  { column: 'wing_role', field: 'wingRole' },
  { column: 'd_mods', field: 'dMods' },
  { column: 'preferred_hull_mods', field: 'preferredHullMods' },
  { column: 'note', field: 'note' },
];

export function parseBuildPlansCsv(text: string): BuildPlansModel {
  const table = parseCsvTable(text);
  const plans: PlanPlacements[] = [];
  for (const cells of table.rows) {
    const row = Object.fromEntries(PLAN_COLUMNS.map((column) => [column.field, csvCell(table, cells, column.column).trim()])) as unknown as PlacementRow;
    const { id: planId, ...placementFields } = row;
    const placement: SlotPlacement = { ...placementFields, cells };
    const lastPlan = plans[plans.length - 1];
    if (lastPlan && lastPlan.id === planId) {
      lastPlan.placements.push(placement);
    } else {
      plans.push({ id: planId, placements: [placement] });
    }
  }
  return { table, plans };
}

export function serializeBuildPlansCsv(model: BuildPlansModel): string {
  const rows = model.plans.flatMap((plan) => plan.placements.map((placement): PlacementRow => ({ ...placement, id: plan.id })));
  return serializeCsvRecords(model.table, rows, PLAN_COLUMNS);
}

export function parseSlotsCsv(text: string): CsvRecords<SlotDefinition> {
  return parseCsvRecords(text, SLOT_COLUMNS);
}

export function serializeSlotsCsv(model: CsvRecords<SlotDefinition>): string {
  return serializeCsvRecords(model.table, model.records, SLOT_COLUMNS);
}

export function joinPlans(plansFile: BuildPlansModel, slotsFile: CsvRecords<SlotDefinition>): BuildPlan[] {
  const fileNoteSlot = slotsFile.records[0];
  const slotsById = new Map<string, SlotDefinition>();
  for (const definition of slotsFile.records) {
    if (!slotsById.has(definition.id)) {
      slotsById.set(definition.id, definition);
    }
  }
  return plansFile.plans.map((plan) => ({
    id: plan.id,
    slots: plan.placements.map((placement): PlanSlot => {
      const definition = slotsById.get(placement.slot);
      return {
        slot: placement.slot,
        share: placement.share,
        defined: definition !== undefined,
        builds: definition?.builds ?? '',
        treeFocus: definition?.treeFocus ?? '',
        officerSkills: definition?.officerSkills ?? '',
        buildaround: definition?.buildaround ?? '',
        prefersSpeed: definition?.prefersSpeed ?? '',
        note: definition === undefined || definition === fileNoteSlot ? '' : definition.note,
      };
    }),
  }));
}

export function parseShipBuildsCsv(text: string): CsvRecords<ShipBuild> {
  return parseCsvRecords(text, SHIP_BUILD_COLUMNS);
}

export function serializeShipBuildsCsv(model: CsvRecords<ShipBuild>): string {
  return serializeCsvRecords(model.table, model.records, SHIP_BUILD_COLUMNS);
}

export function parseBuildaroundsCsv(text: string): CsvRecords<Buildaround> {
  return parseCsvRecords(text, BUILDAROUND_COLUMNS);
}

export function serializeBuildaroundsCsv(model: CsvRecords<Buildaround>): string {
  return serializeCsvRecords(model.table, model.records, BUILDAROUND_COLUMNS);
}

export function slotBuildIds(slot: PlanSlot): string[] {
  return splitList(slot.builds);
}

export function slotBuildarounds(slot: PlanSlot): WeightedEntry[] {
  return parseWeights(slot.buildaround);
}

const YES = ['yes', 'true', 'y', '1'];
const NO = ['no', 'false', 'n', '0'];

export function slotPrefersSpeed(slot: PlanSlot): boolean | null {
  const flag = slot.prefersSpeed.trim().toLowerCase();
  if (flag === '' || NO.includes(flag)) {
    return false;
  }
  return YES.includes(flag) ? true : null;
}

export function parseWeights(text: string): WeightedEntry[] {
  return splitList(text).map((entry) => {
    const separator = entry.indexOf(WEIGHT_SEPARATOR);
    return separator < 0 ? { id: entry, weight: '' } : { id: entry.slice(0, separator).trim(), weight: entry.slice(separator + 1).trim() };
  });
}

export const ELITE_PLAN_COLUMNS: readonly CsvColumn<ElitePlanRecord>[] = [
  { column: 'plan', field: 'id' },
  { column: 'factions', field: 'factions' },
  { column: 'volumes', field: 'volumes' },
  { column: 'tech', field: 'tech' },
  { column: 'weapon_weights', field: 'weaponWeights' },
  { column: 'roles', field: 'roles' },
  { column: 'weapon_bias', field: 'weaponBias' },
  { column: 'tree_focus', field: 'treeFocus' },
  { column: 'officer_skills', field: 'officerSkills' },
  { column: 'splash_chance', field: 'splashChance' },
  { column: 'note', field: 'note' },
];

export function parseElitePlansFile(text: string): CsvRecords<ElitePlanRecord> {
  return parseCsvRecords(text, ELITE_PLAN_COLUMNS);
}

export function serializeElitePlansFile(model: CsvRecords<ElitePlanRecord>): string {
  return serializeCsvRecords(model.table, model.records, ELITE_PLAN_COLUMNS);
}

export function elitePlansOf(file: CsvRecords<ElitePlanRecord>): ElitePlan[] {
  return file.records
    .filter((record) => record.id.trim() !== '')
    .map((record) => ({
      id: record.id.trim(),
      factions: parseWeights(record.factions),
      volumes: parseWeights(record.volumes),
      tech: record.tech.trim(),
      weaponWeights: parseWeights(record.weaponWeights),
      roles: parseWeights(record.roles),
      weaponBias: parseWeights(record.weaponBias),
      treeFocus: parseWeights(record.treeFocus),
      officerSkills: parseWeights(record.officerSkills),
      splashChance: record.splashChance.trim(),
    }));
}

export function parseElitePlansCsv(text: string): ElitePlan[] {
  return elitePlansOf(parseElitePlansFile(text));
}

const PERCENT = 100;

export function splashChancePercent(splashChance: string): number | null {
  const chance = Number(splashChance);
  return splashChance.trim() === '' || !Number.isFinite(chance) || chance < 0 || chance > 1 ? null : Math.round(chance * PERCENT);
}

export function splashChanceFromPercent(percent: number | null): string {
  return percent === null ? '' : String(percent / PERCENT);
}


export function namedFactionIds(plan: ElitePlan): string[] {
  return plan.factions.map((entry) => entry.id).filter((factionId) => factionId !== ANY_FACTION);
}

export function rollsForAnyFaction(plan: ElitePlan): boolean {
  return plan.factions.some((entry) => entry.id === ANY_FACTION);
}
