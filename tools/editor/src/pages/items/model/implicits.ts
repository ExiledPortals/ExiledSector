import type { Vocabulary } from '../../../api/vocabulary.ts';
import { csvTableFromRows, parseCsvTable, serializeCsvTable, splitList, trimmedCsvCells, type CsvTable } from '../../../shared/csv.ts';
import { ANY_SYSTEM_TYPE, HULL_ITEM_TYPE } from './definitions.ts';
import type { ItemFamily } from './itemFamily.ts';
import { MODIFIER_REFERENCE_MARK, SUBROUTINE_TYPE, UNLOCKED_LPC_TYPE, UNLOCKED_WEAPON_TYPE, type ItemModifier } from './modifiers.ts';

const COMPACT_SEPARATOR = ';';
const SPACED_SEPARATOR = '; ';

export interface CorruptionPool {
  resource: string;
  fileName: string;
  label: string;
  itemType: string;
}

export const SUBROUTINE_CORRUPTION_POOL: CorruptionPool = {
  resource: 'subroutine-corruption-implicits',
  fileName: 'subroutine_corruption_implicits.csv',
  label: 'Subroutine corruption pool',
  itemType: SUBROUTINE_TYPE,
};

export const HULL_ITEM_CORRUPTION_POOL: CorruptionPool = {
  resource: 'hull-item-corruption-implicits',
  fileName: 'hull_item_corruption_implicits.csv',
  label: 'Hull item corruption pool',
  itemType: HULL_ITEM_TYPE,
};

export const UNLOCKED_WEAPON_CORRUPTION_POOL: CorruptionPool = {
  resource: 'unlocked-weapon-corruption-implicits',
  fileName: 'unlocked_weapon_corruption_implicits.csv',
  label: 'DRM-unlocked weapon corruption pool',
  itemType: UNLOCKED_WEAPON_TYPE,
};

export const UNLOCKED_LPC_CORRUPTION_POOL: CorruptionPool = {
  resource: 'unlocked-lpc-corruption-implicits',
  fileName: 'unlocked_lpc_corruption_implicits.csv',
  label: 'DRM-unlocked LPC corruption pool',
  itemType: UNLOCKED_LPC_TYPE,
};

export const CORRUPTION_POOLS: readonly CorruptionPool[] = [
  SUBROUTINE_CORRUPTION_POOL,
  HULL_ITEM_CORRUPTION_POOL,
  UNLOCKED_WEAPON_CORRUPTION_POOL,
  UNLOCKED_LPC_CORRUPTION_POOL,
];

export interface ImplicitReference {
  modifierId: string;
  inlineText?: string;
}

export interface ImplicitRow {
  cells: string[];
  section: string;
  implicits: ImplicitReference[];
}

export interface ImplicitsModel {
  table: CsvTable;
  rows: ImplicitRow[];
}

export const CORRUPTION_TIER_OVERRIDE_COLUMNS = ['tier_2', 'tier_3'] as const;
export type CorruptionTierOverrideColumn = (typeof CORRUPTION_TIER_OVERRIDE_COLUMNS)[number];

export const CORRUPTION_FIRST_TIER_COLUMN = 'first_tier';
const CORRUPTION_TIER_OVERRIDE_NUMBERS: Record<CorruptionTierOverrideColumn, number> = { tier_2: 2, tier_3: 3 };

export interface CorruptionPoolEntry {
  cells: string[];
  implicit: ImplicitReference;
  firstTier: string;
  tierOverrides: Partial<Record<CorruptionTierOverrideColumn, ImplicitReference>>;
}

export function corruptionPoolReferences(entry: CorruptionPoolEntry): ImplicitReference[] {
  return [entry.implicit, ...CORRUPTION_TIER_OVERRIDE_COLUMNS.flatMap((column) => entry.tierOverrides[column] ?? [])];
}

export interface CorruptionPoolModel {
  pool: CorruptionPool;
  table: CsvTable;
  entries: CorruptionPoolEntry[];
}

export function sectionKinds(vocabulary: Vocabulary): string[] {
  return vocabulary.sectionItemTypes.slice();
}

export function implicitGroups(family: ItemFamily, vocabulary: Vocabulary): string[] {
  return family === 'chart' ? [...vocabulary.chartSystemTypes, ANY_SYSTEM_TYPE] : sectionKinds(vocabulary);
}

export function parseImplicitReferences(text: string): ImplicitReference[] {
  return splitList(text).map((entry) =>
    entry.startsWith(MODIFIER_REFERENCE_MARK) ? { modifierId: entry.slice(MODIFIER_REFERENCE_MARK.length).trim() } : { modifierId: '', inlineText: entry },
  );
}

export function referenceSeparator(text: string): string {
  return text.includes(SPACED_SEPARATOR) || !text.includes(COMPACT_SEPARATOR) ? SPACED_SEPARATOR : COMPACT_SEPARATOR;
}

export function formatImplicitReferences(references: ImplicitReference[], separator: string = SPACED_SEPARATOR): string {
  return references.map((reference) => reference.inlineText ?? MODIFIER_REFERENCE_MARK + reference.modifierId).join(separator);
}

