import { Button, Group, ScrollArea, SimpleGrid, Stack, Text, Title } from '@mantine/core';
import { IconArrowLeft } from '@tabler/icons-react';
import { useState } from 'react';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { FleetPanel } from './FleetPanel.tsx';
import { slotFacts, type BuildPlanFacts } from './model/facts.ts';
import { issuesOf, type PlanIssue } from './model/planChecks.ts';
import { factionNames, planName } from './model/planNames.ts';
import type { BuildPlan } from './model/plans.ts';
import { DEFAULT_SEED, type SampleSettings } from './model/sampleFleets.ts';
import { SlotBars } from './SlotBars.tsx';
import { SlotCard } from './SlotCard.tsx';
import { isFileNote } from './model/workspace.ts';
import { InlineWarnings, WarningCount } from './Warnings.tsx';

const DEFAULT_QUALITY = 'FACTION';

interface PlanDetailProps {
  plan: BuildPlan;
  planIndex: number;
  factions: readonly string[];
  fleetTypes: readonly string[];
  issues: readonly PlanIssue[];
  npcPlans: NpcPlanVocabulary;
  facts: BuildPlanFacts | null;
  factsNote: string | null;
  onBack: () => void;
}

function factsStatus(factions: readonly string[], facts: BuildPlanFacts | null, factsNote: string | null): string {
  if (factions.length === 0) {
    return 'The plan names no faction, so there are no hulls or weapons to list.';
  }
  return facts ? 'No hull facts for this slot yet.' : (factsNote ?? 'Checking hulls and weapons...');
}

export function PlanDetail({ plan, planIndex, factions, fleetTypes, issues, npcPlans, facts, factsNote, onBack }: PlanDetailProps) {
  const [settings, setSettings] = useState<SampleSettings>({
    faction: factions[0] ?? '',
    fleetType: fleetTypes[0] ?? '',
    quality: DEFAULT_QUALITY,
    level: null,
    seed: DEFAULT_SEED,
  });
  return (
    <ScrollArea h="100%">
      <Stack p="md" gap="sm" aria-label={`Plan detail ${plan.id}`}>
        <Group gap="sm" align="center">
          <Button size="xs" variant="default" leftSection={<IconArrowLeft size={14} />} onClick={onBack}>
            All plans
          </Button>
          <Title order={4} title={plan.id}>
            {planName(plan.id, npcPlans, facts)}
          </Title>
          <Text size="sm" c="dimmed">
            {factions.length > 0 ? factionNames(facts, factions).join(', ') : 'No faction'}
          </Text>
          <WarningCount problems={issues} label={plan.id} />
        </Group>
        <InlineWarnings problems={issuesOf(issues, null)} label="Plan" />
        <SlotBars plan={plan} issues={issues} npcPlans={npcPlans} facts={facts} />
        <FleetPanel plan={plan} factions={factions} fleetTypes={fleetTypes} npcPlans={npcPlans} facts={facts} settings={settings} onSettings={setSettings} />
        <SimpleGrid cols={{ base: 1, xl: 2 }} spacing="sm">
          {plan.slots.map((slot, slotIndex) => (
            <SlotCard
              key={slotIndex}
              planId={plan.id}
              slot={slot}
              slotIndex={slotIndex}
              showNote={!isFileNote(planIndex, slotIndex)}
              npcPlans={npcPlans}
              problems={issuesOf(issues, slotIndex)}
              slotFacts={slotFacts(facts, plan.id, slot.slot)}
              facts={facts}
              factsStatus={factsStatus(factions, facts, factsNote)}
              settings={settings}
              onSettings={setSettings}
            />
          ))}
        </SimpleGrid>
      </Stack>
    </ScrollArea>
  );
}
