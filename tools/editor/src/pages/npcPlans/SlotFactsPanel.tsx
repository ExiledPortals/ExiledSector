import { Badge, Group, Stack, Table, Text, Title } from '@mantine/core';
import type { BuildPlanFacts, HullFacts, SlotFacts } from './model/facts.ts';
import { groupColour } from './slotDisplay.ts';

const SIZE_LETTERS: Record<string, string> = { SMALL: 'S', MEDIUM: 'M', LARGE: 'L' };
const HULL_SIZE_NAMES: Record<string, string> = { FRIGATE: 'frigate', DESTROYER: 'destroyer', CRUISER: 'cruiser', CAPITAL_SHIP: 'capital' };
const NO_SHIELD = 'NONE';
const PHASE_SHIELD = 'PHASE';
const PERCENT = 100;

function slotSummary(hull: HullFacts): string {
  const slots = hull.slots.map((slot) => `${slot.count}${SIZE_LETTERS[slot.size] ?? slot.size} ${slot.type.toLowerCase()}`);
  return slots.length > 0 ? slots.join(', ') : 'no weapon slots';
}

function defenceText(hull: HullFacts): string {
  if (hull.phase || hull.shield === PHASE_SHIELD) {
    return 'phase';
  }
  return hull.shield === NO_SHIELD || hull.shield === '' ? 'no shield' : `${hull.shield.toLowerCase()} shield`;
}

function builtInText(hull: HullFacts, facts: BuildPlanFacts): string {
  const weapons = hull.builtInWeapons.map((weaponId) => facts.weapons[weaponId]?.name ?? weaponId);
  const wings = hull.builtInWings.map((wingId) => facts.wings[wingId]?.name ?? wingId);
  return [...new Set([...weapons, ...wings])].join(', ');
}

function HullTable({ hullIds, facts, main }: { hullIds: readonly string[]; facts: BuildPlanFacts; main: string }) {
  if (hullIds.length === 0) {
    return (
      <Text size="xs" c="orange">
        No hull these factions know fits this slot.
      </Text>
    );
  }
  return (
    <Table withRowBorders={false} verticalSpacing={2} horizontalSpacing={6} fz="xs" aria-label="Fitting hulls">
      <Table.Thead>
        <Table.Tr>
          <Table.Th>Hull</Table.Th>
          <Table.Th>Size</Table.Th>
          <Table.Th>Main share</Table.Th>
          <Table.Th>Defence</Table.Th>
          <Table.Th>Bays</Table.Th>
          <Table.Th>Slots</Table.Th>
          <Table.Th>Built in</Table.Th>
        </Table.Tr>
      </Table.Thead>
      <Table.Tbody>
        {hullIds.map((hullId) => {
          const hull = facts.hulls[hullId];
          if (!hull) {
            return null;
          }
          return (
            <Table.Tr key={hullId}>
              <Table.Td>{hull.name}</Table.Td>
              <Table.Td>{HULL_SIZE_NAMES[hull.size] ?? hull.size}</Table.Td>
              <Table.Td>{Math.round((hull.groupShares[main] ?? 0) * PERCENT)}%</Table.Td>
              <Table.Td>{defenceText(hull)}</Table.Td>
              <Table.Td>{hull.bays > 0 ? hull.bays : ''}</Table.Td>
              <Table.Td>{slotSummary(hull)}</Table.Td>
              <Table.Td>{builtInText(hull, facts)}</Table.Td>
            </Table.Tr>
          );
        })}
      </Table.Tbody>
    </Table>
  );
}

function GroupOptions({ group, ids, facts }: { group: string; ids: readonly string[]; facts: BuildPlanFacts }) {
  const named = ids.map((id) => {
    const weapon = facts.weapons[id];
    if (weapon) {
      return { id, text: `${weapon.name} (${SIZE_LETTERS[weapon.size] ?? weapon.size}, ${weapon.range}${weapon.pointDefense ? ', PD' : ''})` };
    }
    const wing = facts.wings[id];
    return { id, text: wing ? `${wing.name} (${wing.role.toLowerCase()})` : id };
  });
  return (
    <Stack gap={4}>
      <Group gap={6}>
        <Badge size="sm" color={groupColour(group)} variant="light">
          {group}
        </Badge>
        <Text size="xs" c={ids.length === 0 ? 'orange' : 'dimmed'}>
          {ids.length === 0 ? 'none known' : `${ids.length} known`}
        </Text>
      </Group>
      {named.length > 0 ? (
        <Text size="xs" lh={1.5}>
          {named.map((entry) => entry.text).join(' - ')}
        </Text>
      ) : null}
    </Stack>
  );
}

interface SlotFactsPanelProps {
  factions: readonly string[];
  main: string;
  slotFacts: SlotFacts | null;
  facts: BuildPlanFacts | null;
  note: string | null;
}

export function SlotFactsPanel({ factions, main, slotFacts, facts, note }: SlotFactsPanelProps) {
  return (
    <Stack gap="xs" aria-label="Slot hulls and weapons">
      <Title order={6}>Hulls and weapons of {factions.length > 0 ? factions.join(', ') : 'no faction'}</Title>
      {!facts || !slotFacts ? (
        <Text size="xs" c="dimmed">
          {factions.length === 0 ? 'The plan names no faction, so there is nothing to check.' : (note ?? 'Checking hulls and weapons...')}
        </Text>
      ) : (
        <>
          <HullTable hullIds={slotFacts.hulls} facts={facts} main={main} />
          {Object.entries(slotFacts.groups).map(([group, ids]) => (
            <GroupOptions key={group} group={group} ids={ids} facts={facts} />
          ))}
        </>
      )}
    </Stack>
  );
}
