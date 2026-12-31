import type { DataFiles } from '../../../api/client.ts';
import type { Vocabulary } from '../../../api/vocabulary.ts';
import { lineEndingOf, type LineEnding } from '../../../shared/lineEndings.ts';
import { markRowsSaved } from '../../../shared/rowIds.ts';
import { parseSkillTypes, serializeSkillTypesText } from '../../tree/model/serialization.ts';
import type { SkillType } from '../../tree/model/types.ts';
import {
  missingVolumes,
  parseWormholeAnchorsCsv,
  serializeWormholeAnchorsCsv,
  treeNodeFacts,
  validateWormholeAnchors,
  WORMHOLE_ANCHOR_RESOURCE,
  type TreeNodeFacts,
  type WormholeAnchorsModel,
} from './anchors.ts';
import {
  definitionWarnings,
  AFFIX_GROUPS,
  HULL_ITEM_TYPE,
  isTrueText,
  itemTypeOfKind,
  parseFamilyDefinitions,
  serializeFamilyDefinitions,
  SUBROUTINE_TYPE,
  validateItemDefinitions,
  type FamilyDefinitions,
  type ItemDefinition,
} from './definitions.ts';
import {
  DOCTRINE_ARCHIVE_RESOURCE,
  DOCTRINE_SUBROUTINE_KIND,
  doctrineTypeFacts,
  parseDoctrineArchivesCsv,
  serializeDoctrineArchivesCsv,
  uncoveredDoctrines,
  validateDoctrineArchives,
  type DoctrineArchivesModel,
  type DoctrineTypeFacts,
} from './doctrines.ts';
import {
  CORRUPTION_POOLS,
  corruptionPoolReferences,
  corruptionPoolTierIssues,
  HULL_ITEM_CORRUPTION_POOL,
  parseCorruptionPoolCsv,
  parseImplicitsCsv,
  parseStarChartImplicitsCsv,
  serializeCorruptionPoolCsv,
  serializeImplicitsCsv,
  serializeStarChartImplicitsCsv,
  type CorruptionPoolModel,
  type ImplicitsModel,
} from './implicits.ts';
import {
  BIOME_MODIFIERS_FILE_NAME,
  BIOME_MODIFIERS_RESOURCE,
  parseDropSources,
  PROTOTYPE_IMPLICITS_FILE_NAME,
  PROTOTYPE_IMPLICITS_RESOURCE,
  prototypeReferences,
  serializeBiomeModifiersCsv,
  serializePrototypeImplicitsCsv,
  type DropSourcesModel,
} from './dropSources.ts';
import { MODIFIER_FILE_NAMES, type ItemFamily } from './itemFamily.ts';
import {
  ENGRAMS_FILE,
  ID_ALIASES_FILE,
  MODIFIER_COLUMNS_FILES,
  modifierFileIds,
  parseModifierColumnsCsv,
  PREFIX_REWARDS_FILE,
  SEPARATE_MODIFIERS_FILES,
  serializeModifierColumnsCsv,
  type ModifierColumnsModel,
} from './modifierColumns.ts';
import {
  columnReferences,
  corruptionReferences,
  definitionReferences,
  doctrineReferences,
  dropSourceReferences,
  HULL_ITEMS_FILE_NAME,
  implicitRowReferences,
  STAR_CHARTS_FILE_NAME,
  SUBROUTINES_FILE_NAME,
  unlockedUniqueReferences,
  type ModifierReference,
} from './modifierReferences.ts';
import { modifierUsage, referenceIssues, type ModifierUsage, type RollSource } from './modifierUsage.ts';
import {
  modifierById,
  parseModifiersCsv,
  serializeModifiersCsv,
  STAR_CHART_TYPE,
  untaggedModifierIssues,
  validateModifiers,
  type ItemModifier,
  type ModifiersModel,
} from './modifiers.ts';
import { parseUnlockedUniquesCsv, repeatedUniqueLineIssues, serializeUnlockedUniquesCsv, UNLOCKED_UNIQUES_FILES, type UnlockedUniquesModel } from './unlockedUniques.ts';

