import { Button, Group, ScrollArea, SimpleGrid, Stack, Text, Title } from '@mantine/core';
import { IconArrowLeft } from '@tabler/icons-react';
import { useState } from 'react';
import { ElitePlanWeapons } from './ElitePlanWeapons.tsx';
import { FleetPanel, type FactionOption } from './FleetPanel.tsx';
import { slotBuilds, type BuildPlanFacts } from './model/facts.ts';
import { issuesOf, type PlanCheckContext, type PlanIssue } from './model/planChecks.ts';
import { factionName, planFactionsText, planName } from './model/planNames.ts';
import { rollsForAnyFaction, type BuildPlan, type ElitePlan } from './model/plans.ts';
import { DEFAULT_SEED, type ModdedContent, type SampleContent, type SampleSettings } from './model/sampleFleets.ts';
import { SampleContentSwitch } from './SampleContentSwitch.tsx';
import { useModdedContent } from './useModdedContent.ts';
import { SlotBars } from './SlotBars.tsx';
import { SlotCard } from './SlotCard.tsx';
import { isFileNote } from './model/workspace.ts';
import { InlineWarnings, WarningCount } from './Warnings.tsx';

interface PlanDetailProps {
  plan: BuildPlan;
  planIndex: number;
  factions: readonly string[];
  elitePlan: ElitePlan | null;
  fleetTypes: readonly string[];
  issues: readonly PlanIssue[];
  context: PlanCheckContext;
  facts: BuildPlanFacts | null;
  factsNote: string | null;
  onBack: () => void;
}

function factsStatus(factions: readonly string[], facts: BuildPlanFacts | null, factsNote: string | null): string {
  if (factions.length === 0) {
    return 'The plan names no faction, so there are no hulls or weapons to list.';
  }
  return facts ? 'No hull facts for this Ship Build yet.' : (factsNote ?? 'Checking hulls and weapons...');
}

function factionOptions(factions: readonly string[], facts: BuildPlanFacts | null, modded: ModdedContent | null): FactionOption[] {
  const options = factions.map((factionId) => ({ value: factionId, label: factionName(facts, factionId) }));
  const moddedFactions = (modded?.factions ?? []).filter((faction) => !factions.includes(faction.id));
  options.push(...moddedFactions.map((faction) => ({ value: faction.id, label: faction.name })));
  const labelCounts = new Map<string, number>();
  options.forEach((option) => labelCounts.set(option.label, (labelCounts.get(option.label) ?? 0) + 1));
  return options.map((option) => ((labelCounts.get(option.label) ?? 0) > 1 ? { ...option, label: `${option.label} (${option.value})` } : option));
}

export function PlanDetail({ plan, planIndex, factions, elitePlan, fleetTypes, issues, context, facts, factsNote, onBack }: PlanDetailProps) {
  const { npcPlans } = context;
  const [settings, setSettings] = useState<SampleSettings>({
    content: 'vanilla',
    faction: factions[0] ?? '',
    fleetType: fleetTypes[0] ?? '',
    level: null,
    seed: DEFAULT_SEED,
  });
  const { modded, note, loading } = useModdedContent(settings.content);
  const pickedFactions = factionOptions(factions, facts, settings.content === 'modded' ? modded : null);
  const switchContent = (content: SampleContent) => {
    const faction = content === 'vanilla' && !factions.includes(settings.faction) ? (factions[0] ?? '') : settings.faction;
    setSettings({ ...settings, content, faction });
  };
  return (
    <ScrollArea h="100%">
      <Stack p="md" gap="sm" aria-label={`Plan detail ${plan.id}`}>
        <Group gap="sm" align="center">
          <Button size="xs" variant="default" leftSection={<IconArrowLeft size={14} />} onClick={onBack}>
            All plans
          </Button>
          <Title order={4} title={plan.id}>
            {planName(plan.id, npcPlans)}
          </Title>
          <Text size="sm" c="dimmed">
            {planFactionsText(facts, factions, elitePlan !== null && rollsForAnyFaction(elitePlan))}
          </Text>
          <WarningCount problems={issues} label={plan.id} />
          <SampleContentSwitch content={settings.content} modded={modded} loading={loading} note={settings.content === 'modded' ? note : null} onContent={switchContent} />
        </Group>
        <InlineWarnings problems={issuesOf(issues, null)} label="Plan" />
        <Group gap="md" align="flex-start" wrap="nowrap">
          <Stack gap="xs" style={{ flex: 1, minWidth: 0 }}>
            <SlotBars plan={plan} issues={issues} npcPlans={npcPlans} shipBuilds={context.shipBuilds} facts={facts} />
          </Stack>
          <ElitePlanWeapons elitePlan={elitePlan} unknownWeapons={facts?.plans[plan.id]?.unknownWeapons ?? []} facts={facts} />
        </Group>
        <FleetPanel plan={plan} factions={pickedFactions} fleetTypes={fleetTypes} npcPlans={npcPlans} shipBuilds={context.shipBuilds} settings={settings} onSettings={setSettings} />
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
              builds={slotBuilds(slot, context.shipBuilds)}
              buildaround={context.buildarounds.get(slot.buildaround) ?? null}
              skillTypeNames={context.skillTypeNames}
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
