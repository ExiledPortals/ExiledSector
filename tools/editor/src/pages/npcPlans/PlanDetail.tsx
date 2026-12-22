import { Button, Group, ScrollArea, SimpleGrid, Stack, Text, Title } from '@mantine/core';
import { IconArrowLeft } from '@tabler/icons-react';
import { useState } from 'react';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { FleetPanel, type FactionOption } from './FleetPanel.tsx';
import { slotFacts, type BuildPlanFacts } from './model/facts.ts';
import { issuesOf, type PlanIssue } from './model/planChecks.ts';
import { factionName, factionNames, planName } from './model/planNames.ts';
import type { BuildPlan } from './model/plans.ts';
import { DEFAULT_SEED, type ModListContent, type SampleContent, type SampleSettings } from './model/sampleFleets.ts';
import { SampleContentSwitch } from './SampleContentSwitch.tsx';
import { useModListContent } from './useModListContent.ts';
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

function factionOptions(factions: readonly string[], facts: BuildPlanFacts | null, modList: ModListContent | null): FactionOption[] {
  const options = factions.map((factionId) => ({ value: factionId, label: factionName(facts, factionId) }));
  const moddedFactions = (modList?.factions ?? []).filter((faction) => !factions.includes(faction.id));
  options.push(...moddedFactions.map((faction) => ({ value: faction.id, label: faction.name })));
  const labelCounts = new Map<string, number>();
  options.forEach((option) => labelCounts.set(option.label, (labelCounts.get(option.label) ?? 0) + 1));
  return options.map((option) => ((labelCounts.get(option.label) ?? 0) > 1 ? { ...option, label: `${option.label} (${option.value})` } : option));
}

export function PlanDetail({ plan, planIndex, factions, fleetTypes, issues, npcPlans, facts, factsNote, onBack }: PlanDetailProps) {
  const [settings, setSettings] = useState<SampleSettings>({
    content: 'vanilla',
    faction: factions[0] ?? '',
    fleetType: fleetTypes[0] ?? '',
    quality: DEFAULT_QUALITY,
    level: null,
    seed: DEFAULT_SEED,
  });
  const { modList, note, loading } = useModListContent(settings.content);
  const pickedFactions = factionOptions(factions, facts, settings.content === 'modlist' ? modList : null);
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
            {planName(plan.id, npcPlans, facts)}
          </Title>
          <Text size="sm" c="dimmed">
            {factions.length > 0 ? factionNames(facts, factions).join(', ') : 'No faction'}
          </Text>
          <WarningCount problems={issues} label={plan.id} />
          <SampleContentSwitch content={settings.content} modList={modList} loading={loading} note={settings.content === 'modlist' ? note : null} onContent={switchContent} />
        </Group>
        <InlineWarnings problems={issuesOf(issues, null)} label="Plan" />
        <SlotBars plan={plan} issues={issues} npcPlans={npcPlans} facts={facts} />
        <FleetPanel plan={plan} factions={pickedFactions} fleetTypes={fleetTypes} npcPlans={npcPlans} settings={settings} onSettings={setSettings} />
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
