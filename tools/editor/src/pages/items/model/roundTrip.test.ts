import { describe, expect, it } from 'vitest';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import { parseWormholeAnchorsCsv, serializeWormholeAnchorsCsv } from './anchors.ts';
import { parseDoctrineArchivesCsv, serializeDoctrineArchivesCsv } from './doctrines.ts';
import { parseDropSources, serializeBiomeModifiersCsv, serializePrototypeImplicitsCsv } from './dropSources.ts';
import {
  parseFamilyDefinitions,
  parseItemDefinitions,
  parseStarChartDefinitions,
  serializeFamilyDefinitions,
  serializeHullItemsCsv,
  serializeStarChartsCsv,
  serializeSubroutinesCsv,
} from './definitions.ts';
import {
  CORRUPTION_POOLS,
  parseCorruptionPoolCsv,
  parseImplicitsCsv,
  parseStarChartImplicitsCsv,
  serializeCorruptionPoolCsv,
  serializeImplicitsCsv,
  serializeStarChartImplicitsCsv,
} from './implicits.ts';
import { MODIFIER_COLUMNS_FILES, parseModifierColumnsCsv, serializeModifierColumnsCsv } from './modifierColumns.ts';
import { corruptionReferences, dropSourceReferences, unlockedUniqueReferences } from './modifierReferences.ts';
import { isRolled, modifierUsage, referenceIssues, renameModifierReferences, usedByText } from './modifierUsage.ts';
import { modifierById, parseModifiersCsv, serializeModifiersCsv } from './modifiers.ts';
import { parseUnlockedUniquesCsv, serializeUnlockedUniquesCsv, UNLOCKED_UNIQUES_FILES } from './unlockedUniques.ts';

const CONFIG_FOLDER = 'data/config/exiledSector';

function readConfigFile(fileName: string): string {
  return readRepositoryFile(`${CONFIG_FOLDER}/${fileName}`, { stripByteOrderMark: true });
}

const vocabulary = repositoryVocabulary();

