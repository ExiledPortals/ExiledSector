import { Button, Divider, Group, Select, Stack, Text, TextInput } from '@mantine/core';
import { IconCopy, IconPlus } from '@tabler/icons-react';
import { useState } from 'react';
import { withCurrentOption } from '../../../shared/arrays.ts';
import { DecimalInput } from '../../../shared/DecimalInput.tsx';
import { itemIconDestination } from '../../../shared/imageFolders.ts';
import { DescriptionNote } from '../components/GameText.tsx';
import { DeleteRowButton, DescriptionField, IconField, IdField, ItemList, ListDetail, NameAndRarity, UniqueFields, type ListedItem } from '../components/ItemFields.tsx';
import { ModifierPool } from '../components/ModifierPool.tsx';
import { modifierLinesOf, useLineDescriptions, type LineDescriptions } from '../describedLines.ts';
import type { ItemsPanelProps } from '../itemsDocument.ts';
import {
  volumeOptions,
  editablePool,
  hasModspecCacheFields,
  isModspecCacheSubroutine,
  isTrueText,
  isUniqueSubroutine,
  itemTypeOfKind,
  newItemDefinition,
  SUBROUTINE_KIND,
  SUBROUTINE_TYPE,
  UNIQUE_LINES_GROUP,
  UNIQUE_SUBROUTINE_TYPE,
  uniqueItemId,
  type ItemDefinition,
} from '../model/definitions.ts';
import { DOCTRINE_SUBROUTINE_KIND } from '../model/doctrines.ts';
import { MODIFIER_FILE_NAMES } from '../model/itemFamily.ts';
import { otherItemIds, shipDefinitionRows } from '../model/workspace.ts';
import { useRowEdit } from '../useRowEdit.ts';

function isOtherSubroutine(definition: ItemDefinition): boolean {
  return itemTypeOfKind(definition.kind) === SUBROUTINE_TYPE && definition.subroutineKind !== DOCTRINE_SUBROUTINE_KIND;
}

export function SubroutinesPanel({ document, model, vocabulary }: ItemsPanelProps) {
  const [selectedIndex, setSelectedIndex] = useState(() => model.ship.definitions.findIndex(isOtherSubroutine));
  const kinds = vocabulary.subroutineKinds.filter((kind) => kind !== DOCTRINE_SUBROUTINE_KIND);
  const uniqueLineModifiers = model.shipModifiers.modifiers.filter((modifier) => modifier.itemTypes.includes(UNIQUE_SUBROUTINE_TYPE));
  const descriptions = useLineDescriptions(modifierLinesOf(uniqueLineModifiers, () => UNIQUE_SUBROUTINE_TYPE));
  const listed: ListedItem[] = model.ship.definitions
    .map((definition, index) => ({ definition, index }))
    .filter(({ definition }) => isOtherSubroutine(definition))
    .map(({ definition, index }) => ({ index, label: definition.name || definition.id, description: definition.subroutineKind || 'no kind', icon: definition.icon }));
  const selected = model.ship.definitions[selectedIndex];

  const addSubroutine = () => {
    const index = model.ship.definitions.length;
    document.update((draft) => {
      draft.ship.definitions.push(newItemDefinition(draft.ship.definitions, SUBROUTINE_KIND, draft.shipModifiers.modifiers, otherItemIds(draft, 'ship'), kinds[0] ?? ''));
    });
    setSelectedIndex(index);
  };

  return (
    <ListDetail
      list={
        <>
          <Button size="xs" variant="default" leftSection={<IconPlus size={14} />} onClick={addSubroutine}>
            New subroutine
          </Button>
          <ItemList items={listed} selectedIndex={selectedIndex} onSelect={setSelectedIndex} emptyText="No subroutines yet." />
        </>
      }
      detail={
        selected && isOtherSubroutine(selected) ? (
          <SubroutineForm
            key={selectedIndex}
            document={document}
            model={model}
            vocabulary={vocabulary}
            definition={selected}
            index={selectedIndex}
            kinds={kinds}
            descriptions={descriptions}
            onSelect={setSelectedIndex}
          />
        ) : (
          <Text c="dimmed">Select a subroutine, or add a new one. Doctrine Archives have their own tab.</Text>
        )
      }
    />
  );
}

