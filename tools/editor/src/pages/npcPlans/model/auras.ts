import { compareText } from '../../../shared/arrays.ts';
import { csvCell, parseCsvTable } from '../../../shared/csv.ts';
import { parsePool } from '../../items/model/definitions.ts';
import { modifierById, parseModifiersCsv, type ModifierLine } from '../../items/model/modifiers.ts';
import { humanise } from './planNames.ts';
import { parseWeights, type Buildaround, type ElitePlan, type WeightedEntry } from './plans.ts';

const UNIQUE_PREFIX = 'unique_';
const NEW_AURA_WEIGHT = '1';
const AURA_EFFECT = /^AURA_(?!EFFECT_|AREA_OF_EFFECT_)/;

export interface AuraOption {
  id: string;
  name: string;
  tooltipLines: string[];
}

export function auraEntries(auras: string): WeightedEntry[] {
  return [...new Map(parseWeights(auras).map((entry) => [entry.id, entry])).values()];
}

function aurasText(entries: readonly WeightedEntry[]): string {
  return entries.map((entry) => `${entry.id}:${entry.weight || NEW_AURA_WEIGHT}`).join('; ');
}

export function aurasWithIds(auras: string, ids: readonly string[], removedWeights: Readonly<Record<string, string>>): string {
  const weightById = new Map(auraEntries(auras).map((entry) => [entry.id, entry.weight]));
  return aurasText(ids.map((id) => ({ id, weight: weightById.get(id) ?? removedWeights[id] ?? NEW_AURA_WEIGHT })));
}

export function aurasWithWeight(auras: string, auraId: string, weight: string): string {
  return aurasText(auraEntries(auras).map((entry) => (entry.id === auraId ? { ...entry, weight } : entry)));
}

export function auraName(auraId: string): string {
  return humanise(auraId.startsWith(UNIQUE_PREFIX) ? auraId.slice(UNIQUE_PREFIX.length) : auraId);
}

export function auraItemIds(hullItemLines: ReadonlyMap<string, readonly ModifierLine[]>): string[] {
  return [...hullItemLines].filter(([, lines]) => lines.length > 0 && lines.every((line) => AURA_EFFECT.test(line.effect))).map(([hullItemId]) => hullItemId);
}

export function offeredAuraIds(knownAuraIds: Iterable<string>, elitePlans: Iterable<ElitePlan>, buildarounds: Iterable<Buildaround>): string[] {
  const usedAuraIds = [...elitePlans, ...buildarounds].flatMap((row) => auraEntries(row.auras).map((entry) => entry.id));
  return [...new Set([...knownAuraIds, ...usedAuraIds])].sort(compareText);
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
