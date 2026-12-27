import { Box, Button, Group, Loader, Stack, Text, Title } from '@mantine/core';
import { IconArrowLeft } from '@tabler/icons-react';
import { useState } from 'react';
import { ElitePlanWeapons } from './ElitePlanWeapons.tsx';
import type { BuildPlanFacts } from './model/facts.ts';
import type { PlacementEdit, PlacementsModel } from './model/placements.ts';
import { issuesOf, type PlanCheckContext, type PlanIssue } from './model/planChecks.ts';
import { factionName, groupNoun, joinWords, planFactionsText, planName } from './model/planNames.ts';
import { rollsForAnyFaction, type BuildPlan, type ElitePlan } from './model/plans.ts';
import {
  DEFAULT_CONTENT,
  DEFAULT_FLEET_POINTS,
  DEFAULT_LEVEL,
  DEFAULT_SEED,
  fleetDp,
  measureText,
  nextSeed,
  type GeneratedFleet,
  type ModdedContent,
  type SampleContent,
  type SampleSettings,
} from './model/sampleFleets.ts';
import { PlanToolbar, type FactionOption } from './PlanToolbar.tsx';
import { SlotColumns } from './SlotColumns.tsx';
import { SplashChanceInput } from './SplashChanceInput.tsx';
import { useGeneratedFleets, useSlotHulls } from './usePlanSamples.ts';
import { useModdedContent } from './useModdedContent.ts';
import { InlineWarnings, WarningCount } from './Warnings.tsx';

interface PlanDetailProps {
  plan: BuildPlan;
  factions: readonly string[];
  elitePlan: ElitePlan | null;
  fleetTypes: readonly string[];
  issues: readonly PlanIssue[];
  context: PlanCheckContext;
  skillTypeIcons: ReadonlyMap<string, string>;
  facts: BuildPlanFacts | null;
  factsNote: string | null;
  model: PlacementsModel;
  onEdit: PlacementEdit;
  onSplashChance: (splashChance: string) => void;
  unsaved: boolean;
  onSave: () => Promise<boolean>;
  onBack: () => void;
}

function factionOptions(factions: readonly string[], facts: BuildPlanFacts | null, modded: ModdedContent | null): FactionOption[] {
  const options = factions.map((factionId) => ({ value: factionId, label: factionName(facts, factionId) }));
  const moddedFactions = (modded?.factions ?? []).filter((faction) => !factions.includes(faction.id));
  options.push(...moddedFactions.map((faction) => ({ value: faction.id, label: faction.name })));
  const labelCounts = new Map<string, number>();
  options.forEach((option) => labelCounts.set(option.label, (labelCounts.get(option.label) ?? 0) + 1));
  return options.map((option) => ((labelCounts.get(option.label) ?? 0) > 1 ? { ...option, label: `${option.label} (${option.value})` } : option));
}

function FleetLine({ planId, generated }: { planId: string; generated: GeneratedFleet }) {
  const { fleet, elitePlanId } = generated.result;
  const split = Object.entries(fleet.dpByGroup)
    .sort((first, second) => second[1] - first[1])
    .map(([group, dp]) => `${groupNoun(group)} ${Math.round(dp)} DP`);
  const parts = [
    `Seed ${generated.seed}: ${fleet.ships.length} ships, ${Math.round(fleetDp(fleet))} DP`,
    elitePlanId === planId ? `plan realised ${measureText(fleet.realised)}` : 'the plan did not roll',
    fleet.concentratedGroup ? `concentration ${measureText(fleet.concentration)} in ${groupNoun(fleet.concentratedGroup)}` : '',
    split.length > 0 ? `by DP ${joinWords(split)}` : '',
  ].filter((part) => part !== '');
  return (
    <Text size="xs" c={elitePlanId === planId ? undefined : 'orange'}>
      {parts.join(', ')}.
    </Text>
  );
}

