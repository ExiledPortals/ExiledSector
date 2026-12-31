import { Box, Group, Paper, Stack, Text, Tooltip } from '@mantine/core';
import { useState, type ReactNode } from 'react';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import type { BuildaroundEdits } from './BuildaroundGrants.tsx';
import { slotBuilds, type BuildPlanFacts } from './model/facts.ts';
import type { PlanCheckContext } from './model/checkProblems.ts';
import { archetypesUsing, slotsUsingBuildaround, type PlacementEdit, type PlacementsModel } from './model/placements.ts';
import { issuesOf, type PlanIssue } from './model/planChecks.ts';
import { planName, slotName } from './model/planNames.ts';
import { slotBuildarounds, weightOf, type BuildPlan, type PlanSlot, type ShipBuild, type WeightedEntry } from './model/plans.ts';
import { columnShare, shipColumns, wantedMainGroup, type GeneratedFleet, type ShownShip, type SlotHullFacts } from './model/sampleFleets.ts';
import { buildOverview, sharePercentText, shipBuildDetails, slotExtraDetails, slotMainGroup, type SlotDetail } from './model/slotText.ts';
import { AddSlotSelect } from './PlanCards.tsx';
import { ShareEditor } from './ShareEditor.tsx';
import { ShipCard } from './ShipCard.tsx';
import { groupColour } from './slotDisplay.ts';
import { SlotBuildaround } from './SlotBuildaround.tsx';
import { slotDropHandlers } from './slotDrop.ts';
import type { SlotHullsState } from './usePlanSamples.ts';
import { InlineWarnings } from './Warnings.tsx';

const COLUMN_WIDTH = 380;
const COLOUR_EDGE = 4;
const NOTE_WIDTH = 360;
const UNSLOTTED = 'unslotted';
const ADD_SLOT = 'add';
const DROP_OUTLINE = { outline: '2px dashed var(--mantine-color-blue-filled)' };

function DetailLines({ details, label }: { details: readonly SlotDetail[]; label: string }) {
  if (details.length === 0) {
    return null;
  }
  return (
    <Stack gap={0} aria-label={label}>
      {details.map((detail) => (
        <Text key={detail.label} size="xs" lh={1.5}>
          <Text span inherit c="dimmed">
            {detail.label}:
          </Text>{' '}
          {detail.text}
        </Text>
      ))}
    </Stack>
  );
}

function ShipBuildLines({ slotId, build, npcPlans, facts }: { slotId: string; build: ShipBuild; npcPlans: NpcPlanVocabulary; facts: BuildPlanFacts | null }) {
  return (
    <Stack gap={0} aria-label={`${slotId} Ship Build ${build.id}`} pl="xs" style={{ borderLeft: `2px solid var(--mantine-color-${groupColour(build.main)}-light)` }}>
      <Text size="xs" lh={1.5}>
        <Text span inherit c="dimmed">
          Ship Build:
        </Text>{' '}
        <Text span inherit fw={600}>
          {build.id}
        </Text>
        , {buildOverview(build, npcPlans)}
      </Text>
      <DetailLines details={shipBuildDetails(build, facts)} label={`${slotId} ${build.id} summary`} />
    </Stack>
  );
}

function hullsNote(hullFacts: SlotHullFacts) {
  return (
    <Stack gap={2}>
      <Text size="xs" fw={600}>
        Qualifying
      </Text>
      <Text size="xs">{hullFacts.qualifying.length === 0 ? 'none' : hullFacts.qualifying.map((hull) => hull.name).join(', ')}</Text>
      {hullFacts.failing.length > 0 ? (
        <>
          <Text size="xs" fw={600}>
            Turned away by the buildaround
          </Text>
          {hullFacts.failing.map((hull) => (
            <Text key={hull.id} size="xs">
              {hull.name}: {hull.reason}
            </Text>
          ))}
        </>
      ) : null}
    </Stack>
  );
}

function QualifyingHulls({ slotId, slotHulls }: { slotId: string; slotHulls: SlotHullsState | null }) {
  if (slotHulls === null) {
    return null;
  }
  if (slotHulls.status !== 'done') {
    return (
      <Text size="xs" c="dimmed" aria-label={`${slotId} hulls`}>
        {slotHulls.status === 'loading' ? 'Checking hulls...' : slotHulls.note}
      </Text>
    );
  }
  const hullFacts = slotHulls.result.slots.find((slot) => slot.slot === slotId);
  if (!hullFacts) {
    return null;
  }
  const count = hullFacts.qualifying.length;
  return (
    <Tooltip label={hullsNote(hullFacts)} multiline maw={NOTE_WIDTH}>
      <Text size="xs" c={count === 0 ? 'orange' : undefined} aria-label={`${slotId} hulls`} td="underline dotted" w="fit-content">
        {count} of {hullFacts.admitted} hulls qualify
      </Text>
    </Tooltip>
  );
}

