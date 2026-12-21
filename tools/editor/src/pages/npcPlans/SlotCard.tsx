import { Badge, Group, Paper, Stack, Text, Tooltip } from '@mantine/core';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import type { BuildPlanFacts, HullFacts, SlotFacts } from './model/facts.ts';
import type { Problem } from './model/planChecks.ts';
import { gameHullSizeName, groupName, groupNoun, slotName } from './model/planNames.ts';
import type { PlanSlot } from './model/plans.ts';
import type { SampleSettings } from './model/sampleFleets.ts';
import { fittingHulls, shareText, slotDetails } from './model/slotText.ts';
import { groupColour } from './slotDisplay.ts';
import { SlotExamples } from './SlotExamples.tsx';
import { InlineWarnings } from './Warnings.tsx';

const SIZE_LETTERS: Record<string, string> = { SMALL: 'S', MEDIUM: 'M', LARGE: 'L' };
const NO_SHIELD = 'NONE';
const PHASE_SHIELD = 'PHASE';
const STRIKECRAFT_GROUP = 'strikecraft';
const PERCENT = 100;
const COLOUR_EDGE = 4;
const DETAIL_WIDTH = 360;
const LISTED_GEAR = 4;

function defenceText(hull: HullFacts): string {
  if (hull.phase || hull.shield === PHASE_SHIELD) {
    return 'Phase cloak';
  }
  return hull.shield === NO_SHIELD || hull.shield === '' ? 'No shield' : `${hull.shield.charAt(0)}${hull.shield.slice(1).toLowerCase()} shield`;
}

function hullDetail(hull: HullFacts, facts: BuildPlanFacts): string {
  const slots = hull.slots.map((slot) => `${slot.count}${SIZE_LETTERS[slot.size] ?? slot.size} ${slot.type.toLowerCase()}`);
  const builtIns = [
    ...new Set([...hull.builtInWeapons.map((weaponId) => facts.weapons[weaponId]?.name ?? weaponId), ...hull.builtInWings.map((wingId) => facts.wings[wingId]?.name ?? wingId)]),
  ];
  return [
    defenceText(hull),
    hull.bays > 0 ? `${hull.bays} fighter bay${hull.bays === 1 ? '' : 's'}` : '',
    slots.length > 0 ? `Slots: ${slots.join(', ')}` : 'No weapon slots',
    builtIns.length > 0 ? `Built in: ${builtIns.join(', ')}` : '',
  ]
    .filter((part) => part !== '')
    .join('. ');
}

function gearNames(ids: readonly string[], facts: BuildPlanFacts): string[] {
  return [...new Set(ids.map((id) => facts.weapons[id]?.name ?? facts.wings[id]?.name ?? id))].sort((first, second) => first.localeCompare(second));
}

function FittingHulls({ slot, slotFacts, facts }: { slot: PlanSlot; slotFacts: SlotFacts; facts: BuildPlanFacts }) {
  const hulls = fittingHulls(slotFacts, facts);
  return (
    <Group gap={4} aria-label={`${slot.slot} fitting hulls`}>
      {hulls.length === 0 ? (
        <Text size="xs" c="orange">
          No hull fits
        </Text>
      ) : (
        hulls.map(({ id }) => {
          const hull = facts.hulls[id];
          if (!hull) {
            return null;
          }
          const fit =
            slot.main === STRIKECRAFT_GROUP
              ? `${hull.bays} bay${hull.bays === 1 ? '' : 's'}`
              : `${Math.round((hull.groupShares[slot.main] ?? 0) * PERCENT)}% ${groupNoun(slot.main)}`;
          return (
            <Tooltip key={id} label={hullDetail(hull, facts)} multiline maw={DETAIL_WIDTH}>
              <Badge variant="light" color="gray" tt="none" size="md" fw={500}>
                {hull.name} · {gameHullSizeName(hull.size)} · {fit}
              </Badge>
            </Tooltip>
          );
        })
      )}
    </Group>
  );
}

function KnownGear({ slot, slotFacts, facts }: { slot: PlanSlot; slotFacts: SlotFacts; facts: BuildPlanFacts }) {
  return (
    <Group gap="xs" aria-label={`${slot.slot} known gear`}>
      {Object.entries(slotFacts.groups).map(([group, ids]) => {
        const names = gearNames(ids, facts);
        const noun = group === STRIKECRAFT_GROUP ? 'wings' : 'weapons';
        const listed = names.length <= LISTED_GEAR ? names.join(', ') : `${names.length} ${noun}`;
        return (
          <Tooltip key={group} label={names.join(', ')} multiline maw={DETAIL_WIDTH} disabled={names.length <= LISTED_GEAR}>
            <Text size="xs">
              <Text span inherit fw={600} c={`${groupColour(group)}.4`}>
                {groupName(group)}:
              </Text>{' '}
              {names.length === 0 ? (
                <Text span inherit c="orange">
                  none known
                </Text>
              ) : (
                listed
              )}
            </Text>
          </Tooltip>
        );
      })}
    </Group>
  );
}

function SlotNote({ note }: { note: string }) {
  if (note === '') {
    return null;
  }
  return (
    <Tooltip label={note} multiline maw={DETAIL_WIDTH}>
      <Text size="xs" fs="italic" c="dimmed" lineClamp={1} aria-label="Slot note">
        {note}
      </Text>
    </Tooltip>
  );
}

interface SlotCardProps {
  planId: string;
  slot: PlanSlot;
  slotIndex: number;
  showNote: boolean;
  npcPlans: NpcPlanVocabulary;
  problems: readonly Problem[];
  slotFacts: SlotFacts | null;
  facts: BuildPlanFacts | null;
  factsStatus: string;
  settings: SampleSettings;
  onSettings: (settings: SampleSettings) => void;
}

export function SlotCard({ planId, slot, slotIndex, showNote, npcPlans, problems, slotFacts, facts, factsStatus, settings, onSettings }: SlotCardProps) {
  return (
    <Paper withBorder p="sm" aria-label={`Slot ${slot.slot}`} style={{ borderLeft: `${COLOUR_EDGE}px solid var(--mantine-color-${groupColour(slot.main)}-filled)` }}>
      <Stack gap={6}>
        <Group gap="xs" justify="space-between" wrap="nowrap">
          <Group gap="xs" align="baseline">
            <Text fw={700} title={slot.slot}>
              {slotName(slot, slotIndex)}
            </Text>
            <Text size="sm" c="dimmed">
              {shareText(slot.share, npcPlans.restShare)}
            </Text>
          </Group>
          <InlineWarnings problems={problems} label={`${slot.slot} slot`} />
        </Group>
        <Stack gap={0} aria-label={`${slot.slot} summary`}>
          {slotDetails(slot, facts).map((detail) => (
            <Text key={detail.label} size="xs" lh={1.5}>
              <Text span inherit c="dimmed">
                {detail.label}:
              </Text>{' '}
              {detail.text}
            </Text>
          ))}
        </Stack>
        {showNote ? <SlotNote note={slot.note} /> : null}
        {facts && slotFacts ? (
          <>
            <FittingHulls slot={slot} slotFacts={slotFacts} facts={facts} />
            <KnownGear slot={slot} slotFacts={slotFacts} facts={facts} />
          </>
        ) : (
          <Text size="xs" c="dimmed">
            {factsStatus}
          </Text>
        )}
        <SlotExamples planId={planId} slot={slot} settings={settings} onSettings={onSettings} />
      </Stack>
    </Paper>
  );
}