interface SubroutineFormProps extends ItemsPanelProps {
  definition: ItemDefinition;
  index: number;
  kinds: string[];
  descriptions: LineDescriptions;
  onSelect: (index: number) => void;
}

function ModspecCacheFields({ definition, edit }: { definition: ItemDefinition; edit: (recipe: (draft: ItemDefinition) => void) => void }) {
  return (
    <>
      <Divider />
      <Group grow align="flex-start">
        <TextInput
          label="Excluded nodes"
          description="Notable node ids that never roll, separated by ;"
          value={definition.excludedNodes ?? ''}
          onChange={(event) => {
            const text = event.currentTarget.value;
            edit((draft) => void (draft.excludedNodes = text));
          }}
        />
      </Group>
      <Group grow align="flex-start">
        <DecimalInput
          label="Corrupt node chance"
          description="Chance that corrupting the cache unlocks another node, from 0 to 1"
          placeholder="never"
          value={definition.corruptNodeChance ?? ''}
          onChange={(text) => edit((draft) => void (draft.corruptNodeChance = text))}
        />
        <DecimalInput
          label="Twice corrupt node chance"
          description="Chance that twice corrupting the cache unlocks another node, from 0 to 1"
          placeholder="never"
          value={definition.twiceCorruptNodeChance ?? ''}
          onChange={(text) => edit((draft) => void (draft.twiceCorruptNodeChance = text))}
        />
      </Group>
      <Group grow align="flex-start">
        <DecimalInput
          label="Fleet drop chance"
          description="Chance per 100 deployment points destroyed, from fleets of any faction"
          placeholder="never"
          value={definition.dropChance ?? ''}
          onChange={(text) => edit((draft) => void (draft.dropChance = text))}
        />
        <DecimalInput
          label="Salvage chance"
          description="Chance per salvaged site, scaled by the site's first item chance"
          placeholder="never"
          value={definition.salvageChance ?? ''}
          onChange={(text) => edit((draft) => void (draft.salvageChance = text))}
        />
      </Group>
    </>
  );
}

