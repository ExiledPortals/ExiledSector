import { ActionIcon, Alert, Box, Button, Divider, Group, ScrollArea, Stack, Text, Title, Tooltip } from '@mantine/core';
import { IconAlertTriangle, IconArrowDown, IconArrowLeft, IconArrowUp, IconCopy, IconPlus, IconX } from '@tabler/icons-react';
import { CommitTextInput } from '../../shared/CommitInputs.tsx';
import { FIELD_INFO } from './fieldInfo.ts';
import { FieldLabel } from './FieldLabel.tsx';
import { FleetMakeupBar } from './FleetMakeupBar.tsx';
import { slotFacts, type BuildPlanFacts } from './model/facts.ts';
import { issueMessages, type PlanIssue } from './model/planChecks.ts';
import { factionNames, planName, slotName } from './model/planNames.ts';
import type { BuildPlan, PlanSlot } from './model/plans.ts';
import type { SlotOptions } from './model/slotOptions.ts';
import { SlotEditor } from './SlotEditor.tsx';
import { SlotSummaryCard } from './SlotSummaryCard.tsx';

const PLAN_ID_WIDTH = 280;
const COLUMN = { flex: 1, minWidth: 0 };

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

function factsStatus(factions: readonly string[], facts: BuildPlanFacts | null, factsNote: string | null): string {
  if (factions.length === 0) {
    return 'The plan names no faction, so there are no hulls or weapons to list.';
  }
  return facts ? 'No hull facts for this slot yet.' : (factsNote ?? 'Checking hulls and weapons...');
}

function SlotButtons({ slotIndex, slotCount, edits }: { slotIndex: number; slotCount: number; edits: PlanEdits }) {
  return (
    <Group gap={2} wrap="nowrap">
      <Tooltip label="Move slot up">
        <ActionIcon variant="subtle" color="gray" disabled={slotIndex === 0} onClick={() => edits.moveSlot(slotIndex, slotIndex - 1)} aria-label="Move slot up">
          <IconArrowUp size={16} />
        </ActionIcon>
      </Tooltip>
      <Tooltip label="Move slot down">
        <ActionIcon
          variant="subtle"
          color="gray"
          disabled={slotIndex === slotCount - 1}
          onClick={() => edits.moveSlot(slotIndex, slotIndex + 1)}
          aria-label="Move slot down"
        >
          <IconArrowDown size={16} />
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
  );
}

export function PlanDetail({ plan, factions, issues, selectedSlotIndex, options, facts, factsNote, edits, onSelectSlot, onBack }: PlanDetailProps) {
  const { npcPlans } = options;
  const planWarnings = issueMessages(issues, null);
  const slotIndex = Math.min(selectedSlotIndex, plan.slots.length - 1);
  const slot = plan.slots[slotIndex];
  const status = factsStatus(factions, facts, factsNote);
  return (
    <Stack h="100%" gap={0} aria-label={`Plan ${plan.id}`}>
      <Stack p="md" gap="xs">
        <Group gap="md" align="end">
          <Button variant="default" size="xs" leftSection={<IconArrowLeft size={14} />} onClick={onBack}>
            All plans
          </Button>
          <Stack gap={0}>
            <Title order={4}>{planName(plan.id, npcPlans, facts)}</Title>
            <Text size="sm" c="dimmed">
              {factions.length > 0 ? factionNames(facts, factions).join(', ') : 'No faction'}
            </Text>
          </Stack>
          <CommitTextInput
            size="xs"
            label={<FieldLabel text="Plan id" info={FIELD_INFO.planId} />}
            w={PLAN_ID_WIDTH}
            ml="auto"
            value={plan.id}
            onCommit={(text) => edits.renamePlan(text.trim())}
          />
        </Group>
        {planWarnings.length > 0 ? (
          <Alert color="orange" icon={<IconAlertTriangle />} p="xs" title="Plan warnings" aria-label="Plan warnings">
            {planWarnings.map((warning) => (
              <div key={warning}>{warning}</div>
            ))}
          </Alert>
        ) : null}
        <FleetMakeupBar slots={plan.slots} restShare={npcPlans.restShare} onSelectSlot={onSelectSlot} />
      </Stack>
      <Divider />
      <Box style={{ display: 'flex', flex: 1, minHeight: 0 }}>
        <ScrollArea style={COLUMN}>
          <Stack p="md" gap="sm" aria-label="Slot summaries">
            {plan.slots.map((planSlot, index) => (
              <SlotSummaryCard
                key={index}
                slot={planSlot}
                slotIndex={index}
                npcPlans={npcPlans}
                warnings={issueMessages(issues, index)}
                slotFacts={slotFacts(facts, plan.id, planSlot.slot)}
                facts={facts}
                factsStatus={status}
                selected={index === slotIndex}
                onSelect={() => onSelectSlot(index)}
              />
            ))}
            <Button variant="default" size="xs" w="fit-content" leftSection={<IconPlus size={14} />} onClick={edits.addSlot}>
              Add slot
            </Button>
          </Stack>
        </ScrollArea>
        <Divider orientation="vertical" />
        <ScrollArea style={COLUMN}>
          {slot ? (
            <Stack p="md" gap="sm" aria-label="Slot editor">
              <Group gap="xs" wrap="nowrap">
                <Title order={5} mr="auto">
                  Edit {slotName(slot, slotIndex)}
                </Title>
                <SlotButtons slotIndex={slotIndex} slotCount={plan.slots.length} edits={edits} />
              </Group>
              <SlotEditor
                key={`${plan.id}#${slotIndex}`}
                slot={slot}
                issues={issueMessages(issues, slotIndex)}
                options={options}
                onEdit={(recipe) => edits.editSlot(slotIndex, recipe)}
              />
            </Stack>
          ) : null}
        </ScrollArea>
      </Box>
    </Stack>
  );
}
