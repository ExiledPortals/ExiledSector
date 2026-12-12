import { csvCell, csvTableFromRows, parseCsvTable, serializeCsvTable, trimmedCsvCells, type CsvTable } from '../../../shared/csv.ts';
import { parseImplicitReferences, type ImplicitReference } from './implicits.ts';
import { MODIFIER_REFERENCE_MARK, type ItemModifier } from './modifiers.ts';

export const BIOME_MODIFIERS_RESOURCE = 'biome-modifiers';
export const PROTOTYPE_IMPLICITS_RESOURCE = 'prototype-implicits';
export const BIOME_MODIFIERS_FILE_NAME = 'biome_modifiers.csv';
export const PROTOTYPE_IMPLICITS_FILE_NAME = 'prototype_implicits.csv';
const COMPACT_SEPARATOR = ';';
const SPACED_SEPARATOR = '; ';

export interface BiomeModifierRow {
  cells: string[];
  modifierId: string;
  biome: string;
  section: string;
}

export interface PrototypeImplicitsRow {
  cells: string[];
  base: string;
  implicits: ImplicitReference[];
  separator: string;
}

export interface DropSourcesModel {
  biomeTable: CsvTable;
  biomeModifiers: BiomeModifierRow[];
  prototypeTable: CsvTable;
  prototypeImplicits: PrototypeImplicitsRow[];
}

export const NO_DROP_SOURCES: DropSourcesModel = {
  biomeTable: { header: [], rows: [], lineEnding: '\n' },
  biomeModifiers: [],
  prototypeTable: { header: [], rows: [], lineEnding: '\n' },
  prototypeImplicits: [],
};

export function parseDropSources(biomeText: string, prototypeText: string): DropSourcesModel {
  const biomeTable = parseCsvTable(biomeText);
  const prototypeTable = parseCsvTable(prototypeText);
  return {
    biomeTable,
    biomeModifiers: biomeTable.rows.map((cells) => {
      const columns = trimmedCsvCells(biomeTable, cells, ['modifier', 'biome', 'item']);
      return { cells, modifierId: columns.modifier, biome: columns.biome, section: columns.item };
    }),
    prototypeTable,
    prototypeImplicits: prototypeTable.rows.map((cells) => {
      const implicitsText = csvCell(prototypeTable, cells, 'implicits');
      return {
        cells,
        base: csvCell(prototypeTable, cells, 'base').trim(),
        implicits: parseImplicitReferences(implicitsText),
        separator: implicitsText.includes(SPACED_SEPARATOR) || !implicitsText.includes(COMPACT_SEPARATOR) ? SPACED_SEPARATOR : COMPACT_SEPARATOR,
      };
    }),
  };
}

export function serializeBiomeModifiersCsv(model: DropSourcesModel): string {
  return serializeCsvTable(csvTableFromRows(model.biomeTable, model.biomeModifiers, (row) => ({ modifier: row.modifierId })));
}

export function serializePrototypeImplicitsCsv(model: DropSourcesModel): string {
  return serializeCsvTable(
    csvTableFromRows(model.prototypeTable, model.prototypeImplicits, (row) => ({
      implicits: row.implicits.map((reference) => reference.inlineText ?? MODIFIER_REFERENCE_MARK + reference.modifierId).join(row.separator),
    })),
  );
}

export function biomeDropText(row: BiomeModifierRow): string {
  return `${row.biome} ${row.section} drops`;
}

export function prototypeText(row: PrototypeImplicitsRow): string {
  return `${row.base} prototype`;
}

export function prototypeReferences(model: DropSourcesModel): { row: PrototypeImplicitsRow; reference: ImplicitReference }[] {
  return model.prototypeImplicits.flatMap((row) => row.implicits.filter((reference) => reference.inlineText === undefined).map((reference) => ({ row, reference })));
}

export function renameDropSourceModifier(model: DropSourcesModel, fromId: string, toId: string): number {
  let renamed = 0;
  for (const row of model.biomeModifiers.filter((biomeRow) => biomeRow.modifierId === fromId)) {
    row.modifierId = toId;
    renamed++;
  }
  for (const { reference } of prototypeReferences(model).filter((entry) => entry.reference.modifierId === fromId)) {
    reference.modifierId = toId;
    renamed++;
  }
  return renamed;
}

export function dropSourceIssues(model: DropSourcesModel, catalogue: Map<string, ItemModifier>): string[] {
  const issues: string[] = [];
  for (const row of model.biomeModifiers) {
    const modifier = catalogue.get(row.modifierId);
    if (!modifier) {
      issues.push(`${BIOME_MODIFIERS_FILE_NAME} lists ${row.modifierId}, which is not a modifier`);
    } else if (modifier.slot !== 'prefix' && modifier.slot !== 'suffix') {
      issues.push(`${BIOME_MODIFIERS_FILE_NAME} lists ${modifier.id}, but biome drops need a prefix or suffix`);
    }
  }
  for (const { row, reference } of prototypeReferences(model)) {
    const modifier = catalogue.get(reference.modifierId);
    if (!modifier) {
      issues.push(`The ${row.base} prototype implicits list ${reference.modifierId}, which is not a modifier`);
    } else if (modifier.slot !== 'implicit') {
      issues.push(`The ${row.base} prototype implicits list ${modifier.id}, but it is a ${modifier.slot}`);
    }
  }
  return issues;
}