describe('saving unchanged item data reproduces the files byte for byte', () => {
  it('subroutines.csv and hull_items.csv', () => {
    const subroutinesText = readConfigFile('subroutines.csv');
    const hullItemsText = readConfigFile('hull_items.csv');
    const model = parseItemDefinitions(subroutinesText, hullItemsText);
    expect(serializeSubroutinesCsv(model)).toBe(subroutinesText);
    expect(serializeHullItemsCsv(model)).toBe(hullItemsText);
  });

  it('keeps every unique subroutine line, source and socket limit through a save', () => {
    const model = parseItemDefinitions(readConfigFile('subroutines.csv'), readConfigFile('hull_items.csv'));
    const uniques = model.definitions.filter((definition) => definition.subroutineKind === 'UNIQUE');
    const resaved = parseItemDefinitions(serializeSubroutinesCsv(model), serializeHullItemsCsv(model)).definitions;

    expect(uniques.length).toBeGreaterThan(0);
    for (const unique of uniques) {
      const saved = resaved.find((definition) => definition.id === unique.id);
      expect(unique.lines?.length, unique.id).toBeGreaterThan(0);
      expect(saved?.lines, unique.id).toEqual(unique.lines);
      expect(saved?.source, unique.id).toBe(unique.source);
      expect(unique.socketLimit, unique.id).toBe('1');
      expect(saved?.socketLimit, unique.id).toBe(unique.socketLimit);
    }
  });

  it('keeps every modspec cache exclusion, node chance and drop chance through a save', () => {
    const model = parseItemDefinitions(readConfigFile('subroutines.csv'), readConfigFile('hull_items.csv'));
    const caches = model.definitions.filter((definition) => definition.subroutineKind === 'MODSPEC_CACHE');
    const resaved = parseItemDefinitions(serializeSubroutinesCsv(model), serializeHullItemsCsv(model)).definitions;

    expect(caches.length).toBeGreaterThan(0);
    for (const cache of caches) {
      const saved = resaved.find((definition) => definition.id === cache.id);
      expect(Number.parseFloat(cache.dropChance || cache.salvageChance || '0'), cache.id).toBeGreaterThan(0);
      expect(cache.corruptNodeChance, cache.id).not.toBe('');
      expect(saved?.excludedNodes, cache.id).toBe(cache.excludedNodes);
      expect(saved?.corruptNodeChance, cache.id).toBe(cache.corruptNodeChance);
      expect(saved?.twiceCorruptNodeChance, cache.id).toBe(cache.twiceCorruptNodeChance);
      expect(saved?.dropChance, cache.id).toBe(cache.dropChance);
      expect(saved?.salvageChance, cache.id).toBe(cache.salvageChance);
    }
  });

  it('item_modifiers.csv', () => {
    const text = readConfigFile('item_modifiers.csv');
    expect(serializeModifiersCsv(parseModifiersCsv(text))).toBe(text);
  });

  it('hull_item_implicits.csv', () => {
    const text = readConfigFile('hull_item_implicits.csv');
    expect(serializeImplicitsCsv(parseImplicitsCsv(text, vocabulary))).toBe(text);
  });

  it('star_charts.csv', () => {
    const text = readConfigFile('star_charts.csv');
    expect(serializeStarChartsCsv(parseStarChartDefinitions(text))).toBe(text);
    const texts = Object.fromEntries(['subroutines', 'hull_items', 'star_charts'].map((name) => [name.replace('_', '-'), readConfigFile(`${name}.csv`)]));
    expect(serializeFamilyDefinitions(parseFamilyDefinitions('chart', texts))).toEqual({ 'star-charts': text });
    expect(serializeFamilyDefinitions(parseFamilyDefinitions('ship', texts))).toEqual({ subroutines: texts.subroutines, 'hull-items': texts['hull-items'] });
  });

  it('wormhole_anchors.csv', () => {
    const text = readConfigFile('wormhole_anchors.csv');
    expect(serializeWormholeAnchorsCsv(parseWormholeAnchorsCsv(text))).toBe(text);
  });

  it('doctrine_archives.csv', () => {
    const text = readConfigFile('doctrine_archives.csv');
    const model = parseDoctrineArchivesCsv(text);
    expect(model.archives.length).toBeGreaterThan(0);
    expect(serializeDoctrineArchivesCsv(model)).toBe(text);
  });

  it('star_chart_modifiers.csv', () => {
    const text = readConfigFile('star_chart_modifiers.csv');
    expect(serializeModifiersCsv(parseModifiersCsv(text))).toBe(text);
  });

  it('star_chart_implicits.csv', () => {
    const text = readConfigFile('star_chart_implicits.csv');
    expect(serializeStarChartImplicitsCsv(parseStarChartImplicitsCsv(text, vocabulary))).toBe(text);
  });

  it('biome_modifiers.csv and prototype_implicits.csv', () => {
    const biomeText = readConfigFile('biome_modifiers.csv');
    const prototypeText = readConfigFile('prototype_implicits.csv');
    const model = parseDropSources(biomeText, prototypeText);
    expect(serializeBiomeModifiersCsv(model)).toBe(biomeText);
    expect(serializePrototypeImplicitsCsv(model)).toBe(prototypeText);
  });

  it('every corruption pool, unique_weapons.csv and unique_lpcs.csv', () => {
    for (const pool of CORRUPTION_POOLS) {
      const text = readConfigFile(pool.fileName);
      expect(serializeCorruptionPoolCsv(parseCorruptionPoolCsv(text, pool)), pool.fileName).toBe(text);
    }
    for (const file of UNLOCKED_UNIQUES_FILES) {
      const text = readConfigFile(file.fileName);
      expect(serializeUnlockedUniquesCsv(parseUnlockedUniquesCsv(text, file)), file.fileName).toBe(text);
    }
  });

  it('engrams.csv, star_chart_prefix_rewards.csv and modifier_id_aliases.csv', () => {
    for (const file of MODIFIER_COLUMNS_FILES) {
      const text = readConfigFile(file.fileName);
      expect(serializeModifierColumnsCsv(parseModifierColumnsCsv(text, file)), file.fileName).toBe(text);
    }
  });

  it('knows what uses every unlocked weapon and LPC modifier, and renames them where they are listed', () => {
    const pools = CORRUPTION_POOLS.map((pool) => parseCorruptionPoolCsv(readConfigFile(pool.fileName), pool));
    const uniques = UNLOCKED_UNIQUES_FILES.map((file) => parseUnlockedUniquesCsv(readConfigFile(file.fileName), file));
    const references = () => [...corruptionReferences(pools), ...unlockedUniqueReferences(uniques)];
    const modifiers = parseModifiersCsv(readConfigFile('item_modifiers.csv')).modifiers;
    const unlockedIds = modifiers.filter((modifier) => modifier.itemTypes.some((itemType) => itemType.startsWith('unlocked_'))).map((modifier) => modifier.id);
    const usage = modifierUsage(references());

    expect(unlockedIds.length).toBeGreaterThan(0);
    expect(unlockedIds.filter((id) => !isRolled(usage.get(id)))).toEqual([]);
    expect(usedByText(usage.get('UNLOCKED_LPC_HULL_PERCENT_CORRUPTION_IMPLICIT'))).toBe('DRM-unlocked LPC corruption pool');
    expect(usedByText(usage.get('UNLOCKED_WEAPON_HOMING_MISSILES_FEAR_THE_REAPER'))).toBe('unique_weapon_fear_the_reaper');
    expect(referenceIssues(references(), modifierById(modifiers))).toEqual([]);

    expect(renameModifierReferences(references(), 'UNLOCKED_WEAPON_HOMING_MISSILES_FEAR_THE_REAPER', 'HOMING_RENAMED')).toBe(1);
    expect(renameModifierReferences(references(), 'UNLOCKED_LPC_HULL_PERCENT_CORRUPTION_IMPLICIT', 'HULL_RENAMED')).toBe(1);
    expect(serializeUnlockedUniquesCsv(uniques[0])).toBe(readConfigFile('unique_weapons.csv').replace('@UNLOCKED_WEAPON_HOMING_MISSILES_FEAR_THE_REAPER', '@HOMING_RENAMED'));
    expect(serializeCorruptionPoolCsv(pools[3])).toBe(readConfigFile('unlocked_lpc_corruption_implicits.csv').replace('@UNLOCKED_LPC_HULL_PERCENT_CORRUPTION_IMPLICIT', '@HULL_RENAMED'));
    expect(referenceIssues(references(), modifierById(modifiers))).toEqual([
      'DRM-unlocked LPC corruption pool lists HULL_RENAMED, which is not a modifier',
      'unique_weapon_fear_the_reaper lists HOMING_RENAMED, which is not a modifier',
    ]);
  });

  it('renames a modifier inside biome_modifiers.csv and prototype_implicits.csv without touching other rows', () => {
    const biomeText = readConfigFile('biome_modifiers.csv');
    const prototypeText = readConfigFile('prototype_implicits.csv');
    const model = parseDropSources(biomeText, prototypeText);
    expect(renameModifierReferences(dropSourceReferences(model), 'TIMEFLOW_PERCENT_ABYSSAL_RIFT', 'TIMEFLOW_PERCENT_RIFT')).toBe(1);
    expect(renameModifierReferences(dropSourceReferences(model), 'SYSTEM_CHARGES_FLAT_PROTOTYPE_IMPLICIT', 'SYSTEM_CHARGES_PROTOTYPE')).toBe(1);
    expect(serializeBiomeModifiersCsv(model)).toBe(biomeText.replace('TIMEFLOW_PERCENT_ABYSSAL_RIFT,', 'TIMEFLOW_PERCENT_RIFT,'));
    expect(serializePrototypeImplicitsCsv(model)).toBe(prototypeText.replace('@SYSTEM_CHARGES_FLAT_PROTOTYPE_IMPLICIT;', '@SYSTEM_CHARGES_PROTOTYPE;'));
  });
});
