import { ActionIcon, Alert, Button, Divider, Group, Paper, ScrollArea, Stack, Text, Title, Tooltip } from '@mantine/core';
import { IconAlertTriangle, IconArrowLeft, IconArrowRight, IconCopy, IconPlus, IconX } from '@tabler/icons-react';
import { CommitTextInput } from '../../shared/CommitInputs.tsx';
import { slotFacts, type BuildPlanFacts } from './model/facts.ts';
import { parseShare, percent, slotLabel, type PlanIssue, type SlotShare } from './model/planChecks.ts';
import type { BuildPlan, PlanSlot } from './model/plans.ts';
import { SlotCell } from './SlotCell.tsx';
import { SlotEditor, type SlotOptions } from './SlotEditor.tsx';
import { SlotFactsPanel } from './SlotFactsPanel.tsx';

export interface PlanEdits {
  renamePlan: (planId: string) => void;
  editSlot: (slotIndex: number, recipe: (slot: PlanSlot) => void) => void;
  addSlot: () => void;
  copySlot: (slotIndex: number) => void;
  removeSlot: (slotIndex: number) => void;
  moveSlot: (from: number, to: number) => void;
}

interface PlanDetailProps {
  plan: BuildPlan;
  factions: readonly string[];
  issues: readonly PlanIssue[];
  selectedSlotIndex: number;
  options: SlotOptions;
  facts: BuildPlanFacts | null;
  factsNote: string | null;
  edits: PlanEdits;
  onSelectSlot: (slotIndex: number) => void;
  onBack: () => void;
}

function shareSummary(plan: BuildPlan, restShare: string): string {
  const shares = plan.slots.map((slot) => parseShare(slot.share, restShare)).filter((share): share is SlotShare => share !== null);
  const minSum = shares.reduce((sum, share) => sum + share.min, 0);
  const maxSum = shares.reduce((sum, share) => sum + share.max, 0);
  const restSlot = shares.some((share) => share.rest) ? `, one slot takes the ${restShare}` : '';
  return `Minimum shares add up to ${percent(minSum)}, maximum to ${percent(maxSum)}${restSlot}`;
}

function messagesOf(issues: readonly PlanIssue[], slotIndex: number | null): string[] {
  return issues.filter((issue) => issue.slotIndex === slotIndex).map((issue) => issue.message);
}

export function PlanDetail({ plan, factions, issues, selectedSlotIndex, options, facts, factsNote, edits, onSelectSlot, onBack }: PlanDetailProps) {
  const planIssues = messagesOf(issues, null);
  const slotIndex = Math.min(selectedSlotIndex, plan.slots.length - 1);
  const slot = plan.slots[slotIndex];
  return (
    <ScrollArea h="100%">
      <Stack p="md" gap="sm" aria-label={`Plan ${plan.id}`}>
        <Group gap="sm" align="end">
          <Button variant="default" size="xs" leftSection={<IconArrowLeft size={14} />} onClick={onBack}>
            All plans
          </Button>
          <CommitTextInput size="xs" label="Plan id" w={320} value={plan.id} onCommit={(text) => edits.renamePlan(text.trim())} />
          <Text size="sm" c="dimmed">
            {factions.length > 0 ? `Factions: ${factions.join(', ')}` : 'No faction'}
          </Text>
        </Group>
        <Text size="xs" c="dimmed">
          {shareSummary(plan, options.npcPlans.restShare)}
        </Text>
        {planIssues.length > 0 ? (
          <Alert color="orange" icon={<IconAlertTriangle />} p="xs" title="Plan warnings" aria-label="Plan warnings">
            {planIssues.map((issue) => (
              <div key={issue}>{issue}</div>
            ))}
          </Alert>
        ) : null}
        <Group gap="xs" align="start">
          {plan.slots.map((planSlot, index) => (
            <SlotCell
              key={index}
              planId={plan.id}
              slot={planSlot}
              slotIndex={index}
              restShare={options.npcPlans.restShare}
              issues={messagesOf(issues, index)}
              facts={slotFacts(facts, plan.id, planSlot.slot)}
              selected={index === slotIndex}
              onOpen={() => onSelectSlot(index)}
            />
          ))}
          <Button variant="default" size="xs" leftSection={<IconPlus size={14} />} onClick={edits.addSlot}>
            Add slot
          </Button>
        </Group>
        {slot ? (
          <Paper withBorder p="sm">
            <Stack gap="sm">
              <Group gap="xs">
                <Title order={5} mr="auto">
                  Slot {slotLabel(slot, slotIndex)}
                </Title>
                <Tooltip label="Move slot left">
                  <ActionIcon variant="subtle" color="gray" disabled={slotIndex === 0} onClick={() => edits.moveSlot(slotIndex, slotIndex - 1)} aria-label="Move slot left">
                    <IconArrowLeft size={16} />
                  </ActionIcon>
                </Tooltip>
                <Tooltip label="Move slot right">
                  <ActionIcon
                    variant="subtle"
                    color="gray"
                    disabled={slotIndex === plan.slots.length - 1}
                    onClick={() => edits.moveSlot(slotIndex, slotIndex + 1)}
                    aria-label="Move slot right"
                  >
                    <IconArrowRight size={16} />
                  </ActionIcon>
                </Tooltip>
                <Tooltip label="Copy slot">
                  <ActionIcon variant="subtle" color="gray" onClick={() => edits.copySlot(slotIndex)} aria-label="Copy slot">
                    <IconCopy size={16} />
                  </ActionIcon>
                </Tooltip>
                <Tooltip label="Remove slot">
                  <ActionIcon variant="subtle" color="red" onClick={() => edits.removeSlot(slotIndex)} aria-label="Remove slot">
                    <IconX size={16} />
                  </ActionIcon>
                </Tooltip>
              </Group>
              <SlotEditor
                key={`${plan.id}#${slotIndex}`}
                slot={slot}
                issues={messagesOf(issues, slotIndex)}
                options={options}
                onEdit={(recipe) => edits.editSlot(slotIndex, recipe)}
              />
              <Divider />
              <SlotFactsPanel factions={factions} main={slot.main} slotFacts={slotFacts(facts, plan.id, slot.slot)} facts={facts} note={factsNote} />
            </Stack>
          </Paper>
        ) : (
          <Text size="sm" c="dimmed">
            The plan has no slots.
          </Text>
        )}
      </Stack>
    </ScrollArea>
  );
}
