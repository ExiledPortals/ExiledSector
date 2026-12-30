import { csvCell, csvTableFromRows, parseCsvTable, serializeCsvTable, type CsvTable } from '../../../shared/csv.ts';
import { formatImplicitReferences, parseImplicitReferences, referenceSeparator, type ImplicitReference } from './implicits.ts';
import { UNLOCKED_LPC_TYPE, UNLOCKED_WEAPON_TYPE, type ItemModifier } from './modifiers.ts';

export interface UnlockedUniquesFile {
  resource: string;
  fileName: string;
  itemType: string;
}

export interface UnlockedUniqueRow {
  cells: string[];
  id: string;
  lines: ImplicitReference[];
  separator: string;
}

export interface UnlockedUniquesModel {
  file: UnlockedUniquesFile;
  table: CsvTable;
  rows: UnlockedUniqueRow[];
}

export interface UnlockedUniqueReference {
  uniqueId: string;
  itemType: string;
  reference: ImplicitReference;
}

export const UNLOCKED_UNIQUES_FILES: readonly UnlockedUniquesFile[] = [
  { resource: 'unique-weapons', fileName: 'unique_weapons.csv', itemType: UNLOCKED_WEAPON_TYPE },
  { resource: 'unique-lpcs', fileName: 'unique_lpcs.csv', itemType: UNLOCKED_LPC_TYPE },
];

export function parseUnlockedUniquesCsv(text: string, file: UnlockedUniquesFile): UnlockedUniquesModel {
  const table = parseCsvTable(text);
  return {
    file,
    table,
    rows: table.rows.map((cells) => {
      const linesText = csvCell(table, cells, 'lines');
      return { cells, id: csvCell(table, cells, 'id').trim(), lines: parseImplicitReferences(linesText), separator: referenceSeparator(linesText) };
    }),
  };
}

export function serializeUnlockedUniquesCsv(model: UnlockedUniquesModel): string {
  return serializeCsvTable(csvTableFromRows(model.table, model.rows, (row) => ({ lines: formatImplicitReferences(row.lines, row.separator) })));
}

export function unlockedUniqueReferences(models: readonly UnlockedUniquesModel[]): UnlockedUniqueReference[] {
  return models.flatMap(({ file, rows }) =>
    rows.flatMap((row) =>
      row.lines.filter((line) => line.inlineText === undefined).map((reference) => ({ uniqueId: row.id, itemType: file.itemType, reference })),
    ),
  );
}

export function renameUnlockedUniqueModifier(models: readonly UnlockedUniquesModel[], fromId: string, toId: string): number {
  const matching = unlockedUniqueReferences(models).filter(({ reference }) => reference.modifierId === fromId);
  for (const { reference } of matching) {
    reference.modifierId = toId;
  }
  return matching.length;
}

export function unlockedUniqueIssues(models: readonly UnlockedUniquesModel[], catalogue: Map<string, ItemModifier>): string[] {
  return unlockedUniqueReferences(models).flatMap(({ uniqueId, reference }) => {
    const modifier = catalogue.get(reference.modifierId);
    if (!modifier) {
      return [`${uniqueId} lists ${reference.modifierId}, which is not a modifier`];
    }
    return modifier.slot === 'unique' ? [] : [`${uniqueId} lists ${modifier.id} as a unique, but it is a ${modifier.slot}`];
  });
}
