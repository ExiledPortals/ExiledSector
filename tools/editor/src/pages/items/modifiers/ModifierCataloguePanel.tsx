import { ActionIcon, Badge, Box, Chip, Group, MultiSelect, ScrollArea, Select, Stack, Text, TextInput, UnstyledButton } from '@mantine/core';
import { IconPlus, IconSearch } from '@tabler/icons-react';
import { memo, useState } from 'react';
import { DescriptionNote, GameLines } from '../components/GameText.tsx';
import { ListDetail } from '../components/ItemFields.tsx';
import { displayItemType, modifierLinesOf, plainText, useLineDescriptions, type LineDescriptions } from '../describedLines.ts';
import { hullItemKinds } from '../itemOptions.ts';
import type { ItemsPanelProps } from '../itemsDocument.ts';
import { isTrueText, ITEM_TYPE_LABELS } from '../model/definitions.ts';
import type { ItemFamily } from '../model/itemFamily.ts';
import { isUsed, usageRollSource, type RollSource } from '../model/modifierUsage.ts';
import { familyItemTypes, familySlots, MODIFIER_SLOT_LABELS, newModifier, type ItemModifier, type ModifierSlot, type ModifierUsage } from '../model/modifiers.ts';
import { chartModifierUsage, modifiersOf, sectionRollableModifiers, shipModifierUsage } from '../model/workspace.ts';
import { ModifierForm } from './ModifierForm.tsx';

const CATALOGUE_COLUMN_WIDTH = 340;
const CATALOGUE_COLUMN_GAP = 12;
function catalogueListWidth(columns: number): number {
  return columns * CATALOGUE_COLUMN_WIDTH + (columns - 1) * CATALOGUE_COLUMN_GAP + 24;
}

const ROLL_SOURCE_GROUPS: { source: RollSource; label: string; color: string }[] = [
  { source: 'base', label: 'Base pools', color: 'blue' },
  { source: 'prototype', label: 'Prototype implicits', color: 'grape' },
  { source: 'biome', label: 'Biome drops', color: 'teal' },
  { source: 'corruption', label: 'Corruption', color: 'red' },
];

interface ShownModifier {
  modifier: ItemModifier;
  index: number;
}

interface CatalogueRowProps {
  modifier: ItemModifier;
  index: number;
  family: ItemFamily;
  selected: boolean;
  used: boolean;
  descriptions: LineDescriptions;
  onSelect: (index: number) => void;
}

const CatalogueRow = memo(
  function CatalogueRow({ modifier, index, family, selected, used, descriptions, onSelect }: CatalogueRowProps) {
    const itemTypes = family === 'chart' ? [] : modifier.itemTypes.map((itemType) => ITEM_TYPE_LABELS[itemType] ?? itemType);
    const caption = [...itemTypes, ...(modifier.name ? [modifier.name] : []), modifier.id].join(' - ');
    return (
      <UnstyledButton onClick={() => onSelect(index)} w="100%" mb={6} aria-label={`Select ${modifier.id}`} aria-pressed={selected}>
        <GameLines lines={modifier.lines} itemType={displayItemType(modifier, family)} descriptions={descriptions} selected={selected} />
        <Group gap={6} wrap="nowrap" mt={2}>
          <Text size="xs" c="dimmed" truncate>
            {caption}
          </Text>
          {!used && (
            <Badge size="xs" variant="light" color="gray">
              unused
            </Badge>
          )}
        </Group>
      </UnstyledButton>
    );
  },
  (previous, next) =>
    previous.modifier === next.modifier &&
    previous.index === next.index &&
    previous.selected === next.selected &&
    previous.used === next.used &&
    previous.descriptions.version === next.descriptions.version &&
    previous.onSelect === next.onSelect,
);

interface CatalogueColumnProps {
  slot: ModifierSlot;
  shown: ShownModifier[];
  family: ItemFamily;
  selectedIndex: number;
  usage: Map<string, ModifierUsage>;
  sourceOf: (modifier: ItemModifier) => RollSource;
  descriptions: LineDescriptions;
  onSelect: (index: number) => void;
  onAdd: (slot: ModifierSlot) => void;
}

