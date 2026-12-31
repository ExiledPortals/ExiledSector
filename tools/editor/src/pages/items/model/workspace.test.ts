import { describe, expect, it } from 'vitest';
import type { DataFiles } from '../../../api/client.ts';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import { SEPARATE_MODIFIERS_FILES } from './modifierColumns.ts';
import { renameModifierReferences } from './modifierUsage.ts';
import type { ItemModifier } from './modifiers.ts';
import { changedItemFiles, familyReferences, ITEMS_RESOURCES, otherModifierFiles, parseItemsModel, RESOURCE_FILE_NAMES, TYPES_RESOURCE, validateItemsModel, type ItemsModel } from './workspace.ts';

const vocabulary = repositoryVocabulary();
const fileNames: Record<string, string> = {
  ...RESOURCE_FILE_NAMES,
  ...Object.fromEntries(SEPARATE_MODIFIERS_FILES.map((file) => [file.resource, file.fileName])),
};

function resourcePath(resource: string): string {
  if (resource === TYPES_RESOURCE) {
    return 'data/skilltrees/skill_types.json';
  }
  return resource in fileNames ? `data/config/exiledSector/${fileNames[resource]}` : 'data/skilltrees/ship_skill_tree.json';
}

function savedModel(): ItemsModel {
  const files: DataFiles = Object.fromEntries(
    ITEMS_RESOURCES.map((resource) => [resource, { content: readRepositoryFile(resourcePath(resource), { stripByteOrderMark: true }), hash: '' }]),
  );
  return parseItemsModel(files, vocabulary);
}

function rename(model: ItemsModel, modifier: ItemModifier, newId: string) {
  renameModifierReferences(familyReferences(model, modifier.itemTypes.includes('star_chart') ? 'chart' : 'ship'), modifier.id, newId);
  modifier.id = newId;
}

describe('the items workspace', () => {
  it('renames a chart prefix in its rewards row and an aliased modifier in the alias file, with nothing left dangling', () => {
    const model = savedModel();
    const rewardId = familyReferences(model, 'chart').find((reference) => reference.kind === 'reward')?.modifierId;
    const aliasTargetId = familyReferences(model, 'ship').find((reference) => reference.kind === 'alias')?.modifierId;
    const chartPrefix = model.chartModifiers.modifiers.find((modifier) => modifier.id === rewardId);
    const aliasTarget = model.shipModifiers.modifiers.find((modifier) => modifier.id === aliasTargetId);
    if (!chartPrefix || !aliasTarget) {
      throw new Error('No reward or alias names a current modifier');
    }
    rename(model, chartPrefix, `${chartPrefix.id}_RENAMED`);
    rename(model, aliasTarget, `${aliasTarget.id}_RENAMED`);

    expect(Object.keys(changedItemFiles(model))).toEqual(expect.arrayContaining(['star-chart-prefix-rewards', 'modifier-id-aliases', 'star-chart-modifiers', 'item-modifiers']));
    expect(validateItemsModel(model, vocabulary)).toEqual([]);
  });

  it('refuses an id that weapon_modifiers.csv or lpc_modifiers.csv already uses', () => {
    for (const { fileName } of SEPARATE_MODIFIERS_FILES) {
      const model = savedModel();
      const takenId = [...otherModifierFiles(model, 'ship')].find(([, otherFile]) => otherFile === fileName)?.[0] ?? '';
      rename(model, model.shipModifiers.modifiers[0], takenId);

      expect(validateItemsModel(model, vocabulary), fileName).toContain(`${takenId}: ${fileName} already has this id, and ids must be unique across every modifier file`);
    }
  });

  it('refuses to save an engram modifier that was deleted', () => {
    const model = savedModel();
    const engram = familyReferences(model, 'ship').find((reference) => reference.kind === 'engram');
    model.shipModifiers.modifiers = model.shipModifiers.modifiers.filter((modifier) => modifier.id !== engram?.modifierId);

    expect(validateItemsModel(model, vocabulary)).toContain(`${engram?.owner} lists ${engram?.modifierId}, which is not a modifier`);
  });
});