function parseImplicitRows(table: CsvTable, groupColumn: 'section' | 'system_type', groups: string[]): ImplicitRow[] {
  const rows = table.rows.map((cells): ImplicitRow => {
    const columns = trimmedCsvCells(table, cells, [groupColumn, 'implicits']);
    return { cells, section: columns[groupColumn], implicits: parseImplicitReferences(columns.implicits) };
  });
  for (const group of groups) {
    if (!rows.some((row) => row.section === group)) {
      rows.push({ cells: [], section: group, implicits: [] });
    }
  }
  return rows;
}

function savedRows(model: ImplicitsModel): ImplicitRow[] {
  return model.rows.filter((row) => row.cells.length > 0 || row.implicits.length > 0);
}

export function parseImplicitsCsv(text: string, vocabulary: Vocabulary): ImplicitsModel {
  const table = parseCsvTable(text);
  return { table, rows: parseImplicitRows(table, 'section', sectionKinds(vocabulary)) };
}

export function serializeImplicitsCsv(model: ImplicitsModel): string {
  return serializeCsvTable(
    csvTableFromRows(model.table, savedRows(model), (row) => ({ section: row.section, implicits: formatImplicitReferences(row.implicits) })),
  );
}

export function parseStarChartImplicitsCsv(text: string, vocabulary: Vocabulary): ImplicitsModel {
  const table = parseCsvTable(text);
  return { table, rows: parseImplicitRows(table, 'system_type', implicitGroups('chart', vocabulary)) };
}

export function serializeStarChartImplicitsCsv(model: ImplicitsModel): string {
  return serializeCsvTable(
    csvTableFromRows(model.table, savedRows(model), (row) => ({ system_type: row.section, implicits: formatImplicitReferences(row.implicits) })),
  );
}

function poolReference(text: string): ImplicitReference {
  const references = parseImplicitReferences(text);
  if (references.length === 0) {
    return { modifierId: '' };
  }
  return references.length === 1 ? references[0] : { modifierId: '', inlineText: String(text).trim() };
}

export function parseCorruptionPoolCsv(text: string, pool: CorruptionPool = SUBROUTINE_CORRUPTION_POOL): CorruptionPoolModel {
  const table = parseCsvTable(text);
  return {
    pool,
    table,
    entries: table.rows.map((cells) => {
      const columns = trimmedCsvCells(table, cells, ['implicit', CORRUPTION_FIRST_TIER_COLUMN, ...CORRUPTION_TIER_OVERRIDE_COLUMNS]);
      const tierOverrides: CorruptionPoolEntry['tierOverrides'] = {};
      for (const column of CORRUPTION_TIER_OVERRIDE_COLUMNS) {
        if (columns[column] !== '') {
          tierOverrides[column] = poolReference(columns[column]);
        }
      }
      return { cells, implicit: poolReference(columns.implicit), firstTier: columns[CORRUPTION_FIRST_TIER_COLUMN], tierOverrides };
    }),
  };
}

export function serializeCorruptionPoolCsv(model: CorruptionPoolModel): string {
  return serializeCsvTable(
    csvTableFromRows(model.table, model.entries, (entry) => {
      const values: Record<string, string> = { implicit: formatImplicitReferences([entry.implicit]) };
      if (entry.firstTier !== '' || model.table.header.includes(CORRUPTION_FIRST_TIER_COLUMN)) {
        values[CORRUPTION_FIRST_TIER_COLUMN] = entry.firstTier;
      }
      for (const column of CORRUPTION_TIER_OVERRIDE_COLUMNS) {
        const override = entry.tierOverrides[column];
        if (override !== undefined || model.table.header.includes(column)) {
          values[column] = override === undefined ? '' : formatImplicitReferences([override]);
        }
      }
      return values;
    }),
  );
}

function corruptionTierIssues(poolLabel: string, entry: CorruptionPoolEntry, catalogue: Map<string, ItemModifier>, otherFiles: ReadonlyMap<string, string>): string[] {
  const base = catalogue.get(entry.implicit.modifierId);
  if (!base) {
    return [];
  }
  const firstTier = Number(entry.firstTier || '1');
  return CORRUPTION_TIER_OVERRIDE_COLUMNS.filter((column) => CORRUPTION_TIER_OVERRIDE_NUMBERS[column] > firstTier).flatMap((column) => {
    const tier = CORRUPTION_TIER_OVERRIDE_NUMBERS[column];
    const overrideReference = entry.tierOverrides[column];
    if (!overrideReference) {
      const generatedId = `${base.id}_TIER_${tier}`;
      return catalogue.has(generatedId) || otherFiles.has(generatedId)
        ? [`${poolLabel} generates ${generatedId} for tier ${tier} of ${base.id}, but a modifier already has that id; rename that modifier or list it in the ${column} column`]
        : [];
    }
    const override = catalogue.get(overrideReference.modifierId);
    const overrideEffects = new Set(override?.lines.map((line) => line.effect));
    const missingEffects = [...new Set(base.lines.map((line) => line.effect))].filter((effect) => !overrideEffects.has(effect));
    return override && missingEffects.length > 0
      ? [`${poolLabel} uses ${override.id} for tier ${tier} of ${base.id}, but it lacks ${missingEffects.join(', ')}`]
      : [];
  });
}

export function corruptionPoolTierIssues(
  pools: readonly CorruptionPoolModel[],
  catalogue: Map<string, ItemModifier>,
  otherFiles: ReadonlyMap<string, string> = new Map(),
): string[] {
  return pools.flatMap(({ pool, entries }) => entries.flatMap((entry) => corruptionTierIssues(pool.label, entry, catalogue, otherFiles)));
}