export const TYPES_RESOURCE = 'types';
const TREE_RESOURCE = 'tree';
export const SUBROUTINES_RESOURCE = 'subroutines';
export const HULL_ITEMS_RESOURCE = 'hull-items';
export const STAR_CHARTS_RESOURCE = 'star-charts';
export const SHIP_MODIFIERS_RESOURCE = 'item-modifiers';
export const CHART_MODIFIERS_RESOURCE = 'star-chart-modifiers';
const HULL_IMPLICITS_RESOURCE = 'hull-item-implicits';
const CHART_IMPLICITS_RESOURCE = 'star-chart-implicits';
const HULL_IMPLICITS_FILE_NAME = 'hull_item_implicits.csv';
const CHART_IMPLICITS_FILE_NAME = 'star_chart_implicits.csv';

export const RESOURCE_FILE_NAMES: Record<string, string> = {
  [TYPES_RESOURCE]: 'skill_types.json',
  [SUBROUTINES_RESOURCE]: SUBROUTINES_FILE_NAME,
  [HULL_ITEMS_RESOURCE]: HULL_ITEMS_FILE_NAME,
  [STAR_CHARTS_RESOURCE]: STAR_CHARTS_FILE_NAME,
  [SHIP_MODIFIERS_RESOURCE]: MODIFIER_FILE_NAMES.ship,
  [CHART_MODIFIERS_RESOURCE]: MODIFIER_FILE_NAMES.chart,
  [HULL_IMPLICITS_RESOURCE]: HULL_IMPLICITS_FILE_NAME,
  [CHART_IMPLICITS_RESOURCE]: CHART_IMPLICITS_FILE_NAME,
  [DOCTRINE_ARCHIVE_RESOURCE]: 'doctrine_archives.csv',
  [WORMHOLE_ANCHOR_RESOURCE]: 'wormhole_anchors.csv',
  ...Object.fromEntries(CORRUPTION_POOLS.map((pool) => [pool.resource, pool.fileName])),
  ...Object.fromEntries(UNLOCKED_UNIQUES_FILES.map((file) => [file.resource, file.fileName])),
  [BIOME_MODIFIERS_RESOURCE]: BIOME_MODIFIERS_FILE_NAME,
  [PROTOTYPE_IMPLICITS_RESOURCE]: PROTOTYPE_IMPLICITS_FILE_NAME,
  ...Object.fromEntries(MODIFIER_COLUMNS_FILES.map((file) => [file.resource, file.fileName])),
};

export const ITEMS_RESOURCES: string[] = [...Object.keys(RESOURCE_FILE_NAMES), ...SEPARATE_MODIFIERS_FILES.map((file) => file.resource), TREE_RESOURCE];

export interface ItemsModel {
  ship: FamilyDefinitions;
  charts: FamilyDefinitions;
  shipModifiers: ModifiersModel;
  chartModifiers: ModifiersModel;
  hullImplicits: ImplicitsModel;
  chartImplicits: ImplicitsModel;
  corruptionPools: CorruptionPoolModel[];
  dropSources: DropSourcesModel;
  unlockedUniques: UnlockedUniquesModel[];
  engrams: ModifierColumnsModel;
  prefixRewards: ModifierColumnsModel;
  idAliases: ModifierColumnsModel;
  separateModifierFiles: { fileName: string; ids: string[] }[];
  doctrines: DoctrineArchivesModel;
  anchors: WormholeAnchorsModel;
  skillTypes: SkillType[];
  typesText: string;
  typesKey: string;
  typesLineEnding: LineEnding;
  typesSaveCount: number;
  nodeFacts: Record<string, TreeNodeFacts>;
  typeFacts: Record<string, DoctrineTypeFacts>;
  savedTexts: Record<string, string>;
}

