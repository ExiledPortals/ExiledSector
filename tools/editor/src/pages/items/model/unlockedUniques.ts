import { parseReferenceRows, serializeReferenceRows, type ReferenceRowColumns, type ReferenceRowsModel } from './referenceRows.ts';
import { UNLOCKED_LPC_TYPE, UNLOCKED_WEAPON_TYPE, type ItemModifier } from './modifiers.ts';

export interface UnlockedUniquesFile {
  resource: string;
  fileName: string;
  itemType: string;
}

export interface UnlockedUniquesModel extends ReferenceRowsModel {
  file: UnlockedUniquesFile;
}

export const UNLOCKED_UNIQUES_FILES: readonly UnlockedUniquesFile[] = [
  { resource: 'unique-weapons', fileName: 'unique_weapons.csv', itemType: UNLOCKED_WEAPON_TYPE },
  { resource: 'unique-lpcs', fileName: 'unique_lpcs.csv', itemType: UNLOCKED_LPC_TYPE },
];

const UNIQUE_COLUMNS: ReferenceRowColumns = { idColumn: 'id', referencesColumn: 'lines' };

export function parseUnlockedUniquesCsv(text: string, file: UnlockedUniquesFile): UnlockedUniquesModel {
  return { file, ...parseReferenceRows(text, UNIQUE_COLUMNS) };
}

export function serializeUnlockedUniquesCsv(model: UnlockedUniquesModel): string {
  return serializeReferenceRows(model, UNIQUE_COLUMNS);
}

export function repeatedUniqueLineIssues(models: readonly UnlockedUniquesModel[], catalogue: Map<string, ItemModifier>): string[] {
  const issues: string[] = [];
  for (const unique of models.flatMap((model) => model.rows)) {
    const listed: ItemModifier[] = [];
    for (const modifier of unique.references.flatMap((reference) => catalogue.get(reference.modifierId) ?? [])) {
      for (const earlier of listed) {
        if (earlier.id === modifier.id) {
          issues.push(`${unique.id} lists ${modifier.id} more than once`);
        } else if (earlier.lines.length === 1 && modifier.lines.length === 1 && earlier.lines[0].effect === modifier.lines[0].effect) {
          issues.push(`${unique.id} lists ${modifier.lines[0].effect} twice, as ${earlier.id} and ${modifier.id}`);
        }
      }
      listed.push(modifier);
    }
  }
  return issues;
}