export function PlanDetail(props: PlanDetailProps) {
  const { plan, factions, elitePlan, fleetTypes, issues, context, skillTypeIcons, facts, factsNote, model, onEdit, onSplashChance, unsaved, onSave, onBack } = props;
  const [settings, setSettings] = useState<SampleSettings>({
    content: DEFAULT_CONTENT,
    faction: factions[0] ?? '',
    fleetType: fleetTypes[0] ?? '',
    fleetPoints: DEFAULT_FLEET_POINTS,
    level: DEFAULT_LEVEL,
    seed: DEFAULT_SEED,
    gates: 'met',
  });
  const { modded, note, loading } = useModdedContent(settings.content);
  const generatedFleets = useGeneratedFleets(plan.id);
  const slotHulls = useSlotHulls(plan.id, settings);
  const pickedFactions = factionOptions(factions, facts, settings.content === 'modded' ? modded : null);
  const switchContent = (content: SampleContent) => {
    const faction = content === 'vanilla' && !factions.includes(settings.faction) ? (factions[0] ?? '') : settings.faction;
    setSettings({ ...settings, content, faction });
  };
  const savedFirst = async () => !unsaved || onSave();
  const generate = async () => {
    if (await savedFirst()) {
      generatedFleets.generate(settings);
    }
  };
  const generateMore = async () => {
    if (!(await savedFirst())) {
      return;
    }
    const lastSeed = generatedFleets.fleets.at(-1)?.seed ?? settings.seed;
    const moreSettings = { ...settings, seed: nextSeed(lastSeed) };
    setSettings(moreSettings);
    generatedFleets.generateMore(moreSettings);
  };
  return (
    <Box h="100%" style={{ overflowY: 'auto' }}>
      <Stack gap="sm" aria-label={`Plan detail ${plan.id}`}>
        <Stack gap="xs" px="md" pt="md">
          <Group gap="sm" align="center">
            <Button size="xs" variant="default" leftSection={<IconArrowLeft size={14} />} onClick={onBack}>
              All plans
            </Button>
            <Title order={4} title={plan.id}>
              {planName(plan.id, context.npcPlans)}
            </Title>
            <Text size="sm" c="dimmed">
              {planFactionsText(facts, factions, elitePlan !== null && rollsForAnyFaction(elitePlan))}
            </Text>
            <WarningCount problems={issues} label={plan.id} />
            {factsNote ? (
              <Text size="xs" c="dimmed">
                {factsNote}
              </Text>
            ) : null}
          </Group>
          <InlineWarnings problems={issuesOf(issues, null)} label="Plan" />
          <Group gap="md" align="flex-end" justify="space-between">
            {factions.length === 0 ? (
              <Text size="xs" c="dimmed">
                The plan names no faction, so there is no fleet to build.
              </Text>
            ) : (
              <PlanToolbar
                factions={pickedFactions}
                fleetTypes={fleetTypes}
                settings={settings}
                onSettings={setSettings}
                generating={generatedFleets.loading}
                canGenerateMore={generatedFleets.fleets.length > 0}
                onGenerate={() => void generate()}
                onGenerateMore={() => void generateMore()}
                unsaved={unsaved}
                modded={modded}
                moddedLoading={loading}
                moddedNote={settings.content === 'modded' ? note : null}
                onContent={switchContent}
              />
            )}
            <Group gap="md" align="flex-start" wrap="nowrap">
              {elitePlan ? <SplashChanceInput planId={plan.id} splashChance={elitePlan.splashChance} onChange={onSplashChance} /> : null}
              <ElitePlanWeapons elitePlan={elitePlan} unknownWeapons={facts?.plans[plan.id]?.unknownWeapons ?? []} facts={facts} />
            </Group>
          </Group>
          {generatedFleets.loading ? (
            <Group gap="xs">
              <Loader size="xs" />
              <Text size="xs" c="dimmed">
                Building the fleet...
              </Text>
            </Group>
          ) : null}
          {generatedFleets.note ? (
            <Text size="xs" c="dimmed">
              {generatedFleets.note}
            </Text>
          ) : null}
          {generatedFleets.fleets.length > 0 ? (
            <Stack gap={0} aria-label="Fleet summary">
              {generatedFleets.fleets.map((generated, fleetIndex) => (
                <FleetLine key={fleetIndex} planId={plan.id} generated={generated} />
              ))}
            </Stack>
          ) : null}
        </Stack>
        <SlotColumns
          plan={plan}
          issues={issues}
          context={context}
          skillTypeIcons={skillTypeIcons}
          facts={facts}
          slotHulls={factions.length === 0 ? null : slotHulls}
          fleets={generatedFleets.fleets}
          model={model}
          onEdit={onEdit}
        />
      </Stack>
    </Box>
  );
}
