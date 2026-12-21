import { ActionIcon, Anchor, Group, ScrollArea, Stack, Table, Text, Tooltip } from '@mantine/core';
import { IconArrowDown, IconArrowUp, IconCopy, IconX } from '@tabler/icons-react';
import type { BuildPlanFacts } from './model/facts.ts';
import { slotFacts } from './model/facts.ts';
import type { PlanIssue } from './model/planChecks.ts';
import type { BuildPlan } from './model/plans.ts';
import { IssueBadge, SlotCell } from './SlotCell.tsx';

export interface PlanRowView {
  plan: BuildPlan;
  planIndex: number;
  factions: string[];
  issues: PlanIssue[];
}

interface PlanGridProps {
  rows: readonly PlanRowView[];
  planCount: number;
  restShare: string;
  facts: BuildPlanFacts | null;
  onOpen: (planIndex: number, slotIndex: number) => void;
  onMovePlan: (from: number, to: number) => void;
  onCopyPlan: (planIndex: number) => void;
  onRemovePlan: (planIndex: number) => void;
}

function issueMessages(issues: readonly PlanIssue[], slotIndex: number | null): string[] {
  return issues.filter((issue) => issue.slotIndex === slotIndex).map((issue) => issue.message);
}

export function PlanGrid({ rows, planCount, restShare, facts, onOpen, onMovePlan, onCopyPlan, onRemovePlan }: PlanGridProps) {
  const slotColumns = Math.max(1, ...rows.map((row) => row.plan.slots.length));
  return (
    <ScrollArea h="100%">
      <Table withRowBorders verticalSpacing={6} horizontalSpacing="xs" aria-label="Build plans">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>Plan</Table.Th>
            {Array.from({ length: slotColumns }, (_, columnIndex) => (
              <Table.Th key={columnIndex}>Slot {columnIndex + 1}</Table.Th>
            ))}
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {rows.map(({ plan, planIndex, factions, issues }) => (
            <Table.Tr key={planIndex}>
              <Table.Td valign="top" miw={220}>
                <Stack gap={2}>
                  <Group gap={6} wrap="nowrap">
                    <Anchor component="button" size="sm" fw={700} onClick={() => onOpen(planIndex, 0)}>
                      {plan.id || '(no id)'}
                    </Anchor>
                    <IssueBadge issues={issueMessages(issues, null)} label={plan.id} />
                  </Group>
                  <Text size="xs" c="dimmed">
                    {factions.length > 0 ? factions.join(', ') : 'no faction'}
                  </Text>
                  <Group gap={2} wrap="nowrap">
                    <Tooltip label="Move plan up">
                      <ActionIcon size="sm" variant="subtle" color="gray" disabled={planIndex === 0} onClick={() => onMovePlan(planIndex, planIndex - 1)} aria-label={`Move ${plan.id} up`}>
                        <IconArrowUp size={14} />
                      </ActionIcon>
                    </Tooltip>
                    <Tooltip label="Move plan down">
                      <ActionIcon
                        size="sm"
                        variant="subtle"
                        color="gray"
                        disabled={planIndex === planCount - 1}
                        onClick={() => onMovePlan(planIndex, planIndex + 1)}
                        aria-label={`Move ${plan.id} down`}
                      >
                        <IconArrowDown size={14} />
                      </ActionIcon>
                    </Tooltip>
                    <Tooltip label="Copy plan">
                      <ActionIcon size="sm" variant="subtle" color="gray" onClick={() => onCopyPlan(planIndex)} aria-label={`Copy ${plan.id}`}>
                        <IconCopy size={14} />
                      </ActionIcon>
                    </Tooltip>
                    <Tooltip label="Remove plan">
                      <ActionIcon size="sm" variant="subtle" color="red" onClick={() => onRemovePlan(planIndex)} aria-label={`Remove ${plan.id}`}>
                        <IconX size={14} />
                      </ActionIcon>
                    </Tooltip>
                  </Group>
                </Stack>
              </Table.Td>
              {Array.from({ length: slotColumns }, (_, slotIndex) => {
                const slot = plan.slots[slotIndex];
                return (
                  <Table.Td key={slotIndex} valign="top">
                    {slot ? (
                      <SlotCell
                        planId={plan.id}
                        slot={slot}
                        slotIndex={slotIndex}
                        restShare={restShare}
                        issues={issueMessages(issues, slotIndex)}
                        facts={slotFacts(facts, plan.id, slot.slot)}
                        onOpen={() => onOpen(planIndex, slotIndex)}
                      />
                    ) : null}
                  </Table.Td>
                );
              })}
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
    </ScrollArea>
  );
}
