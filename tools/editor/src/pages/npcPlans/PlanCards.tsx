import { Anchor, Group, Paper, ScrollArea, SimpleGrid, Stack, Text } from '@mantine/core';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import type { BuildPlanFacts } from './model/facts.ts';
import { issuesOf, type PlanIssue } from './model/planChecks.ts';
import { factionNames, planName } from './model/planNames.ts';
import type { BuildPlan } from './model/plans.ts';
import { SlotBars } from './SlotBars.tsx';
import { InlineWarnings, WarningCount } from './Warnings.tsx';

export interface PlanCardView {
  plan: BuildPlan;
  planIndex: number;
  factions: string[];
  issues: PlanIssue[];
}

interface PlanCardProps {
  card: PlanCardView;
  npcPlans: NpcPlanVocabulary;
  facts: BuildPlanFacts | null;
  onOpen: (planIndex: number) => void;
}

function PlanCard({ card, npcPlans, facts, onOpen }: PlanCardProps) {
  const { plan, planIndex, factions, issues } = card;
  return (
    <Paper withBorder p="sm" aria-label={`Plan ${plan.id}`}>
      <Stack gap="xs">
        <Group gap="xs" align="baseline">
          <Anchor component="button" fw={700} title={plan.id} aria-label={`Open ${plan.id}`} onClick={() => onOpen(planIndex)}>
            {planName(plan.id, npcPlans, facts)}
          </Anchor>
          <Text size="sm" c="dimmed">
            {factions.length > 0 ? factionNames(facts, factions).join(', ') : 'No faction'}
          </Text>
          <WarningCount problems={issues} label={plan.id} />
        </Group>
        <InlineWarnings problems={issuesOf(issues, null)} label={`${plan.id} plan`} />
        <SlotBars plan={plan} issues={issues} npcPlans={npcPlans} facts={facts} onSelectSlot={() => onOpen(planIndex)} />
      </Stack>
    </Paper>
  );
}

interface PlanCardsProps {
  cards: readonly PlanCardView[];
  npcPlans: NpcPlanVocabulary;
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
