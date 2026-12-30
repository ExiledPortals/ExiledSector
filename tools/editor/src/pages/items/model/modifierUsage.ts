import { HULL_ITEM_TYPE, isTrueText, poolEntries, referenceGroups, type ItemDefinition } from './definitions.ts';
import { DOCTRINE_TYPE, doctrineModifierReferences, doctrineReferenceIssues, renameDoctrineModifier, type DoctrineArchive } from './doctrines.ts';
import { biomeDropText, dropSourceIssues, NO_DROP_SOURCES, prototypeReferences, prototypeText, renameDropSourceModifier, type DropSourcesModel } from './dropSources.ts';
import { corruptionPoolReferences, type CorruptionPoolModel, type ImplicitRow } from './implicits.ts';
import type { ItemModifier, ModifierUsage } from './modifiers.ts';
import { renameUnlockedUniqueModifier, unlockedUniqueIssues, unlockedUniqueReferences, type UnlockedUniquesModel } from './unlockedUniques.ts';

export type RollSource = 'base' | 'prototype' | 'biome' | 'corruption';

function addOnce(values: string[], value: string): void {
  if (!values.includes(value)) {
    values.push(value);
  }
}

export function modifierUsage(
  definitions: ItemDefinition[],
  implicitRows: ImplicitRow[],
  implicitItemType: string = HULL_ITEM_TYPE,
  doctrineArchives: readonly DoctrineArchive[] = [],
  corruptionPools: readonly CorruptionPoolModel[] = [],
  dropSources: DropSourcesModel = NO_DROP_SOURCES,
  unlockedUniques: readonly UnlockedUniquesModel[] = [],
): Map<string, ModifierUsage> {
  const usage = new Map<string, ModifierUsage>();
  const usageOf = (modifierId: string) => {
    let entry = usage.get(modifierId);
    if (!entry) {
      entry = { items: [], nonUniqueItems: [], itemTypes: [], implicitSections: [] };
      usage.set(modifierId, entry);
    }
    return entry;
  };
  for (const definition of definitions) {
    for (const group of referenceGroups(definition)) {
      for (const entry of poolEntries(definition, group.key)) {
        if (entry.inlineText !== undefined) {
          continue;
        }
        const entryUsage = usageOf(entry.modifierId);
        entryUsage.items.push(definition.id);
        addOnce(entryUsage.itemTypes, group.itemType);
        if (!isTrueText(definition.unique)) {
          entryUsage.nonUniqueItems.push(definition.id);
        }
      }
    }
  }
  for (const row of implicitRows) {
    for (const reference of row.implicits) {
      if (reference.inlineText === undefined) {
        const referenceUsage = usageOf(reference.modifierId);
        referenceUsage.implicitSections.push(row.section);
        addOnce(referenceUsage.itemTypes, implicitItemType);
      }
    }
  }
  for (const archive of doctrineArchives) {
    for (const reference of doctrineModifierReferences(archive)) {
      const referenceUsage = usageOf(reference.modifierId);
      referenceUsage.doctrineArchives = referenceUsage.doctrineArchives ?? [];
      addOnce(referenceUsage.doctrineArchives, archive.id);
      addOnce(referenceUsage.itemTypes, DOCTRINE_TYPE);
    }
  }
  for (const { pool, entries } of corruptionPools) {
    for (const implicit of entries.flatMap(corruptionPoolReferences)) {
      if (implicit.inlineText === undefined) {
        const referenceUsage = usageOf(implicit.modifierId);
        referenceUsage.corruptionPools = referenceUsage.corruptionPools ?? [];
        addOnce(referenceUsage.corruptionPools, pool.label);
        addOnce(referenceUsage.itemTypes, pool.itemType);
      }
    }
  }
  for (const row of dropSources.biomeModifiers) {
    const referenceUsage = usageOf(row.modifierId);
    referenceUsage.biomeDrops = referenceUsage.biomeDrops ?? [];
    addOnce(referenceUsage.biomeDrops, biomeDropText(row));
    addOnce(referenceUsage.itemTypes, HULL_ITEM_TYPE);
  }
  for (const { row, reference } of prototypeReferences(dropSources)) {
    const referenceUsage = usageOf(reference.modifierId);
    referenceUsage.prototypes = referenceUsage.prototypes ?? [];
    addOnce(referenceUsage.prototypes, prototypeText(row));
    addOnce(referenceUsage.itemTypes, HULL_ITEM_TYPE);
  }
  for (const { uniqueId, itemType, reference } of unlockedUniqueReferences(unlockedUniques)) {
    const referenceUsage = usageOf(reference.modifierId);
    addOnce(referenceUsage.items, uniqueId);
    addOnce(referenceUsage.itemTypes, itemType);
  }
  return usage;
}

