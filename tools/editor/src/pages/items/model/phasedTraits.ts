import { parseCsvRecords, parseCsvTable, serializeCsvRecords, splitList, trimmedCsvCells, type CsvColumn, type CsvTable } from '../../../shared/csv.ts';

export const PHASED_TRAITS_RESOURCE = 'phased-planet-traits';
export const PHASED_TRAITS_FILE_NAME = 'phased_planet_traits.csv';
const WEIGHT_SEPARATOR = ':';

export interface PhasedTrait {
  cells: string[];
  id: string;
  condition: string;
  weight: string;
  regions: string;
  anomalies: string;
  guaranteedRegions: string;
  guaranteedAnomalies: string;
  excludes: string;
  notes: string;
  loadedId?: string;
}

export interface PhasedTraitsModel {
  table: CsvTable;
  traits: PhasedTrait[];
}

const PHASED_TRAIT_COLUMNS: readonly CsvColumn<PhasedTrait>[] = [
  { column: 'id', field: 'id' },
  { column: 'condition', field: 'condition' },
  { column: 'weight', field: 'weight' },
  { column: 'regions', field: 'regions' },
  { column: 'anomalies', field: 'anomalies' },
  { column: 'guaranteed_regions', field: 'guaranteedRegions' },
  { column: 'guaranteed_anomalies', field: 'guaranteedAnomalies' },
  { column: 'excludes', field: 'excludes' },
  { column: 'notes', field: 'notes' },
];

export function parsePhasedTraitsCsv(text: string): PhasedTraitsModel {
  const { table, records } = parseCsvRecords(text, PHASED_TRAIT_COLUMNS);
  return { table, traits: records };
}

export function serializePhasedTraitsCsv(model: PhasedTraitsModel): string {
  return serializeCsvRecords(model.table, model.traits, PHASED_TRAIT_COLUMNS);
}

function weightIssues(trait: PhasedTrait, column: 'regions' | 'anomalies', text: string): string[] {
  const issues: string[] = [];
  for (const entry of splitList(text)) {
    const separator = entry.indexOf(WEIGHT_SEPARATOR);
    const id = separator < 0 ? entry : entry.slice(0, separator).trim();
    const multiplier = separator < 0 ? 1 : Number(entry.slice(separator + 1).trim());
    if (id === '' || !Number.isFinite(multiplier) || multiplier < 0) {
      issues.push(`${trait.id}: ${column} entry "${entry}" should be id:multiplier with a multiplier of 0 or more`);
    }
  }
  return issues;
}

function guaranteeIssues(trait: PhasedTrait, column: 'guaranteed_regions' | 'guaranteed_anomalies', text: string): string[] {
  return splitList(text)
    .filter((entry) => entry.includes(WEIGHT_SEPARATOR))
    .map((entry) => `${trait.id}: ${column} entry "${entry}" should be a plain id without a multiplier`);
}

export function validatePhasedTraits(traits: readonly PhasedTrait[], conditionIds: ReadonlySet<string>): string[] {
  const issues: string[] = [];
  const ids = new Set(traits.map((trait) => trait.id));
  const seen = new Set<string>();
  for (const trait of traits) {
    if (trait.id === '') {
      issues.push('a phased planet trait has no id');
      continue;
    }
    if (seen.has(trait.id)) {
      issues.push(`${trait.id}: the id is used twice`);
    }
    seen.add(trait.id);
    if (!conditionIds.has(trait.condition)) {
      issues.push(`${trait.id}: condition "${trait.condition}" is not in market_conditions.csv`);
    }
    const weight = trait.weight === '' ? 1 : Number(trait.weight);
    if (!Number.isFinite(weight) || weight < 0) {
      issues.push(`${trait.id}: weight "${trait.weight}" should be a number of 0 or more`);
    }
    issues.push(...weightIssues(trait, 'regions', trait.regions), ...weightIssues(trait, 'anomalies', trait.anomalies));
    issues.push(...guaranteeIssues(trait, 'guaranteed_regions', trait.guaranteedRegions),
      ...guaranteeIssues(trait, 'guaranteed_anomalies', trait.guaranteedAnomalies));
    for (const excluded of splitList(trait.excludes)) {
      if (!ids.has(excluded)) {
        issues.push(`${trait.id}: excludes "${excluded}", which is not a trait`);
      }
    }
  }
  return issues;
}

export function marketConditionIds(marketConditionsText: string): Set<string> {
  const table = parseCsvTable(marketConditionsText);
  return new Set(table.rows.map((cells) => trimmedCsvCells(table, cells, ['id'] as const).id).filter((id) => id !== ''));
}
