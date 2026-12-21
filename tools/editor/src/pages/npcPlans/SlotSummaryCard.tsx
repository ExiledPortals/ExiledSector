import { Badge, Group, Paper, Stack, Text, Tooltip, UnstyledButton } from '@mantine/core';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import type { BuildPlanFacts, HullFacts, SlotFacts } from './model/facts.ts';
import { gameHullSizeName, groupName, groupNoun, slotName } from './model/planNames.ts';
import type { PlanSlot } from './model/plans.ts';
import { fittingHulls, shareText, slotSummary } from './model/slotText.ts';
import { groupColour } from './slotDisplay.ts';
import { InlineWarnings } from './Warnings.tsx';

const SIZE_LETTERS: Record<string, string> = { SMALL: 'S', MEDIUM: 'M', LARGE: 'L' };
const NO_SHIELD = 'NONE';
const PHASE_SHIELD = 'PHASE';
const STRIKECRAFT_GROUP = 'strikecraft';
const PERCENT = 100;
const SELECTED_BORDER = 2;
const COLOUR_EDGE = 4;
const HULL_DETAIL_WIDTH = 360;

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
    <Stack gap={4} aria-label={`${slot.slot} fitting hulls`}>
      <Text size="xs" fw={700}>
        Fitting hulls
      </Text>
      {hulls.length === 0 ? (
        <Text size="xs" c="orange">
          None
        </Text>
      ) : (
        <Group gap={4}>
          {hulls.map(({ id }) => {
            const hull = facts.hulls[id];
            if (!hull) {
              return null;
            }
            const fit =
              slot.main === STRIKECRAFT_GROUP
                ? `${hull.bays} bay${hull.bays === 1 ? '' : 's'}`
                : `${Math.round((hull.groupShares[slot.main] ?? 0) * PERCENT)}% ${groupNoun(slot.main)}`;
            return (
              <Tooltip key={id} label={hullDetail(hull, facts)} multiline maw={HULL_DETAIL_WIDTH}>
                <Badge variant="light" color="gray" tt="none" size="md" fw={500}>
                  {hull.name} · {gameHullSizeName(hull.size)} · {fit}
                </Badge>
              </Tooltip>
            );
          })}
        </Group>
      )}
    </Stack>
  );
}

function KnownGear({ slotFacts, facts }: { slotFacts: SlotFacts; facts: BuildPlanFacts }) {
  return (
    <Stack gap={4}>
      <Text size="xs" fw={700}>
        Known weapons and wings
      </Text>
      {Object.entries(slotFacts.groups).map(([group, ids]) => (
        <Text key={group} size="xs" lh={1.5}>
          <Text span inherit fw={600} c={`${groupColour(group)}.4`}>
            {groupName(group)}:
          </Text>{' '}
          {ids.length === 0 ? (
            <Text span inherit c="orange">
              none known
            </Text>
          ) : (
            gearNames(ids, facts).join(', ')
          )}
        </Text>
      ))}
    </Stack>
  );
}

interface SlotSummaryCardProps {
  slot: PlanSlot;
  slotIndex: number;
  npcPlans: NpcPlanVocabulary;
  warnings: readonly string[];
  slotFacts: SlotFacts | null;
  facts: BuildPlanFacts | null;
  factsStatus: string;
  selected: boolean;
  onSelect: () => void;
}

export function SlotSummaryCard({ slot, slotIndex, npcPlans, warnings, slotFacts, facts, factsStatus, selected, onSelect }: SlotSummaryCardProps) {
  const colour = groupColour(slot.main);
  return (
    <UnstyledButton onClick={onSelect} aria-label={`Select slot ${slot.slot}`} aria-pressed={selected} w="100%">
      <Paper
        withBorder
        p="sm"
        style={{
          borderLeft: `${COLOUR_EDGE}px solid var(--mantine-color-${colour}-filled)`,
          outline: selected ? `${SELECTED_BORDER}px solid var(--mantine-color-${colour}-filled)` : undefined,
        }}
      >
        <Stack gap="xs">
          <Group justify="space-between" wrap="nowrap">
            <Text fw={700} title={slot.slot}>
              {slotName(slot, slotIndex)}
            </Text>
            <Text size="sm" c="dimmed">
              {shareText(slot.share, npcPlans.restShare)} of the fleet
            </Text>
          </Group>
          <InlineWarnings warnings={warnings} label={`${slot.slot} slot`} />
          <Text size="sm" aria-label={`${slot.slot} summary`}>
            {slotSummary(slot, npcPlans, facts)}
          </Text>
          {slot.note === '' ? null : (
            <Text size="xs" fs="italic">
              {slot.note}
            </Text>
          )}
          {facts && slotFacts ? (
            <>
              <FittingHulls slot={slot} slotFacts={slotFacts} facts={facts} />
              <KnownGear slotFacts={slotFacts} facts={facts} />
            </>
          ) : (
            <Text size="xs" c="dimmed">
              {factsStatus}
            </Text>
          )}
        </Stack>
      </Paper>
    </UnstyledButton>
  );
}
