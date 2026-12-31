import type { ReferenceKind, ModifierReference } from './modifierReferences.ts';
import type { ItemModifier, ModifierSlot } from './modifiers.ts';

export type RollSource = 'base' | 'prototype' | 'biome' | 'engram' | 'corruption';

export const REFERENCE_KIND_LABELS: Record<ReferenceKind, string> = {
  item: 'Items',
  implicit: 'Implicit of',
  doctrine: 'Doctrine archives',
  prototype: 'Prototype implicits',
  biome: 'Biome drops',
  engram: 'Engrams',
  corruption: 'Corruption pools',
  reward: 'Chart prefix rewards',
  alias: 'Older ids in saves',
};

const REFERENCE_KINDS = Object.keys(REFERENCE_KIND_LABELS) as ReferenceKind[];

const ROLL_SOURCES: Partial<Record<ReferenceKind, RollSource>> = {
  item: 'base',
  implicit: 'base',
  doctrine: 'base',
  prototype: 'prototype',
  biome: 'biome',
  engram: 'engram',
  corruption: 'corruption',
};

export interface ModifierUsage {
  ownersByKind: Partial<Record<ReferenceKind, string[]>>;
  commonlyNamedItems: string[];
}

function addOnce(values: string[], value: string): void {
  if (!values.includes(value)) {
    values.push(value);
  }
}

export function modifierUsage(references: readonly ModifierReference[]): Map<string, ModifierUsage> {
  const usageById = new Map<string, ModifierUsage>();
  for (const reference of references) {
    const usage = usageById.get(reference.modifierId) ?? { ownersByKind: {}, commonlyNamedItems: [] };
    usageById.set(reference.modifierId, usage);
    const owners = (usage.ownersByKind[reference.kind] ??= []);
    addOnce(owners, reference.owner);
    if (reference.givesCommonName) {
      addOnce(usage.commonlyNamedItems, reference.owner);
    }
  }
  return usageById;
}

export function usageGroups(usage: ModifierUsage | undefined): { kind: ReferenceKind; owners: string[] }[] {
  return REFERENCE_KINDS.flatMap((kind) => {
    const owners = usage?.ownersByKind[kind];
    return owners ? [{ kind, owners }] : [];
  });
}

export function isReferenced(usage: ModifierUsage | undefined): boolean {
  return usageGroups(usage).length > 0;
}

export function isRolled(usage: ModifierUsage | undefined): boolean {
  return usageGroups(usage).some(({ kind }) => ROLL_SOURCES[kind] !== undefined);
}

export function usageRollSource(usage: ModifierUsage | undefined): RollSource {
  return usageGroups(usage).flatMap(({ kind }) => ROLL_SOURCES[kind] ?? [])[0] ?? 'base';
}

export function usedByText(usage: ModifierUsage | undefined): string {
  return usageGroups(usage)
    .flatMap(({ owners }) => owners)
    .join(', ');
}

export function renameModifierReferences(references: readonly ModifierReference[], fromId: string, toId: string): number {
  const matching = references.filter((reference) => reference.modifierId === fromId);
  matching.forEach((reference) => reference.rename(toId));
  return matching.length;
}

export function referencingFileNames(references: readonly ModifierReference[], modifierId: string): string[] {
  return [...new Set(references.filter((reference) => reference.modifierId === modifierId).map((reference) => reference.fileName))];
}

function withArticle(slot: string): string {
  return `${slot === 'implicit' ? 'an' : 'a'} ${slot}`;
}

export function referenceIssues(
  references: readonly ModifierReference[],
  catalogue: Map<string, ItemModifier>,
  otherFiles: ReadonlyMap<string, string> = new Map(),
): string[] {
  return references.flatMap(({ listing, modifierId, slots, itemType }) => {
    const modifier = catalogue.get(modifierId);
    if (!modifier) {
      return otherFiles.has(modifierId) ? [] : [`${listing} ${modifierId}, which is not a modifier`];
    }
    if (!slots.includes(modifier.slot as ModifierSlot)) {
      return [`${listing} ${modifierId} as ${withArticle(slots.join(' or '))}, but it is ${withArticle(modifier.slot)}`];
    }
    return itemType === undefined || modifier.itemTypes.includes(itemType) ? [] : [`${listing} ${modifierId}, which does not list ${itemType} in its item types`];
  });
}