function SubroutineForm({ document, model, vocabulary, definition, index, kinds, descriptions, onSelect }: SubroutineFormProps) {
  const updateDocument = document.update;
  const edit = useRowEdit(updateDocument, shipDefinitionRows, index);
  const subroutineKind = definition.subroutineKind ?? '';
  const kindOptions = withCurrentOption(kinds, subroutineKind);
  const uniqueLines = definition.lines ?? [];
  const showsUniqueFields = isUniqueSubroutine(definition) || uniqueLines.length > 0 || Boolean(definition.source) || Boolean(definition.radius);
  const radius = definition.radius ?? '';
  const radiusSizes = withCurrentOption(vocabulary.radiusSizes, radius);
  const radiusOptions = [{ value: '', label: 'none' }, ...radiusSizes.map((size) => ({ value: size, label: size }))];

  const duplicate = () => {
    document.update((draft) => {
      const copy = structuredClone(definition);
      copy.id = uniqueItemId(draft.ship.definitions, `${definition.id}_copy`, otherItemIds(draft, 'ship'));
      delete copy.loadedId;
      draft.ship.definitions.splice(index + 1, 0, copy);
    });
    onSelect(index + 1);
  };

  return (
    <Stack gap="sm" maw={1100}>
      <IconField icon={definition.icon} destination={itemIconDestination('subroutines', definition.id)} onChange={(icon) => edit((draft) => void (draft.icon = icon))} />
      <Group grow align="flex-start">
        <IdField
          id={definition.id}
          loadedId={definition.loadedId}
          noun="subroutine"
          renameNote={`Its socketable.${definition.loadedId ?? definition.id}.* keys in zh_CN.json keep the old id and must be renamed by hand.`}
          onRename={(newId) => edit((draft) => void (draft.id = newId))}
        />
        <Select
          label="Subroutine kind"
          description="Sets what the subroutine does on the skill tree"
          data={kindOptions}
          value={subroutineKind === '' ? null : subroutineKind}
          onChange={(value) => edit((draft) => void (draft.subroutineKind = value ?? ''))}
          allowDeselect={false}
          error={vocabulary.subroutineKinds.includes(subroutineKind) ? undefined : 'Pick a subroutine kind'}
        />
      </Group>
      <NameAndRarity
        name={definition.name}
        rarity={definition.rarity}
        onName={(name) => edit((draft) => void (draft.name = name))}
        onRarity={(rarity) => edit((draft) => void (draft.rarity = rarity))}
      />
      <DecimalInput
        w={320}
        label="Socket limit per ship"
        description="Most copies one ship can socket; blank or 0 for no limit"
        placeholder="no limit"
        value={definition.socketLimit ?? ''}
        onChange={(text) => edit((draft) => void (draft.socketLimit = text))}
      />
      <UniqueFields
        unique={isTrueText(definition.unique)}
        unlock={definition.unlock ?? ''}
        vocabulary={vocabulary}
        uniqueLabel="Unique - shown with the name above in orange"
        unlockLabel="Drop condition (uniques drop from the LunaLib hull item drop level, player level 1 by default)"
        onUnique={(checked) =>
          edit((draft) => {
            draft.unique = checked ? 'true' : '';
            if (!checked) {
              draft.unlock = '';
            }
          })
        }
        onUnlock={(unlock) => edit((draft) => void (draft.unlock = unlock))}
      />
      <Select
        label="Volume"
        description="Loaded only while that volume's mod is installed, and drops only while the volume is switched on. Blank for always."
        data={volumeOptions(vocabulary.itemVolumes, definition.volume ?? '')}
        value={definition.volume ?? ''}
        allowDeselect={false}
        onChange={(volume) => edit((draft) => void (draft.volume = volume ?? ''))}
      />
      <DescriptionField description={definition.description} onChange={(description) => edit((draft) => void (draft.description = description))} />
      {(isModspecCacheSubroutine(definition) || hasModspecCacheFields(definition)) && <ModspecCacheFields definition={definition} edit={edit} />}
      {showsUniqueFields && (
        <>
          <Divider />
          <TextInput
            label="Drop source"
            description="site:SALVAGE_SITE_ID - drops only from that salvage site's unique roll; faction:FACTION_ID - favours that faction's battle drops, which do not roll unique subroutines yet. Separate several with ;"
            value={definition.source ?? ''}
            onChange={(event) => {
              const text = event.currentTarget.value;
              edit((draft) => void (draft.source = text));
            }}
          />
          <Select
            label="Radius"
            description="Nodes within this distance of the socket are the ones the subroutine's mechanic acts on. Blank for none."
            data={radiusOptions}
            value={definition.radius ?? ''}
            onChange={(value) => edit((draft) => void (draft.radius = value ?? ''))}
            allowDeselect={false}
          />
          <Select
            label="Mechanic"
            description="one_of - keeps one of its lines, picked when it drops; a Tuning Nanoswarm swaps it for another"
            data={[{ value: '', label: 'None' }, ...vocabulary.hullItemMechanics.map((mechanic) => ({ value: mechanic, label: mechanic }))]}
            value={definition.mechanic ?? ''}
            allowDeselect={false}
            onChange={(mechanic) => edit((draft) => void (draft.mechanic = mechanic ?? ''))}
          />
          <DescriptionNote descriptions={descriptions} />
          <ModifierPool
            title={UNIQUE_LINES_GROUP.label}
            hint="every line always rolls once; values are edited in Hull Items > Modifiers"
            entries={uniqueLines}
            catalogue={model.shipModifiers.modifiers}
            slot={UNIQUE_LINES_GROUP.singular}
            itemType={UNIQUE_SUBROUTINE_TYPE}
            descriptions={descriptions}
            weighted={false}
            catalogueFileName={MODIFIER_FILE_NAMES.ship}
            onAdd={(modifierId) => edit((draft) => void editablePool(draft, UNIQUE_LINES_GROUP.key).push({ modifierId, weight: '' }))}
            onRemove={(entryIndex) => edit((draft) => void editablePool(draft, UNIQUE_LINES_GROUP.key).splice(entryIndex, 1))}
          />
        </>
      )}
      <Divider />
      <Group>
        <Button variant="default" leftSection={<IconCopy size={14} />} onClick={duplicate}>
          Duplicate
        </Button>
        <DeleteRowButton
          noun="subroutine"
          rowId={definition.id}
          message="Subroutines players already own will show as unrecognised."
          index={index}
          onDelete={() => document.update((draft) => void draft.ship.definitions.splice(index, 1))}
          onSelect={onSelect}
        />
      </Group>
    </Stack>
  );
}