export function parseItemsModel(files: DataFiles, vocabulary: Vocabulary): ItemsModel {
  const definitionTexts = Object.fromEntries([SUBROUTINES_RESOURCE, HULL_ITEMS_RESOURCE, STAR_CHARTS_RESOURCE].map((name) => [name, files[name].content]));
  const typesText = files[TYPES_RESOURCE].content;
  const model: ItemsModel = {
    ship: parseFamilyDefinitions('ship', definitionTexts),
    charts: parseFamilyDefinitions('chart', definitionTexts),
    shipModifiers: parseModifiersCsv(files[SHIP_MODIFIERS_RESOURCE].content),
    chartModifiers: parseModifiersCsv(files[CHART_MODIFIERS_RESOURCE].content),
    hullImplicits: parseImplicitsCsv(files[HULL_IMPLICITS_RESOURCE].content, vocabulary),
    chartImplicits: parseStarChartImplicitsCsv(files[CHART_IMPLICITS_RESOURCE].content, vocabulary),
    corruptionPools: CORRUPTION_POOLS.map((pool) => parseCorruptionPoolCsv(files[pool.resource].content, pool)),
    dropSources: parseDropSources(files[BIOME_MODIFIERS_RESOURCE].content, files[PROTOTYPE_IMPLICITS_RESOURCE].content),
    unlockedUniques: UNLOCKED_UNIQUES_FILES.map((file) => parseUnlockedUniquesCsv(files[file.resource].content, file)),
    engrams: parseModifierColumnsCsv(files[ENGRAMS_FILE.resource].content, ENGRAMS_FILE),
    prefixRewards: parseModifierColumnsCsv(files[PREFIX_REWARDS_FILE.resource].content, PREFIX_REWARDS_FILE),
    idAliases: parseModifierColumnsCsv(files[ID_ALIASES_FILE.resource].content, ID_ALIASES_FILE),
    separateModifierFiles: SEPARATE_MODIFIERS_FILES.map((file) => ({ fileName: file.fileName, ids: modifierFileIds(files[file.resource].content) })),
    doctrines: parseDoctrineArchivesCsv(files[DOCTRINE_ARCHIVE_RESOURCE].content),
    anchors: parseWormholeAnchorsCsv(files[WORMHOLE_ANCHOR_RESOURCE].content),
    skillTypes: parseSkillTypes(typesText, RESOURCE_FILE_NAMES[TYPES_RESOURCE]),
    typesText,
    typesKey: files[TYPES_RESOURCE].hash,
    typesLineEnding: lineEndingOf(typesText),
    typesSaveCount: 0,
    nodeFacts: treeNodeFacts(files[TREE_RESOURCE].content, typesText, vocabulary),
    typeFacts: doctrineTypeFacts(typesText),
    savedTexts: {},
  };
  model.savedTexts = serializeItemsModel(model);
  return model;
}

export function serializeItemsModel(model: ItemsModel): Record<string, string> {
  return {
    ...serializeFamilyDefinitions(model.ship),
    ...serializeFamilyDefinitions(model.charts),
    [SHIP_MODIFIERS_RESOURCE]: serializeModifiersCsv(model.shipModifiers),
    [CHART_MODIFIERS_RESOURCE]: serializeModifiersCsv(model.chartModifiers),
    [HULL_IMPLICITS_RESOURCE]: serializeImplicitsCsv(model.hullImplicits),
    [CHART_IMPLICITS_RESOURCE]: serializeStarChartImplicitsCsv(model.chartImplicits),
    ...Object.fromEntries(model.corruptionPools.map((pool) => [pool.pool.resource, serializeCorruptionPoolCsv(pool)])),
    ...Object.fromEntries(model.unlockedUniques.map((uniques) => [uniques.file.resource, serializeUnlockedUniquesCsv(uniques)])),
    [BIOME_MODIFIERS_RESOURCE]: serializeBiomeModifiersCsv(model.dropSources),
    [PROTOTYPE_IMPLICITS_RESOURCE]: serializePrototypeImplicitsCsv(model.dropSources),
    ...Object.fromEntries([model.engrams, model.prefixRewards, model.idAliases].map((columns) => [columns.file.resource, serializeModifierColumnsCsv(columns)])),
    [DOCTRINE_ARCHIVE_RESOURCE]: serializeDoctrineArchivesCsv(model.doctrines),
    [WORMHOLE_ANCHOR_RESOURCE]: serializeWormholeAnchorsCsv(model.anchors),
    [TYPES_RESOURCE]: serializeSkillTypesText(model.skillTypes, model.typesLineEnding),
  };
}