export function isUsed(usage: ModifierUsage | undefined): boolean {
  return Boolean(
    usage &&
      (usage.items.length > 0 ||
        usage.implicitSections.length > 0 ||
        (usage.doctrineArchives?.length ?? 0) > 0 ||
        (usage.corruptionPools?.length ?? 0) > 0 ||
        (usage.biomeDrops?.length ?? 0) > 0 ||
        (usage.prototypes?.length ?? 0) > 0),
  );
}

export function usageRollSource(usage: ModifierUsage | undefined): RollSource {
  if (!usage || usage.items.length > 0 || usage.implicitSections.length > 0 || (usage.doctrineArchives?.length ?? 0) > 0) {
    return 'base';
  }
  if ((usage.prototypes?.length ?? 0) > 0) {
    return 'prototype';
  }
  if ((usage.biomeDrops?.length ?? 0) > 0) {
    return 'biome';
  }
  return (usage.corruptionPools?.length ?? 0) > 0 ? 'corruption' : 'base';
}

export function usedByText(usage: ModifierUsage | undefined): string {
  return [
    ...(usage?.items ?? []),
    ...(usage?.implicitSections ?? []),
    ...(usage?.doctrineArchives ?? []),
    ...(usage?.corruptionPools ?? []),
    ...(usage?.biomeDrops ?? []),
    ...(usage?.prototypes ?? []),
  ].join(', ');
}

export function renameModifierReferences(
  definitions: ItemDefinition[],
  implicitRows: ImplicitRow[],
  fromId: string,
  toId: string,
  doctrineArchives: DoctrineArchive[] = [],
  corruptionPools: CorruptionPoolModel[] = [],
  dropSources: DropSourcesModel = NO_DROP_SOURCES,
  unlockedUniques: readonly UnlockedUniquesModel[] = [],
): number {
  let renamed =
    renameDoctrineModifier(doctrineArchives, fromId, toId) +
    renameDropSourceModifier(dropSources, fromId, toId) +
    renameUnlockedUniqueModifier(unlockedUniques, fromId, toId);
  for (const implicit of corruptionPools.flatMap((pool) => pool.entries).flatMap(corruptionPoolReferences)) {
    if (implicit.inlineText === undefined && implicit.modifierId === fromId) {
      implicit.modifierId = toId;
      renamed++;
    }
  }
  for (const definition of definitions) {
    for (const group of referenceGroups(definition)) {
      for (const entry of poolEntries(definition, group.key)) {
        if (entry.inlineText === undefined && entry.modifierId === fromId) {
          entry.modifierId = toId;
          renamed++;
        }
      }
    }
  }
  for (const row of implicitRows) {
    for (const reference of row.implicits) {
      if (reference.inlineText === undefined && reference.modifierId === fromId) {
        reference.modifierId = toId;
        renamed++;
      }
    }
  }
  return renamed;
}

export function referenceIssues(
  definitions: ItemDefinition[],
  implicitRows: ImplicitRow[],
  catalogue: Map<string, ItemModifier>,
  doctrineArchives: readonly DoctrineArchive[] = [],
  corruptionPools: readonly CorruptionPoolModel[] = [],
  dropSources: DropSourcesModel = NO_DROP_SOURCES,
  unlockedUniques: readonly UnlockedUniquesModel[] = [],
): string[] {
  const issues: string[] = [
    ...doctrineReferenceIssues(doctrineArchives, catalogue),
    ...dropSourceIssues(dropSources, catalogue),
    ...unlockedUniqueIssues(unlockedUniques, catalogue),
  ];
  for (const definition of definitions) {
    for (const group of referenceGroups(definition)) {
      for (const entry of poolEntries(definition, group.key)) {
        if (entry.inlineText !== undefined) {
          continue;
        }
        const modifier = catalogue.get(entry.modifierId);
        if (!modifier) {
          issues.push(`${definition.id} lists ${entry.modifierId}, which is not a modifier`);
        } else if (modifier.slot !== group.singular) {
          issues.push(`${definition.id} lists ${modifier.id} as a ${group.singular}, but it is a ${modifier.slot}`);
        }
      }
    }
  }
  for (const row of implicitRows) {
    for (const reference of row.implicits) {
      if (reference.inlineText !== undefined) {
        continue;
      }
      const modifier = catalogue.get(reference.modifierId);
      if (!modifier) {
        issues.push(`${row.section} implicits list ${reference.modifierId}, which is not a modifier`);
      } else if (modifier.slot !== 'implicit') {
        issues.push(`${row.section} implicits list ${modifier.id}, but it is a ${modifier.slot}`);
      }
    }
  }
  for (const { pool, entries } of corruptionPools) {
    for (const implicit of entries.flatMap(corruptionPoolReferences)) {
      if (implicit.inlineText !== undefined) {
        continue;
      }
      const modifier = catalogue.get(implicit.modifierId);
      if (!modifier) {
        issues.push(`${pool.label} lists ${implicit.modifierId}, which is not a modifier`);
      } else if (modifier.slot !== 'implicit') {
        issues.push(`${pool.label} lists ${modifier.id}, but it is a ${modifier.slot}`);
      }
    }
  }
  return issues;
}