function SlotNote({ note }: { note: string }) {
  if (note === '') {
    return null;
  }
  return (
    <Tooltip label={note} multiline maw={NOTE_WIDTH}>
      <Text size="xs" fs="italic" c="dimmed" lineClamp={1} aria-label="Slot note">
        {note}
      </Text>
    </Tooltip>
  );
}

interface ColumnFrameProps {
  label: string;
  colour: string;
  header: ReactNode;
  ships: readonly ShownShip[];
  wantedMain: (shown: ShownShip) => string | null;
  slotNames: ReadonlyMap<string, string>;
}

function ColumnFrame({ label, colour, header, ships, wantedMain, slotNames }: ColumnFrameProps) {
  return (
    <Stack gap="xs" w={COLUMN_WIDTH} miw={COLUMN_WIDTH} aria-label={label}>
      <Paper withBorder p="sm" style={{ borderTop: `${COLOUR_EDGE}px solid var(--mantine-color-${colour}-filled)` }}>
        {header}
      </Paper>
      {ships.map((shown) => (
        <ShipCard key={shown.key} ship={shown.ship} seed={shown.seed} content={shown.content} wantedMain={wantedMain(shown)} slotNames={slotNames} />
      ))}
    </Stack>
  );
}

function weightShareOf(entry: WeightedEntry, entries: readonly WeightedEntry[]): number {
  const total = entries.reduce((sum, weighted) => sum + weightOf(weighted), 0);
  return total > 0 ? weightOf(entry) / total : 0;
}

interface SlotHeaderProps {
  plan: BuildPlan;
  slot: PlanSlot;
  slotIndex: number;
  builds: readonly ShipBuild[];
  issues: readonly PlanIssue[];
  context: PlanCheckContext;
  skillTypeIcons: ReadonlyMap<string, string>;
  facts: BuildPlanFacts | null;
  slotHulls: SlotHullsState | null;
  actualShare: number | null;
  model: PlacementsModel;
  onEdit: PlacementEdit;
  buildaroundEdits: BuildaroundEdits;
}

function SlotHeader({ plan, slot, slotIndex, builds, issues, context, skillTypeIcons, facts, slotHulls, actualShare, model, onEdit, buildaroundEdits }: SlotHeaderProps) {
  const { npcPlans } = context;
  const otherArchetypes = archetypesUsing(model, slot.slot).filter((otherPlanId) => otherPlanId !== plan.id);
  const helperBuildarounds = slotHulls?.status === 'done' ? (slotHulls.result.slots.find((hullFacts) => hullFacts.slot === slot.slot)?.buildarounds ?? []) : [];
  const weightedBuildarounds = slotBuildarounds(slot);
  return (
    <Stack gap={6}>
      <Group gap="xs" justify="space-between" wrap="nowrap" align="flex-start">
        <Group gap="xs" align="baseline">
          <Text fw={700} title={slot.slot}>
            {slotName(slot, slotIndex)}
          </Text>
          {actualShare === null ? null : (
            <Text size="sm" aria-label={`${slot.slot} actual share`}>
              got {sharePercentText(actualShare)}
            </Text>
          )}
        </Group>
        <InlineWarnings problems={issuesOf(issues, slotIndex)} label={`${slot.slot} slot`} />
      </Group>
      <ShareEditor plan={plan} slotIndex={slotIndex} words={npcPlans} onEdit={onEdit} />
      {otherArchetypes.length === 0 ? null : (
        <Text size="xs" c="dimmed" aria-label={`${slot.slot} other archetypes`}>
          Also in {otherArchetypes.map((otherPlanId) => planName(otherPlanId, npcPlans)).join(', ')}
        </Text>
      )}
      <SlotNote note={slot.note} />
      {builds.map((build) => (
        <ShipBuildLines key={build.id} slotId={slot.slot} build={build} npcPlans={npcPlans} facts={facts} />
      ))}
      <DetailLines details={slotExtraDetails(slot, facts)} label={`${slot.slot} slot additions`} />
      {weightedBuildarounds.map((entry) => (
        <SlotBuildaround
          key={entry.id}
          slotId={slot.slot}
          buildaroundId={entry.id}
          weightShare={weightedBuildarounds.length > 1 ? weightShareOf(entry, weightedBuildarounds) : null}
          otherSlotIds={slotsUsingBuildaround(model, entry.id).filter((slotId) => slotId !== slot.slot)}
          buildaround={context.buildarounds.get(entry.id) ?? null}
          npcPlans={npcPlans}
          skillTypeNames={context.skillTypeNames}
          skillTypeIcons={skillTypeIcons}
          facts={facts}
          helperFacts={helperBuildarounds.find((helperFacts) => helperFacts.id === entry.id) ?? null}
          edits={buildaroundEdits}
        />
      ))}
      <QualifyingHulls slotId={slot.slot} slotHulls={slotHulls} />
    </Stack>
  );
}

