import { csvCell, parseCsvTable, serializeCsvTable, type CsvTable } from '../../../shared/csv.ts';
import type { ReferenceKind } from './modifierReferences.ts';
import { MODIFIER_SLOTS, STAR_CHART_TYPE, UNLOCKED_LPC_TYPE, UNLOCKED_WEAPON_TYPE, type ModifierSlot } from './modifiers.ts';

export interface ModifierColumnsFile {
  resource: string;
  fileName: string;
  kind: ReferenceKind;
  slots: readonly ModifierSlot[];
  columns: readonly { column: string; itemType?: string }[];
  ownerOf: (cellText: (column: string) => string) => string;
}

export interface ModifierColumnsModel {
  file: ModifierColumnsFile;
  table: CsvTable;
}

export const ENGRAMS_FILE: ModifierColumnsFile = {
  resource: 'engrams',
  fileName: 'engrams.csv',
  kind: 'engram',
  slots: ['prefix', 'suffix'],
  columns: ['hull_item', UNLOCKED_WEAPON_TYPE, UNLOCKED_LPC_TYPE].map((itemType) => ({ column: itemType, itemType })),
  ownerOf: (cellText) => cellText('name') || cellText('id'),
};

const PREFIX_REWARDS_FILE_NAME = 'star_chart_prefix_rewards.csv';
export const PREFIX_REWARDS_FILE: ModifierColumnsFile = {
  resource: 'star-chart-prefix-rewards',
  fileName: PREFIX_REWARDS_FILE_NAME,
  kind: 'reward',
  slots: ['prefix'],
  columns: [{ column: 'id', itemType: STAR_CHART_TYPE }],
  ownerOf: () => PREFIX_REWARDS_FILE_NAME,
};

const ID_ALIASES_FILE_NAME = 'modifier_id_aliases.csv';
export const ID_ALIASES_FILE: ModifierColumnsFile = {
  resource: 'modifier-id-aliases',
  fileName: ID_ALIASES_FILE_NAME,
  kind: 'alias',
  slots: MODIFIER_SLOTS,
  columns: [{ column: 'id' }],
  ownerOf: (cellText) => `Older id ${cellText('alias')} in ${ID_ALIASES_FILE_NAME}`,
};

export const MODIFIER_COLUMNS_FILES: readonly ModifierColumnsFile[] = [ENGRAMS_FILE, PREFIX_REWARDS_FILE, ID_ALIASES_FILE];

export interface SeparateModifiersFile {
  resource: string;
  fileName: string;
}

export const SEPARATE_MODIFIERS_FILES: readonly SeparateModifiersFile[] = [
  { resource: 'weapon-modifiers', fileName: 'weapon_modifiers.csv' },
  { resource: 'lpc-modifiers', fileName: 'lpc_modifiers.csv' },
];

export function parseModifierColumnsCsv(text: string, file: ModifierColumnsFile): ModifierColumnsModel {
  return { file, table: parseCsvTable(text) };
}

export function serializeModifierColumnsCsv(model: ModifierColumnsModel): string {
  return serializeCsvTable(model.table);
}

export function modifierFileIds(text: string): string[] {
  const table = parseCsvTable(text);
  return table.rows.map((cells) => csvCell(table, cells, 'id').trim()).filter((id) => id !== '');
}