function CatalogueColumn({ slot, shown, family, selectedIndex, usage, sourceOf, descriptions, onSelect, onAdd }: CatalogueColumnProps) {
  const label = MODIFIER_SLOT_LABELS[slot];
  const groups = ROLL_SOURCE_GROUPS.map((group) => ({ ...group, entries: shown.filter(({ modifier }) => sourceOf(modifier) === group.source) })).filter(
    (group) => group.entries.length > 0,
  );
  const labelled = groups.length > 1 || groups.some((group) => group.source !== 'base');
  return (
    <Stack w={CATALOGUE_COLUMN_WIDTH} gap={4} style={{ flexShrink: 0, minHeight: 0 }} role="region" aria-label={`${label} modifiers`}>
      <Group gap={6} wrap="nowrap" justify="space-between">
        <Text size="sm" fw={600}>
          {label} ({shown.length})
        </Text>
        <ActionIcon size="sm" variant="default" onClick={() => onAdd(slot)} aria-label={`New ${slot}`}>
          <IconPlus size={14} />
        </ActionIcon>
      </Group>
      <ScrollArea style={{ flex: 1 }} type="auto">
        <Box pr="sm">
          {shown.length === 0 ? (
            <Text size="sm" c="dimmed">
              No {label.toLowerCase()} modifiers match.
            </Text>
          ) : (
            groups.map((group) => (
              <Box key={group.source} mb="sm" role="group" aria-label={`${label} ${group.label.toLowerCase()}`}>
                {labelled && (
                  <Badge size="sm" variant="light" color={group.color} mb={6}>
                    {group.label} ({group.entries.length})
                  </Badge>
                )}
                {group.entries.map(({ modifier, index }) => (
                  <CatalogueRow
                    key={index}
                    modifier={modifier}
                    index={index}
                    family={family}
                    selected={index === selectedIndex}
                    used={isUsed(usage.get(modifier.id))}
                    descriptions={descriptions}
                    onSelect={onSelect}
                  />
                ))}
              </Box>
            ))
          )}
        </Box>
      </ScrollArea>
    </Stack>
  );
}

