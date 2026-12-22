import { Anchor, Group, Paper, ScrollArea, SimpleGrid, Stack, Text } from '@mantine/core';
import type { BuildPlanFacts } from './model/facts.ts';
import { issuesOf, type PlanCheckContext, type PlanIssue } from './model/planChecks.ts';
import { planFactionsText, planName } from './model/planNames.ts';
import type { BuildPlan } from './model/plans.ts';
import { SlotBars } from './SlotBars.tsx';
import { InlineWarnings, WarningCount } from './Warnings.tsx';

export interface PlanCardView {
  plan: BuildPlan;
  planIndex: number;
  factions: string[];
  anyFaction: boolean;
  issues: PlanIssue[];
}

interface PlanCardProps {
  card: PlanCardView;
  context: PlanCheckContext;
  facts: BuildPlanFacts | null;
  onOpen: (planIndex: number) => void;
}

function PlanCard({ card, context, facts, onOpen }: PlanCardProps) {
  const { plan, planIndex, factions, anyFaction, issues } = card;
  return (
    <Paper withBorder p="sm" aria-label={`Plan ${plan.id}`}>
      <Stack gap="xs">
        <Group gap="xs" align="baseline">
          <Anchor component="button" fw={700} title={plan.id} aria-label={`Open ${plan.id}`} onClick={() => onOpen(planIndex)}>
            {planName(plan.id, context.npcPlans)}
          </Anchor>
          <Text size="sm" c="dimmed">
            {planFactionsText(facts, factions, anyFaction)}
          </Text>
          <WarningCount problems={issues} label={plan.id} />
        </Group>
        <InlineWarnings problems={issuesOf(issues, null)} label={`${plan.id} plan`} />
        <SlotBars plan={plan} issues={issues} npcPlans={context.npcPlans} shipBuilds={context.shipBuilds} facts={facts} onSelectSlot={() => onOpen(planIndex)} />
      </Stack>
    </Paper>
  );
}

interface PlanCardsProps {
  cards: readonly PlanCardView[];
  context: PlanCheckContext;
  facts: BuildPlanFacts | null;
  onOpen: (planIndex: number) => void;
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
