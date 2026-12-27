import { ActionIcon, Alert, Badge, Box, Center, Checkbox, Divider, Group, Loader, NumberInput, Paper, ScrollArea, Select, SimpleGrid, Stack, Text, TextInput } from '@mantine/core';
import { IconAlertTriangle, IconX } from '@tabler/icons-react';
import { useQueryClient } from '@tanstack/react-query';
import { useMemo, useState, type DragEvent } from 'react';
import { useVocabulary, type NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { splitList } from '../../shared/csv.ts';
import { DataToolbar } from '../../shared/DataToolbar.tsx';
import { DocumentState } from '../../shared/DocumentState.tsx';
import { useDataDocument } from '../../shared/useDataDocument.ts';
import { parseShare } from '../npcPlans/model/planChecks.ts';
import { humanise, planName } from '../npcPlans/model/planNames.ts';
import { parseWeights, type SlotDefinition } from '../npcPlans/model/plans.ts';
import { slotOverview } from '../npcPlans/model/slotText.ts';
import {
  archetypeIds,
  archetypeProblems,
  archetypesUsing,
  blockingProblems,
  joinedPlan,
  libraryProblems,
  parseSlotLibrary,
  placementsOf,
  placeSlot,
  removePlacement,
  serializeSlotLibrary,
  setShare,
  shareFromPercents,
  sharePercents,
  SLOT_LIBRARY_RESOURCES,
  type SharePercents,
  type SlotLibraryModel,
} from './model/slotLibrary.ts';

const LIBRARY_WIDTH = 360;
const SHARE_INPUT_WIDTH = 72;
const SLOT_DRAG_TYPE = 'application/x-exiledsector-slot';
const PERCENT = 100;
const FILL = { flex: 1, minHeight: 0 };

type Edit = (recipe: (model: SlotLibraryModel) => void) => void;

function percentValue(value: number | string): number {
  const number = typeof value === 'number' ? value : Number(value);
  return Number.isFinite(number) && value !== '' ? Math.round(number) : 0;
}

function shareSums(model: SlotLibraryModel, planId: string, npcPlans: NpcPlanVocabulary): { min: number; max: number; rest: boolean } {
  const shares = joinedPlan(model, planId).slots.map((slot) => parseShare(slot.share, npcPlans.restShare));
  const fixed = shares.filter((share) => share !== null && !share.rest);
  return {
    min: Math.round(fixed.reduce((sum, share) => sum + (share?.min ?? 0), 0) * PERCENT),
    max: Math.round(fixed.reduce((sum, share) => sum + (share?.max ?? 0), 0) * PERCENT),
    rest: shares.some((share) => share?.rest),
  };
}

interface LibrarySlotProps {
  slot: SlotDefinition;
  model: SlotLibraryModel;
  npcPlans: NpcPlanVocabulary;
  shipBuildsById: ReadonlyMap<string, SlotLibraryModel['shipBuilds'][number]>;
}

function LibrarySlot({ slot, model, npcPlans, shipBuildsById }: LibrarySlotProps) {
  const builds = splitList(slot.builds).flatMap((buildId) => {
    const build = shipBuildsById.get(buildId);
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

interface PlacementRowProps {
  planId: string;
  placementIndex: number;
  slotId: string;
  share: string;
  npcPlans: NpcPlanVocabulary;
  onEdit: Edit;
}

function PlacementRow({ planId, placementIndex, slotId, share, npcPlans, onEdit }: PlacementRowProps) {
  const percents: SharePercents = sharePercents(share, npcPlans.restShare) ?? { rest: false, min: 0, max: 0 };
  const writeShare = (next: SharePercents) => onEdit((model) => setShare(model, planId, placementIndex, shareFromPercents(next, npcPlans.restShare)));
  const label = `${planId} ${slotId}`;
  return (
    <Group gap="xs" wrap="nowrap" aria-label={`Placement ${label}`}>
      <Text size="sm" style={{ flex: 1 }} title={slotId} truncate>
        {humanise(slotId)}
      </Text>
      <Checkbox size="xs" label="Rest" aria-label={`${label} rest`} checked={percents.rest} onChange={(event) => writeShare({ ...percents, rest: event.currentTarget.checked })} />
      <NumberInput
        size="xs"
        w={SHARE_INPUT_WIDTH}
        aria-label={`${label} min share`}
        suffix="%"
        min={0}
        max={PERCENT}
        disabled={percents.rest}
        value={percents.rest ? '' : percents.min}
        onChange={(value) => writeShare({ ...percents, min: percentValue(value), max: Math.max(percents.max, percentValue(value)) })}
      />
      <Text size="xs">to</Text>
      <NumberInput
        size="xs"
        w={SHARE_INPUT_WIDTH}
        aria-label={`${label} max share`}
        suffix="%"
        min={0}
        max={PERCENT}
        disabled={percents.rest}
        value={percents.rest ? '' : percents.max}
        onChange={(value) => writeShare({ ...percents, max: percentValue(value), min: Math.min(percents.min, percentValue(value)) })}
      />
      <ActionIcon size="sm" variant="subtle" color="gray" aria-label={`Remove ${slotId} from ${planId}`} onClick={() => onEdit((model) => removePlacement(model, planId, placementIndex))}>
        <IconX size={14} />
      </ActionIcon>
    </Group>
  );
}

interface ArchetypeCardProps {
  planId: string;
  model: SlotLibraryModel;
  npcPlans: NpcPlanVocabulary;
  onEdit: Edit;
}

function ArchetypeCard({ planId, model, npcPlans, onEdit }: ArchetypeCardProps) {
  const [dropping, setDropping] = useState(false);
  const placements = placementsOf(model, planId)?.placements ?? [];
  const placedIds = new Set(placements.map((placement) => placement.slot));
  const unplaced = model.slotsFile.records.filter((slot) => slot.id !== '' && !placedIds.has(slot.id));
  const sums = shareSums(model, planId, npcPlans);
  const problems = archetypeProblems(model, planId, npcPlans);
  const place = (slotId: string) => onEdit((draft) => placeSlot(draft, planId, slotId));
  return (
    <Paper
      withBorder
      p="sm"
      aria-label={`Archetype ${planId}`}
      style={dropping ? { outline: '2px dashed var(--mantine-color-blue-filled)' } : undefined}
      onDragOver={(event: DragEvent<HTMLDivElement>) => {
        if (event.dataTransfer.types.includes(SLOT_DRAG_TYPE)) {
          event.preventDefault();
          setDropping(true);
        }
      }}
      onDragLeave={() => setDropping(false)}
      onDrop={(event: DragEvent<HTMLDivElement>) => {
        setDropping(false);
        const slotId = event.dataTransfer.getData(SLOT_DRAG_TYPE);
        if (slotId !== '') {
          event.preventDefault();
          place(slotId);
        }
      }}
    >
      <Stack gap="xs">
        <Text fw={700} title={planId}>
          {planName(planId, npcPlans)}
        </Text>
        {placements.map((placement, placementIndex) => (
          <PlacementRow
            key={`${placement.slot}-${placementIndex}`}
            planId={planId}
            placementIndex={placementIndex}
            slotId={placement.slot}
            share={placement.share}
            npcPlans={npcPlans}
            onEdit={onEdit}
          />
        ))}
        <Select
          size="xs"
          placeholder="Add slot"
          aria-label={`Add slot to ${planId}`}
          searchable
          data={unplaced.map((slot) => ({ value: slot.id, label: humanise(slot.id) }))}
          value={null}
          onChange={(slotId) => {
            if (slotId) {
              place(slotId);
            }
          }}
        />
        <Text size="xs" aria-label={`${planId} share total`}>
          {placements.length === 0 ? 'No slots' : `Shares ${sums.min}% to ${sums.max}%${sums.rest ? ' plus the rest' : ''}`}
        </Text>
        {problems.map((found) => (
          <Text key={found} size="xs" c="red">
            {found}
          </Text>
        ))}
      </Stack>
    </Paper>
  );
}

interface SlotLibraryWorkspaceProps {
  model: SlotLibraryModel;
  npcPlans: NpcPlanVocabulary;
  onEdit: Edit;
}

function SlotLibraryWorkspace({ model, npcPlans, onEdit }: SlotLibraryWorkspaceProps) {
  const [search, setSearch] = useState('');
  const shipBuildsById = useMemo(() => new Map(model.shipBuilds.map((build) => [build.id, build])), [model.shipBuilds]);
  const query = search.trim().toLowerCase();
  const slots = model.slotsFile.records.filter((slot) => slot.id !== '' && (query === '' || slot.id.includes(query) || humanise(slot.id).toLowerCase().includes(query)));
  return (
    <Group align="stretch" gap={0} wrap="nowrap" style={FILL}>
      <Stack w={LIBRARY_WIDTH} gap="xs" p="sm" style={{ minHeight: 0 }}>
        <TextInput size="xs" placeholder="Search slots" aria-label="Search slots" value={search} onChange={(event) => setSearch(event.currentTarget.value)} />
        <ScrollArea style={FILL}>
          <Stack gap="xs" aria-label="Slot library">
            {slots.map((slot) => (
              <LibrarySlot key={slot.id} slot={slot} model={model} npcPlans={npcPlans} shipBuildsById={shipBuildsById} />
            ))}
          </Stack>
        </ScrollArea>
      </Stack>
      <Divider orientation="vertical" />
      <ScrollArea style={FILL}>
        <SimpleGrid cols={{ base: 1, md: 2, xl: 3 }} p="sm">
          {archetypeIds(model).map((planId) => (
            <ArchetypeCard key={planId} planId={planId} model={model} npcPlans={npcPlans} onEdit={onEdit} />
          ))}
        </SimpleGrid>
      </ScrollArea>
    </Group>
  );
}

function SlotLibraryDocument({ npcPlans }: { npcPlans: NpcPlanVocabulary }) {
  const queryClient = useQueryClient();
  const document = useDataDocument<SlotLibraryModel>({
    key: 'npc-slots',
    noun: 'slot',
    fileNames: SLOT_LIBRARY_RESOURCES,
    parse: parseSlotLibrary,
    serialize: serializeSlotLibrary,
    validate: (model) => blockingProblems(model, npcPlans),
    warnings: (model) => libraryProblems(model, npcPlans),
    savedMessage: () => {
      void queryClient.invalidateQueries({ queryKey: ['npcPlansFiles'] });
      return 'Saved the slot placements';
    },
  });
  return (
    <Stack h="100%" gap={0}>
      <Box px="md" py="xs">
        <DataToolbar document={document} />
      </Box>
      <Divider />
      <DocumentState state={document.state} onRetry={() => void document.reload()}>
        {(model) => <SlotLibraryWorkspace model={model} npcPlans={npcPlans} onEdit={(recipe) => document.update((draft) => recipe(draft as SlotLibraryModel))} />}
      </DocumentState>
    </Stack>
  );
}

export function NpcSlotsPage() {
  const vocabulary = useVocabulary();
  if (vocabulary.isError) {
    return (
      <Alert m="md" color="red" icon={<IconAlertTriangle />} title="Could not load editor_vocabulary.json">
        {vocabulary.error.message}
      </Alert>
    );
  }
  if (!vocabulary.data) {
    return (
      <Center h="100%">
        <Loader />
      </Center>
    );
  }
  return <SlotLibraryDocument npcPlans={vocabulary.data.npcPlans} />;
}
