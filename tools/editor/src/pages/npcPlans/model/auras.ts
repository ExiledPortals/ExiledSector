import { compareText } from '../../../shared/arrays.ts';
import { csvCell, parseCsvTable } from '../../../shared/csv.ts';
import { parsePool } from '../../items/model/definitions.ts';
import { modifierById, parseModifiersCsv, type ModifierLine } from '../../items/model/modifiers.ts';
import { humanise } from './planNames.ts';
import { parseWeights, type Buildaround, type ElitePlan } from './plans.ts';

export const MAX_AURAS = 3;
const UNIQUE_PREFIX = 'unique_';
const NEW_AURA_WEIGHT = '1';

export interface AuraOption {
  id: string;
  name: string;
  tooltipLines: string[];
}

export function auraIds(auras: string): string[] {
  return parseWeights(auras).map((entry) => entry.id);
}

export function aurasWithIds(auras: string, ids: readonly string[]): string {
  const weightById = new Map(parseWeights(auras).map((entry) => [entry.id, entry.weight]));
  return ids.map((id) => `${id}:${weightById.get(id) || NEW_AURA_WEIGHT}`).join('; ');
}

export function auraName(auraId: string): string {
  return humanise(auraId.startsWith(UNIQUE_PREFIX) ? auraId.slice(UNIQUE_PREFIX.length) : auraId);
}

export function knownAuraIds(elitePlans: Iterable<ElitePlan>, buildarounds: Iterable<Buildaround>): string[] {
  const auraLists = [...elitePlans, ...buildarounds].map((row) => row.auras);
  return [...new Set(auraLists.flatMap(auraIds))].sort(compareText);
}

export function hullItemLinesOf(hullItemsText: string, modifiersText: string): Map<string, ModifierLine[]> {
  const modifiers = modifierById(parseModifiersCsv(modifiersText).modifiers);
  const table = parseCsvTable(hullItemsText);
  return new Map(
    table.rows.map((cells) => [
      csvCell(table, cells, 'id').trim(),
      parsePool(csvCell(table, cells, 'lines')).flatMap((entry) => modifiers.get(entry.modifierId)?.lines ?? []),
    ]),
  );
}
