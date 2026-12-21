import { ActionIcon, Anchor, Group, Paper, ScrollArea, SimpleGrid, Stack, Text, Tooltip } from '@mantine/core';
import { IconArrowDown, IconArrowUp, IconCopy, IconX } from '@tabler/icons-react';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { FleetMakeupBar } from './FleetMakeupBar.tsx';
import { slotFacts, type BuildPlanFacts } from './model/facts.ts';
import { issueMessages, type PlanIssue } from './model/planChecks.ts';
import { factionNames, planName } from './model/planNames.ts';
import type { BuildPlan } from './model/plans.ts';
import { SlotLine } from './SlotLine.tsx';
import { InlineWarnings, WarningCount } from './Warnings.tsx';

export interface PlanCardView {
  plan: BuildPlan;
  planIndex: number;
  factions: string[];
  issues: PlanIssue[];
}

interface PlanActions {
  onOpen: (planIndex: number, slotIndex: number) => void;
  onMovePlan: (from: number, to: number) => void;
  onCopyPlan: (planIndex: number) => void;
  onRemovePlan: (planIndex: number) => void;
}

interface PlanCardProps extends PlanActions {
  card: PlanCardView;
  planCount: number;
  npcPlans: NpcPlanVocabulary;
  facts: BuildPlanFacts | null;
}

function PlanCard({ card, planCount, npcPlans, facts, onOpen, onMovePlan, onCopyPlan, onRemovePlan }: PlanCardProps) {
  const { plan, planIndex, factions, issues } = card;
  const name = planName(plan.id, npcPlans, facts);
  return (
    <Paper withBorder p="sm" aria-label={`Plan ${plan.id}`}>
      <Stack gap="xs">
        <Group justify="space-between" wrap="nowrap" align="flex-start">
          <Group gap="xs" align="baseline">
            <Anchor component="button" fw={700} title={plan.id} aria-label={`Open ${plan.id}`} onClick={() => onOpen(planIndex, 0)}>
              {name}
            </Anchor>
            <Text size="sm" c="dimmed">
              {factions.length > 0 ? factionNames(facts, factions).join(', ') : 'No faction'}
            </Text>
            <WarningCount warnings={issues.map((issue) => issue.message)} label={plan.id} />
          </Group>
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
        </Group>
        <InlineWarnings warnings={issueMessages(issues, null)} label={`${plan.id} plan`} />
        <FleetMakeupBar slots={plan.slots} restShare={npcPlans.restShare} onSelectSlot={(slotIndex) => onOpen(planIndex, slotIndex)} />
        <Stack gap={4}>
          {plan.slots.map((slot, slotIndex) => (
            <SlotLine
              key={slotIndex}
              planId={plan.id}
              slot={slot}
              slotIndex={slotIndex}
              npcPlans={npcPlans}
              warnings={issueMessages(issues, slotIndex)}
              slotFacts={slotFacts(facts, plan.id, slot.slot)}
              facts={facts}
              onOpen={() => onOpen(planIndex, slotIndex)}
            />
          ))}
        </Stack>
      </Stack>
    </Paper>
  );
}

interface PlanCardsProps extends PlanActions {
  cards: readonly PlanCardView[];
  planCount: number;
  npcPlans: NpcPlanVocabulary;
  facts: BuildPlanFacts | null;
}

export function PlanCards({ cards, ...cardProps }: PlanCardsProps) {
  return (
    <ScrollArea h="100%">
      <SimpleGrid cols={{ base: 1, xl: 2 }} spacing="sm" p="md" aria-label="Build plans">
        {cards.map((card) => (
          <PlanCard key={card.planIndex} card={card} {...cardProps} />
        ))}
      </SimpleGrid>
    </ScrollArea>
  );
}
