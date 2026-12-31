import { csvTableFromRows, parseCsvTable, serializeCsvTable, trimmedCsvCells, type CsvTable } from '../../../shared/csv.ts';
import type { ImplicitReference } from './implicits.ts';
import { parseReferenceRows, serializeReferenceRows, type ReferenceRow, type ReferenceRowColumns, type ReferenceRowsModel } from './referenceRows.ts';

export const BIOME_MODIFIERS_RESOURCE = 'biome-modifiers';
export const PROTOTYPE_IMPLICITS_RESOURCE = 'prototype-implicits';
export const BIOME_MODIFIERS_FILE_NAME = 'biome_modifiers.csv';
export const PROTOTYPE_IMPLICITS_FILE_NAME = 'prototype_implicits.csv';
const PROTOTYPE_COLUMNS: ReferenceRowColumns = { idColumn: 'base', referencesColumn: 'implicits' };

export interface BiomeModifierRow {
  cells: string[];
  modifierId: string;
  biome: string;
  section: string;
}

export interface DropSourcesModel {
  biomeTable: CsvTable;
  biomeModifiers: BiomeModifierRow[];
  prototypeImplicits: ReferenceRowsModel;
}

export function parseDropSources(biomeText: string, prototypeText: string): DropSourcesModel {
  const biomeTable = parseCsvTable(biomeText);
  return {
    biomeTable,
    biomeModifiers: biomeTable.rows.map((cells) => {
      const columns = trimmedCsvCells(biomeTable, cells, ['modifier', 'biome', 'item']);
      return { cells, modifierId: columns.modifier, biome: columns.biome, section: columns.item };
    }),
    prototypeImplicits: parseReferenceRows(prototypeText, PROTOTYPE_COLUMNS),
  };
}

export function serializeBiomeModifiersCsv(model: DropSourcesModel): string {
  return serializeCsvTable(csvTableFromRows(model.biomeTable, model.biomeModifiers, (row) => ({ modifier: row.modifierId })));
}

export function serializePrototypeImplicitsCsv(model: DropSourcesModel): string {
  return serializeReferenceRows(model.prototypeImplicits, PROTOTYPE_COLUMNS);
}

export function biomeDropText(row: BiomeModifierRow): string {
  return `${row.biome} ${row.section} drops`;
}

export function prototypeText(row: ReferenceRow): string {
  return `${row.id} prototype`;
}

export function prototypeReferences(model: DropSourcesModel): { row: ReferenceRow; reference: ImplicitReference }[] {
  return model.prototypeImplicits.rows.flatMap((row) => row.references.filter((reference) => reference.inlineText === undefined).map((reference) => ({ row, reference })));
}
