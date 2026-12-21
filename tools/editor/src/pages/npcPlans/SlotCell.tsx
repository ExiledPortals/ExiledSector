import { Badge, Group, Paper, Stack, Text, Tooltip, UnstyledButton } from '@mantine/core';
import { IconAlertTriangle } from '@tabler/icons-react';
import { splitList } from '../../shared/csv.ts';
import type { SlotFacts } from './model/facts.ts';
import { slotLabel } from './model/planChecks.ts';
import type { PlanSlot } from './model/plans.ts';
import { groupColour, shareText } from './slotDisplay.ts';

const CELL_WIDTH = 170;

export function IssueBadge({ issues, label }: { issues: readonly string[]; label: string }) {
  if (issues.length === 0) {
    return null;
  }
  return (
    <Tooltip multiline maw={420} label={issues.map((issue) => <div key={issue}>{issue}</div>)}>
      <Badge size="sm" color="orange" variant="filled" leftSection={<IconAlertTriangle size={11} />} aria-label={`${label} warnings`}>
        {issues.length}
      </Badge>
    </Tooltip>
  );
}

interface SlotCellProps {
  planId: string;
  slot: PlanSlot;
  slotIndex: number;
  restShare: string;
  issues: readonly string[];
  facts: SlotFacts | null;
  selected?: boolean;
  onOpen: () => void;
}

export function SlotCell({ planId, slot, slotIndex, restShare, issues, facts, selected = false, onOpen }: SlotCellProps) {
  const colour = groupColour(slot.main);
  const complement = splitList(slot.complement);
  const label = slotLabel(slot, slotIndex);
  return (
    <UnstyledButton onClick={onOpen} aria-label={`Open ${planId} ${label}`} w={CELL_WIDTH}>
      <Paper
        p={6}
        radius="sm"
        withBorder
        bg={`var(--mantine-color-${colour}-light)`}
        style={{ borderColor: selected ? `var(--mantine-color-${colour}-filled)` : undefined, borderWidth: selected ? 2 : undefined }}
      >
        <Stack gap={2}>
          <Group gap={4} justify="space-between" wrap="nowrap">
            <Text size="xs" fw={700} truncate>
              {label}
            </Text>
            <IssueBadge issues={issues} label={label} />
          </Group>
          <Text size="xs">{shareText(slot.share, restShare)} of DP</Text>
          <Text size="xs" c={`${colour}.4`}>
            {slot.main || 'no main group'}
            {complement.length > 0 ? ` + ${complement.join(', ')}` : ''}
          </Text>
          <Text size="xs" c="dimmed">
            {slot.range || 'no range'} range
            {facts ? ` - ${facts.hulls.length} hull${facts.hulls.length === 1 ? '' : 's'}` : ''}
          </Text>
        </Stack>
      </Paper>
    </UnstyledButton>
  );
}