export function changedItemFiles(model: ItemsModel): Record<string, string> {
  return Object.fromEntries(Object.entries(serializeItemsModel(model)).filter(([resource, text]) => model.savedTexts[resource] !== text));
}

export function savedItemsMessage(changed: readonly string[]): string {
  const names = changed.map((resource) => RESOURCE_FILE_NAMES[resource] ?? resource);
  if (names.length === 0) {
    return 'Nothing to save';
  }
  return `Saved ${names.length === 1 ? names[0] : `${names.slice(0, -1).join(', ')} and ${names[names.length - 1]}`}`;
}

function aliasReferences(model: ItemsModel, family: ItemFamily): ModifierReference[] {
  const chartIds = new Set(idsOf(model.chartModifiers.modifiers));
  return columnReferences(model.idAliases).filter((reference) => chartIds.has(reference.modifierId) === (family === 'chart'));
}

function shipReferences(model: ItemsModel): ModifierReference[] {
  return [
    ...definitionReferences(model.ship.definitions),
    ...implicitRowReferences(model.hullImplicits.rows, HULL_ITEM_TYPE, HULL_IMPLICITS_FILE_NAME),
    ...doctrineReferences(model.doctrines.archives),
    ...corruptionReferences(model.corruptionPools),
    ...dropSourceReferences(model.dropSources),
    ...unlockedUniqueReferences(model.unlockedUniques),
    ...columnReferences(model.engrams),
    ...aliasReferences(model, 'ship'),
  ];
}

function chartReferences(model: ItemsModel): ModifierReference[] {
  return [
    ...definitionReferences(model.charts.definitions),
    ...implicitRowReferences(model.chartImplicits.rows, STAR_CHART_TYPE, CHART_IMPLICITS_FILE_NAME),
    ...columnReferences(model.prefixRewards),
    ...aliasReferences(model, 'chart'),
  ];
}

export function familyReferences(model: ItemsModel, family: ItemFamily): ModifierReference[] {
  return family === 'chart' ? chartReferences(model) : shipReferences(model);
}

export function familyModifierUsage(model: ItemsModel, family: ItemFamily): Map<string, ModifierUsage> {
  return modifierUsage(familyReferences(model, family));
}

export function otherModifierFiles(model: ItemsModel, family: ItemFamily): Map<string, string> {
  const otherFamily = family === 'chart' ? 'ship' : 'chart';
  return new Map([
    ...modifiersOf(model, otherFamily).map((modifier): [string, string] => [modifier.id, MODIFIER_FILE_NAMES[otherFamily]]),
    ...model.separateModifierFiles.flatMap(({ fileName, ids }) => ids.map((id): [string, string] => [id, fileName])),
  ]);
}

export function familyCatalogue(model: ItemsModel, family: ItemFamily): ModifiersModel {
  return family === 'chart' ? model.chartModifiers : model.shipModifiers;
}

export function doctrineSubroutines(model: ItemsModel): ItemDefinition[] {
  return model.ship.definitions.filter((definition) => itemTypeOfKind(definition.kind) === SUBROUTINE_TYPE && definition.subroutineKind === DOCTRINE_SUBROUTINE_KIND);
}

function idsOf(definitions: readonly { id: string }[]): string[] {
  return definitions.map((definition) => definition.id);
}

function changedAny(changed: ReadonlySet<string>, resources: readonly string[]): boolean {
  return resources.some((resource) => changed.has(resource));
}

