import { Anchor, Group, Paper, ScrollArea, Select, SimpleGrid, Stack, Text } from '@mantine/core';
import { useState } from 'react';
import type { BuildPlanFacts } from './model/facts.ts';
import { placementsOf, placeSlot, shareTotals, shareTotalsText, type PlacementEdit, type PlacementsModel } from './model/placements.ts';
import { issuesOf, type PlanCheckContext, type PlanIssue } from './model/planChecks.ts';
import { humanise, planFactionsText, planName } from './model/planNames.ts';
import type { BuildPlan } from './model/plans.ts';
import { ArchetypeSettings, type ArchetypeEdits } from './ArchetypeSettings.tsx';
import { SlotBars } from './SlotBars.tsx';
import { slotDropHandlers } from './slotDrop.ts';
import { InlineWarnings, WarningCount } from './Warnings.tsx';

const DROP_OUTLINE = { outline: '2px dashed var(--mantine-color-blue-filled)' };

export interface PlanCardView {
  plan: BuildPlan;
  factions: readonly string[];
  issues: PlanIssue[];
}

interface AddSlotProps {
  planId: string;
  model: PlacementsModel;
  onEdit: PlacementEdit;
}

export function AddSlotSelect({ planId, model, onEdit }: AddSlotProps) {
  const placedIds = new Set((placementsOf(model, planId)?.placements ?? []).map((placement) => placement.slot));
  const unplaced = model.slotsFile.records.filter((slot) => slot.id !== '' && !placedIds.has(slot.id));
  return (
    <Select
      size="xs"
      placeholder="Add slot"
      aria-label={`Add slot to ${planId}`}
      searchable
      data={unplaced.map((slot) => ({ value: slot.id, label: humanise(slot.id) }))}
      value={null}
      onChange={(slotId) => {
        if (slotId) {
          onEdit((draft) => placeSlot(draft, planId, slotId));
        }
      }}
    />
  );
}


interface PlanCardProps {
  card: PlanCardView;
  context: PlanCheckContext;
  facts: BuildPlanFacts | null;
  model: PlacementsModel;
  onEdit: PlacementEdit;
  archetypeEdits: ArchetypeEdits;
  onOpen: (planId: string) => void;
}

function PlanCard({ card, context, facts, model, onEdit, archetypeEdits, onOpen }: PlanCardProps) {
  const [dropping, setDropping] = useState(false);
  const { plan, factions, issues } = card;
  const elitePlan = context.elitePlans.get(plan.id);
  const placements = placementsOf(model, plan.id)?.placements ?? [];
  return (
    <Paper withBorder p="sm" aria-label={`Plan ${plan.id}`} style={dropping ? DROP_OUTLINE : undefined} {...slotDropHandlers(plan.id, onEdit, setDropping)}>
      <Stack gap="xs">
        <Group gap="xs" align="center">
          <Anchor component="button" fw={700} title={plan.id} aria-label={`Open ${plan.id}`} onClick={() => onOpen(plan.id)}>
            {planName(plan.id, context.npcPlans)}
          </Anchor>
          {elitePlan ? <ArchetypeSettings elitePlan={elitePlan} edits={archetypeEdits} /> : null}
          {archetypeEdits.techPlacement ? (
            <Text size="sm" c="dimmed">
              {planFactionsText(facts, factions)}
            </Text>
          ) : null}
          <WarningCount problems={issues} label={plan.id} />
        </Group>
        <InlineWarnings problems={issuesOf(issues, null)} label={`${plan.id} plan`} />
        <SlotBars plan={plan} issues={issues} npcPlans={context.npcPlans} shipBuilds={context.shipBuilds} onEdit={onEdit} />
        <Group gap="sm" wrap="nowrap">
          <AddSlotSelect planId={plan.id} model={model} onEdit={onEdit} />
          <Text size="xs" aria-label={`${plan.id} share total`}>
            {shareTotalsText(shareTotals(model, plan.id, context.npcPlans), placements.length)}
          </Text>
        </Group>
      </Stack>
    </Paper>
  );
}

interface PlanCardsProps {
  cards: readonly PlanCardView[];
  context: PlanCheckContext;
  facts: BuildPlanFacts | null;
  model: PlacementsModel;
  onEdit: PlacementEdit;
  archetypeEdits: ArchetypeEdits;
  onOpen: (planId: string) => void;
}

export function PlanCards({ cards, ...cardProps }: PlanCardsProps) {
  return (
    <ScrollArea h="100%">
      <SimpleGrid cols={{ base: 1, xl: 2 }} spacing="sm" p="md" aria-label="Build plans">
        {cards.map((card) => (
          <PlanCard key={card.plan.id} card={card} {...cardProps} />
        ))}
      </SimpleGrid>
    </ScrollArea>
  );
}
