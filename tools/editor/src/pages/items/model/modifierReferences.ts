import { csvCell, setCsvCell } from '../../../shared/csv.ts';
import { HULL_ITEM_TYPE, isTrueText, poolEntries, referenceGroups, STAR_CHART_KIND, SUBROUTINE_KIND, type ItemDefinition } from './definitions.ts';
import { DOCTRINE_ARCHIVE_FILE_NAME, DOCTRINE_TYPE, doctrineModifierReferences, renameDoctrineModifier, type DoctrineArchive } from './doctrines.ts';
import { BIOME_MODIFIERS_FILE_NAME, biomeDropText, PROTOTYPE_IMPLICITS_FILE_NAME, prototypeText, type DropSourcesModel } from './dropSources.ts';
import { corruptionPoolReferences, type CorruptionPoolModel, type ImplicitReference, type ImplicitRow } from './implicits.ts';
import type { ModifierColumnsModel } from './modifierColumns.ts';
import type { ModifierSlot } from './modifiers.ts';
import type { UnlockedUniquesModel } from './unlockedUniques.ts';

export const SUBROUTINES_FILE_NAME = 'subroutines.csv';
export const HULL_ITEMS_FILE_NAME = 'hull_items.csv';
export const STAR_CHARTS_FILE_NAME = 'star_charts.csv';

export type ReferenceKind = 'item' | 'implicit' | 'doctrine' | 'prototype' | 'biome' | 'engram' | 'corruption' | 'reward' | 'alias';

export interface ModifierReference {
  kind: ReferenceKind;
  owner: string;
  listing: string;
  modifierId: string;
  slots: readonly ModifierSlot[];
  itemType?: string;
  givesCommonName?: boolean;
  fileName: string;
  rename: (modifierId: string) => void;
}

type ReferenceSource = Omit<ModifierReference, 'modifierId' | 'rename'>;

function markedReferences(references: readonly ImplicitReference[], source: ReferenceSource): ModifierReference[] {
  return references
    .filter((reference) => reference.inlineText === undefined)
    .map((reference) => ({ ...source, modifierId: reference.modifierId, rename: (modifierId) => void (reference.modifierId = modifierId) }));
}

function definitionFileName(definition: ItemDefinition): string {
  if (definition.kind === STAR_CHART_KIND) {
    return STAR_CHARTS_FILE_NAME;
  }
  return definition.kind === SUBROUTINE_KIND ? SUBROUTINES_FILE_NAME : HULL_ITEMS_FILE_NAME;
}

export function definitionReferences(definitions: readonly ItemDefinition[]): ModifierReference[] {
  return definitions.flatMap((definition) =>
    referenceGroups(definition).flatMap((group) =>
      markedReferences(poolEntries(definition, group.key), {
        kind: 'item',
        owner: definition.id,
        listing: `${definition.id} lists`,
        slots: [group.singular],
        itemType: group.itemType,
        givesCommonName: !isTrueText(definition.unique),
        fileName: definitionFileName(definition),
      }),
    ),
  );
}

export function implicitRowReferences(rows: readonly ImplicitRow[], itemType: string, fileName: string): ModifierReference[] {
  return rows.flatMap((row) =>
    markedReferences(row.implicits, { kind: 'implicit', owner: row.section, listing: `${row.section} implicits list`, slots: ['implicit'], itemType, fileName }),
  );
}

export function doctrineReferences(archives: DoctrineArchive[]): ModifierReference[] {
  return archives.flatMap((archive) =>
    doctrineModifierReferences(archive).map(
      ({ modifierId }): ModifierReference => ({
        kind: 'doctrine',
        owner: archive.id,
        listing: `${archive.id} in ${DOCTRINE_ARCHIVE_FILE_NAME} lists`,
        modifierId,
        slots: ['prefix'],
        itemType: DOCTRINE_TYPE,
        fileName: DOCTRINE_ARCHIVE_FILE_NAME,
        rename: (newId) => void renameDoctrineModifier([archive], modifierId, newId),
      }),
    ),
  );
}

export function corruptionReferences(pools: readonly CorruptionPoolModel[]): ModifierReference[] {
  return pools.flatMap(({ pool, entries }) =>
    markedReferences(entries.flatMap(corruptionPoolReferences), {
      kind: 'corruption',
      owner: pool.label,
      listing: `${pool.label} lists`,
      slots: ['implicit'],
      itemType: pool.itemType,
      fileName: pool.fileName,
    }),
  );
}

export function dropSourceReferences(dropSources: DropSourcesModel): ModifierReference[] {
  const biomeReferences = dropSources.biomeModifiers.map(
    (row): ModifierReference => ({
      kind: 'biome',
      owner: biomeDropText(row),
      listing: `${BIOME_MODIFIERS_FILE_NAME} lists`,
      modifierId: row.modifierId,
      slots: ['prefix', 'suffix'],
      itemType: HULL_ITEM_TYPE,
      fileName: BIOME_MODIFIERS_FILE_NAME,
      rename: (modifierId) => void (row.modifierId = modifierId),
    }),
  );
  const prototypes = dropSources.prototypeImplicits.rows.flatMap((row) =>
    markedReferences(row.references, {
      kind: 'prototype',
      owner: prototypeText(row),
      listing: `The ${row.id} prototype implicits list`,
      slots: ['implicit'],
      itemType: HULL_ITEM_TYPE,
      fileName: PROTOTYPE_IMPLICITS_FILE_NAME,
    }),
  );
  return [...biomeReferences, ...prototypes];
}

export function unlockedUniqueReferences(models: readonly UnlockedUniquesModel[]): ModifierReference[] {
  return models.flatMap(({ file, rows }) =>
    rows.flatMap((row) =>
      markedReferences(row.references, { kind: 'item', owner: row.id, listing: `${row.id} lists`, slots: ['unique'], itemType: file.itemType, fileName: file.fileName }),
    ),
  );
}

export function columnReferences({ file, table }: ModifierColumnsModel): ModifierReference[] {
  return table.rows.flatMap((cells) => {
    const owner = file.ownerOf((column) => csvCell(table, cells, column).trim());
    return file.columns.flatMap(({ column, itemType }) => {
      const modifierId = csvCell(table, cells, column).trim();
      const reference: ModifierReference = {
        kind: file.kind,
        owner,
        listing: `${owner} lists`,
        modifierId,
        slots: file.slots,
        itemType,
        fileName: file.fileName,
        rename: (newId) => setCsvCell(table, cells, column, newId),
      };
      return modifierId === '' ? [] : [reference];
    });
  });
}