export function ModifierCataloguePanel({ document, model, vocabulary, family }: ItemsPanelProps & { family: ItemFamily }) {
  const [selectedIndex, setSelectedIndex] = useState(0);
  const [sectionFilter, setSectionFilter] = useState('');
  const [itemTypeFilter, setItemTypeFilter] = useState<string[]>([]);
  const [sourceFilter, setSourceFilter] = useState<string[]>([]);
  const [searchText, setSearchText] = useState('');
  const modifiers = modifiersOf(model, family);
  const descriptions = useLineDescriptions(modifierLinesOf(modifiers, (modifier) => displayItemType(modifier, family)));
  const usage = family === 'chart' ? chartModifierUsage(model) : shipModifierUsage(model);
  const rollable = family === 'ship' && sectionFilter ? sectionRollableModifiers(model, sectionFilter) : null;
  const sourceOf = (modifier: ItemModifier): RollSource => (rollable ? (rollable.get(modifier.id) ?? 'base') : usageRollSource(usage.get(modifier.id)));
  const needle = searchText.trim().toLowerCase();
  const searchTextOf = (modifier: ItemModifier) =>
    `${modifier.lines.map((line) => plainText(descriptions.markupOf(line, displayItemType(modifier, family)))).join(' ')} ${modifier.name} ${modifier.id}`.toLowerCase();
  const shown: ShownModifier[] = modifiers
    .map((modifier, index) => ({ modifier, index }))
    .filter(({ modifier }) => !rollable || rollable.has(modifier.id))
    .filter(({ modifier }) => sourceFilter.length === 0 || sourceFilter.includes(sourceOf(modifier)))
    .filter(({ modifier }) => itemTypeFilter.length === 0 || modifier.itemTypes.some((itemType) => itemTypeFilter.includes(itemType)))
    .filter(({ modifier }) => !needle || searchTextOf(modifier).includes(needle));
  const selected = modifiers[selectedIndex];

  const addModifier = (slot: ModifierSlot) => {
    const otherIds = new Set(modifiersOf(model, family === 'chart' ? 'ship' : 'chart').map((modifier) => modifier.id));
    document.update((draft) => {
      const catalogue = family === 'chart' ? draft.chartModifiers : draft.shipModifiers;
      catalogue.modifiers.push(newModifier(catalogue.modifiers, slot, vocabulary, family, otherIds));
    });
    setSelectedIndex(modifiers.length);
    setSearchText('');
    setItemTypeFilter([]);
    setSourceFilter([]);
    setSectionFilter('');
  };

  const rolledBases = model.ship.definitions.filter((definition) => !isTrueText(definition.unique));
  const sectionOptions =
    family === 'ship'
      ? [
          { value: '', label: 'Every hull item section' },
          ...hullItemKinds(vocabulary).map((kind) => {
            const baseCount = rolledBases.filter((definition) => definition.kind === kind).length;
            return { value: kind, label: `${kind} (${sectionRollableModifiers(model, kind).size} rollable, ${baseCount} ${baseCount === 1 ? 'base' : 'bases'})` };
          }),
        ]
      : [];

  return (
    <ListDetail
      listWidth={catalogueListWidth(familySlots(family).length)}
      list={
        <>
          {family === 'ship' && (
            <Group gap="xs" wrap="nowrap" grow>
              <Select size="xs" data={sectionOptions} value={sectionFilter} onChange={(value) => setSectionFilter(value ?? '')} allowDeselect={false} aria-label="Section filter" />
              <MultiSelect
                size="xs"
                placeholder="Every item type"
                data={familyItemTypes(family, vocabulary).map((itemType) => ({ value: itemType, label: ITEM_TYPE_LABELS[itemType] ?? itemType }))}
                value={itemTypeFilter}
                onChange={setItemTypeFilter}
                aria-label="Item type filter"
                clearable
              />
            </Group>
          )}
          {family === 'ship' && (
            <Chip.Group multiple value={sourceFilter} onChange={setSourceFilter}>
              <Group gap={6} role="group" aria-label="Source filter">
                {ROLL_SOURCE_GROUPS.map((group) => (
                  <Chip key={group.source} value={group.source} size="xs" variant="light" color={group.color}>
                    {group.label}
                  </Chip>
                ))}
              </Group>
            </Chip.Group>
          )}
          <TextInput
            placeholder="Search the in-game text, name or id"
            aria-label="Search modifiers"
            leftSection={<IconSearch size={14} />}
            value={searchText}
            onChange={(event) => setSearchText(event.currentTarget.value)}
          />
          <DescriptionNote descriptions={descriptions} />
          <Group align="stretch" gap={CATALOGUE_COLUMN_GAP} wrap="nowrap" style={{ flex: 1, minHeight: 0 }}>
            {familySlots(family).map((slot) => (
              <CatalogueColumn
                key={slot}
                slot={slot}
                shown={shown.filter(({ modifier }) => modifier.slot === slot)}
                family={family}
                selectedIndex={selectedIndex}
                usage={usage}
                sourceOf={sourceOf}
                descriptions={descriptions}
                onSelect={setSelectedIndex}
                onAdd={addModifier}
              />
            ))}
          </Group>
        </>
      }
      detail={
        selected ? (
          <Stack gap="sm">
            <ModifierForm
              key={`${family}-${selectedIndex}`}
              document={document}
              model={model}
              vocabulary={vocabulary}
              family={family}
              modifier={selected}
              index={selectedIndex}
              usage={usage.get(selected.id)}
              descriptions={descriptions}
              onSelect={setSelectedIndex}
            />
          </Stack>
        ) : (
          <Text c="dimmed">Select a modifier, or add a new one.</Text>
        )
      }
    />
  );
}