const SHIP_DEFINITION_RESOURCES = [SUBROUTINES_RESOURCE, HULL_ITEMS_RESOURCE];
const SHIP_REFERENCE_RESOURCES = [
  SHIP_MODIFIERS_RESOURCE,
  ...SHIP_DEFINITION_RESOURCES,
  HULL_IMPLICITS_RESOURCE,
  DOCTRINE_ARCHIVE_RESOURCE,
  ...CORRUPTION_POOLS.map((pool) => pool.resource),
  ...UNLOCKED_UNIQUES_FILES.map((file) => file.resource),
  BIOME_MODIFIERS_RESOURCE,
  PROTOTYPE_IMPLICITS_RESOURCE,
  ENGRAMS_FILE.resource,
  ID_ALIASES_FILE.resource,
];
const CHART_REFERENCE_RESOURCES = [CHART_MODIFIERS_RESOURCE, STAR_CHARTS_RESOURCE, CHART_IMPLICITS_RESOURCE, PREFIX_REWARDS_FILE.resource, ID_ALIASES_FILE.resource];

export function validateItemsModel(model: ItemsModel, vocabulary: Vocabulary): string[] {
  const changed = new Set(Object.keys(changedItemFiles(model)));
  const shipCatalogue = modifierById(model.shipModifiers.modifiers);
  const chartCatalogue = modifierById(model.chartModifiers.modifiers);
  const shipIds = idsOf(model.ship.definitions);
  const chartIds = idsOf(model.charts.definitions);
  const otherShipFiles = otherModifierFiles(model, 'ship');
  const otherChartFiles = otherModifierFiles(model, 'chart');
  const issues: string[] = [];
  if (changedAny(changed, SHIP_DEFINITION_RESOURCES)) {
    issues.push(...validateItemDefinitions(model.ship.definitions, vocabulary, shipCatalogue, 'ship', chartIds));
  }
  if (changed.has(STAR_CHARTS_RESOURCE)) {
    issues.push(...validateItemDefinitions(model.charts.definitions, vocabulary, chartCatalogue, 'chart', shipIds));
  }
  if (changedAny(changed, [SHIP_MODIFIERS_RESOURCE, ...SHIP_DEFINITION_RESOURCES, DOCTRINE_ARCHIVE_RESOURCE])) {
    issues.push(...validateModifiers(model.shipModifiers.modifiers, vocabulary, familyModifierUsage(model, 'ship'), 'ship', otherShipFiles));
  }
  if (changedAny(changed, [CHART_MODIFIERS_RESOURCE, STAR_CHARTS_RESOURCE])) {
    issues.push(...validateModifiers(model.chartModifiers.modifiers, vocabulary, familyModifierUsage(model, 'chart'), 'chart', otherChartFiles));
  }
  if (changedAny(changed, SHIP_REFERENCE_RESOURCES)) {
    issues.push(
      ...referenceIssues(shipReferences(model), shipCatalogue, otherShipFiles),
      ...corruptionPoolTierIssues(model.corruptionPools, shipCatalogue, otherShipFiles),
      ...repeatedUniqueLineIssues(model.unlockedUniques, shipCatalogue),
    );
  }
  if (changed.has(SHIP_MODIFIERS_RESOURCE)) {
    issues.push(...untaggedModifierIssues(model.shipModifiers));
  }
  if (changed.has(CHART_MODIFIERS_RESOURCE)) {
    issues.push(...untaggedModifierIssues(model.chartModifiers));
  }
  if (changedAny(changed, CHART_REFERENCE_RESOURCES)) {
    issues.push(...referenceIssues(chartReferences(model), chartCatalogue, otherChartFiles));
  }
  if (changedAny(changed, [DOCTRINE_ARCHIVE_RESOURCE, SUBROUTINES_RESOURCE])) {
    issues.push(...validateDoctrineArchives(model.doctrines.archives, vocabulary, idsOf(doctrineSubroutines(model)), model.typeFacts, model.shipModifiers.modifiers));
  }
  if (changed.has(WORMHOLE_ANCHOR_RESOURCE)) {
    issues.push(...validateWormholeAnchors(model.anchors.anchors, vocabulary, model.nodeFacts, [...shipIds, ...chartIds]));
  }
  return [...new Set(issues)];
}

