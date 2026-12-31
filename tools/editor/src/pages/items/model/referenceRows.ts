import { csvCell, csvTableFromRows, parseCsvTable, serializeCsvTable, type CsvTable } from '../../../shared/csv.ts';
import { formatImplicitReferences, parseImplicitReferences, referenceSeparator, type ImplicitReference } from './implicits.ts';

export interface ReferenceRow {
  cells: string[];
  id: string;
  references: ImplicitReference[];
  separator: string;
}

export interface ReferenceRowsModel {
  table: CsvTable;
  rows: ReferenceRow[];
}

export interface ReferenceRowColumns {
  idColumn: string;
  referencesColumn: string;
}

export function parseReferenceRows(text: string, { idColumn, referencesColumn }: ReferenceRowColumns): ReferenceRowsModel {
  const table = parseCsvTable(text);
  return {
    table,
    rows: table.rows.map((cells) => {
      const referencesText = csvCell(table, cells, referencesColumn);
      return { cells, id: csvCell(table, cells, idColumn).trim(), references: parseImplicitReferences(referencesText), separator: referenceSeparator(referencesText) };
    }),
  };
}

export function serializeReferenceRows(model: ReferenceRowsModel, { referencesColumn }: ReferenceRowColumns): string {
  return serializeCsvTable(csvTableFromRows(model.table, model.rows, (row) => ({ [referencesColumn]: formatImplicitReferences(row.references, row.separator) })));
}
