import { Badge, Group, Paper, ScrollArea, Stack, Text, TextInput } from '@mantine/core';
import { useState, type DragEvent } from 'react';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { splitList } from '../../shared/csv.ts';
import { archetypesUsing, type PlacementsModel } from './model/placements.ts';
import { humanise, planName } from './model/planNames.ts';
import { parseWeights, type ShipBuild, type SlotDefinition } from './model/plans.ts';
import { slotOverview } from './model/slotText.ts';
import { SLOT_DRAG_TYPE } from './slotDrop.ts';

const LIBRARY_WIDTH = 340;
const FILL = { flex: 1, minHeight: 0 };

interface LibrarySlotProps {
  slot: SlotDefinition;
  model: PlacementsModel;
  npcPlans: NpcPlanVocabulary;
  shipBuilds: ReadonlyMap<string, ShipBuild>;
}

function LibrarySlot({ slot, model, npcPlans, shipBuilds }: LibrarySlotProps) {
  const builds = splitList(slot.builds).flatMap((buildId) => {
    const build = shipBuilds.get(buildId);
    return build ? [build] : [];
  });
  const users = archetypesUsing(model, slot.id);
  return (
    <Paper
      withBorder
      p="xs"
      draggable
      aria-label={`Library slot ${slot.id}`}
      style={{ cursor: 'grab' }}
      onDragStart={(event: DragEvent<HTMLDivElement>) => event.dataTransfer.setData(SLOT_DRAG_TYPE, slot.id)}
    >
      <Text size="sm" fw={600} title={slot.id}>
        {humanise(slot.id)}
      </Text>
      <Text size="xs">{slotOverview(builds, npcPlans)}</Text>
      {slot.buildaround === '' ? null : (
        <Group gap={4} mt={4}>
          {parseWeights(slot.buildaround).map((entry) => (
            <Badge key={entry.id} size="xs" variant="light">
              {humanise(entry.id)}
            </Badge>
          ))}
        </Group>
      )}
      <Text size="xs" mt={4} aria-label={`${slot.id} archetypes`}>
        {users.length === 0 ? 'In no archetype' : `In ${users.map((planId) => planName(planId, npcPlans)).join(', ')}`}
      </Text>
    </Paper>
  );
}

interface SlotLibraryProps {
  model: PlacementsModel;
  npcPlans: NpcPlanVocabulary;
  shipBuilds: ReadonlyMap<string, ShipBuild>;
}

export function SlotLibrary({ model, npcPlans, shipBuilds }: SlotLibraryProps) {
  const [search, setSearch] = useState('');
  const query = search.trim().toLowerCase();
  const slots = model.slotsFile.records.filter((slot) => slot.id !== '' && (query === '' || slot.id.includes(query) || humanise(slot.id).toLowerCase().includes(query)));
  return (
    <Stack w={LIBRARY_WIDTH} miw={LIBRARY_WIDTH} gap="xs" p="sm" style={{ minHeight: 0 }}>
      <TextInput size="xs" placeholder="Search slots" aria-label="Search slots" value={search} onChange={(event) => setSearch(event.currentTarget.value)} />
      <ScrollArea style={FILL}>
        <Stack gap="xs" aria-label="Slot library">
          {slots.map((slot) => (
            <LibrarySlot key={slot.id} slot={slot} model={model} npcPlans={npcPlans} shipBuilds={shipBuilds} />
          ))}
        </Stack>
      </ScrollArea>
    </Stack>
  );
}