export function itemsModelWarnings(model: ItemsModel, vocabulary: Vocabulary): string[] {
  const changed = new Set(Object.keys(changedItemFiles(model)));
  const warnings: string[] = [];
  if (changedAny(changed, SHIP_DEFINITION_RESOURCES)) {
    warnings.push(...definitionWarnings(model.ship.definitions, 'ship'));
  }
  if (changed.has(STAR_CHARTS_RESOURCE)) {
    warnings.push(...definitionWarnings(model.charts.definitions, 'chart'));
  }
  if (changedAny(changed, [DOCTRINE_ARCHIVE_RESOURCE, SUBROUTINES_RESOURCE])) {
    warnings.push(...uncoveredDoctrines(model.doctrines.archives, idsOf(doctrineSubroutines(model))).map((doctrineId) => `${doctrineId} has no doctrine archive row, so it rewrites nothing`));
  }
  if (changed.has(WORMHOLE_ANCHOR_RESOURCE)) {
    warnings.push(...missingVolumes(model.anchors.anchors, vocabulary).map((volume) => `${volume} has no anchor, so nothing can open its wormhole`));
  }
  return warnings;
}

export function markItemsSaved(draft: ItemsModel, saved: ItemsModel): void {
  const savedTexts = serializeItemsModel(saved);
  for (const [resource, text] of Object.entries(savedTexts)) {
    if (saved.savedTexts[resource] !== text) {
      draft.savedTexts[resource] = text;
      if (resource === TYPES_RESOURCE) {
        draft.typesSaveCount += 1;
      }
    }
  }
  markRowsSaved(draft.ship.definitions, saved.ship.definitions);
  markRowsSaved(draft.charts.definitions, saved.charts.definitions);
  markRowsSaved(draft.shipModifiers.modifiers, saved.shipModifiers.modifiers);
  markRowsSaved(draft.chartModifiers.modifiers, saved.chartModifiers.modifiers);
  markRowsSaved(draft.doctrines.archives, saved.doctrines.archives);
  markRowsSaved(draft.anchors.anchors, saved.anchors.anchors);
}

export function otherItemIds(model: ItemsModel, family: ItemFamily | 'anchor'): string[] {
  const ids = [...(family === 'ship' ? [] : idsOf(model.ship.definitions)), ...(family === 'chart' ? [] : idsOf(model.charts.definitions))];
  return family === 'anchor' ? ids : [...ids, ...idsOf(model.anchors.anchors)];
}

export function shipDefinitionRows(model: ItemsModel): ItemDefinition[] {
  return model.ship.definitions;
}

export function modifiersOf(model: ItemsModel, family: ItemFamily): ItemModifier[] {
  return familyCatalogue(model, family).modifiers;
}

export function sectionRollableModifiers(model: ItemsModel, section: string): Map<string, RollSource> {
  const rollable = new Map<string, RollSource>();
  for (const definition of model.ship.definitions) {
    if (definition.kind !== section || isTrueText(definition.unique)) {
      continue;
    }
    for (const group of AFFIX_GROUPS) {
      definition[group.key].filter((entry) => entry.inlineText === undefined).forEach((entry) => rollable.set(entry.modifierId, 'base'));
    }
  }
  for (const row of model.hullImplicits.rows.filter((implicitRow) => implicitRow.section === section)) {
    row.implicits.filter((reference) => reference.inlineText === undefined).forEach((reference) => rollable.set(reference.modifierId, 'base'));
  }
  const sectionBases = new Set(model.ship.definitions.filter((definition) => definition.kind === section && !isTrueText(definition.unique)).map((definition) => definition.id));
  for (const { row, reference } of prototypeReferences(model.dropSources)) {
    if (sectionBases.has(row.id) && !rollable.has(reference.modifierId)) {
      rollable.set(reference.modifierId, 'prototype');
    }
  }
  for (const row of model.dropSources.biomeModifiers) {
    if (row.section === section && !rollable.has(row.modifierId)) {
      rollable.set(row.modifierId, 'biome');
    }
  }
  for (const implicit of (model.corruptionPools.find((pool) => pool.pool === HULL_ITEM_CORRUPTION_POOL)?.entries ?? []).flatMap(corruptionPoolReferences)) {
    if (implicit.inlineText === undefined && !rollable.has(implicit.modifierId)) {
      rollable.set(implicit.modifierId, 'corruption');
    }
  }
  return rollable;
}