interface SlotColumnsProps {
  plan: BuildPlan;
  issues: readonly PlanIssue[];
  context: PlanCheckContext;
  skillTypeIcons: ReadonlyMap<string, string>;
  facts: BuildPlanFacts | null;
  slotHulls: SlotHullsState | null;
  fleets: readonly GeneratedFleet[];
  model: PlacementsModel;
  onEdit: PlacementEdit;
  buildaroundEdits: BuildaroundEdits;
}

function AddSlotColumn({ planId, model, onEdit }: { planId: string; model: PlacementsModel; onEdit: PlacementEdit }) {
  const [dropping, setDropping] = useState(false);
  return (
    <Stack gap="xs" w={COLUMN_WIDTH} miw={COLUMN_WIDTH} aria-label={`Slot ${ADD_SLOT}`}>
      <Paper withBorder p="sm" style={dropping ? DROP_OUTLINE : undefined} {...slotDropHandlers(planId, onEdit, setDropping)}>
        <AddSlotSelect planId={planId} model={model} onEdit={onEdit} />
      </Paper>
    </Stack>
  );
}

export function SlotColumns({ plan, issues, context, skillTypeIcons, facts, slotHulls, fleets, model, onEdit, buildaroundEdits }: SlotColumnsProps) {
  const columns = shipColumns(
    fleets,
    plan.slots.map((slot) => slot.slot),
  );
  const slotNames = new Map(plan.slots.map((slot, slotIndex) => [slot.slot, slotName(slot, slotIndex)]));
  const buildsBySlot = new Map(plan.slots.map((slot) => [slot.slot, slotBuilds(slot, context.shipBuilds)]));
  const generated = fleets.length > 0;
  return (
    <Box aria-label="Slot columns" style={{ display: 'flex', gap: 'var(--mantine-spacing-sm)', overflowX: 'auto', alignItems: 'flex-start' }} px="md" pb="md">
      {plan.slots.map((slot, slotIndex) => {
        const builds = buildsBySlot.get(slot.slot) ?? [];
        const ships = columns.bySlot.get(slot.slot) ?? [];
        return (
          <ColumnFrame
            key={slotIndex}
            label={`Slot ${slot.slot}`}
            colour={groupColour(slotMainGroup(builds))}
            ships={ships}
            wantedMain={(shown) => wantedMainGroup(shown.ship, builds)}
            slotNames={slotNames}
            header={
              <SlotHeader
                plan={plan}
                slot={slot}
                slotIndex={slotIndex}
                builds={builds}
                issues={issues}
                context={context}
                skillTypeIcons={skillTypeIcons}
                facts={facts}
                slotHulls={slotHulls}
                actualShare={generated ? columnShare(ships, columns.totalDp) : null}
                model={model}
                onEdit={onEdit}
                buildaroundEdits={buildaroundEdits}
              />
            }
          />
        );
      })}
      <AddSlotColumn planId={plan.id} model={model} onEdit={onEdit} />
      <ColumnFrame
        label={`Slot ${UNSLOTTED}`}
        colour="gray"
        ships={columns.unslotted}
        wantedMain={() => null}
        slotNames={slotNames}
        header={
          <Group gap="xs" align="baseline">
            <Text fw={700}>Unslotted</Text>
            {generated ? (
              <Text size="sm" c="dimmed" aria-label="Unslotted share">
                {columns.unslotted.length} {columns.unslotted.length === 1 ? 'ship' : 'ships'}, {sharePercentText(columnShare(columns.unslotted, columns.totalDp))} of DP
              </Text>
            ) : null}
          </Group>
        }
      />
    </Box>
  );
}
