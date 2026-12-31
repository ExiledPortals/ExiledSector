import { Box, Button, Group, Loader, Stack, Text, Title, Tooltip } from '@mantine/core';
import { IconArrowLeft } from '@tabler/icons-react';
import { useState } from 'react';
import { ArchetypeSettings, type ArchetypeEdits } from './ArchetypeSettings.tsx';
import { AuraSelect } from './AuraSelect.tsx';
import type { BuildaroundEdits } from './BuildaroundGrants.tsx';
import { ElitePlanWeapons } from './ElitePlanWeapons.tsx';
import { DEFAULT_CONTENT, type ModdedContent, type SampleContent } from '../../shared/sampleContent/sampleContent.ts';
import { useModdedContent } from '../../shared/sampleContent/useModdedContent.ts';
import type { PlanCheckContext, PlanFaction } from './model/checkProblems.ts';
import type { BuildPlanFacts } from './model/facts.ts';
import type { PlacementEdit, PlacementsModel } from './model/placements.ts';
import { issuesOf, type PlanIssue } from './model/planChecks.ts';
import { groupNoun, joinWords, planFactionsText, planName } from './model/planNames.ts';
import type { BuildPlan, ElitePlan } from './model/plans.ts';
import {
  DEFAULT_FLEET_POINTS,
  DEFAULT_LEVEL,
  DEFAULT_SEED,
  fleetDp,
  measureText,
  nextSeed,
  type GeneratedFleet,
  type SampleSettings,
} from './model/sampleFleets.ts';
import { factionOptions } from './model/workspace.ts';
import { PlanToolbar } from './PlanToolbar.tsx';
import { SlotColumns } from './SlotColumns.tsx';
import { useGeneratedFleets, useSlotHulls } from './usePlanSamples.ts';
import { InlineWarnings, WarningCount } from './Warnings.tsx';

const AURAS_WIDTH = 760;
const NOTE_WIDTH = 340;
const AURAS_NOTE = 'The auras this archetype\'s aura ships roll from. A buildaround with its own list uses that instead.';

interface PlanDetailProps {
  plan: BuildPlan;
  factions: readonly PlanFaction[];
  elitePlan: ElitePlan | null;
  fleetTypes: readonly string[];
  issues: readonly PlanIssue[];
  context: PlanCheckContext;
  skillTypeIcons: ReadonlyMap<string, string>;
  facts: BuildPlanFacts | null;
  factsNote: string | null;
  factionProblem: string | null;
  model: PlacementsModel;
  onEdit: PlacementEdit;
  archetypeEdits: ArchetypeEdits;
  buildaroundEdits: BuildaroundEdits;
  unsaved: boolean;
  onSave: () => Promise<boolean>;
  onBack: () => void;
}

function sampleFactions(factions: readonly PlanFaction[], content: SampleContent, modded: ModdedContent | null): { id: string; name: string }[] {
  if (content === 'vanilla') {
    return factions.filter((faction) => faction.vanilla);
  }
  const listedIds = new Set(factions.map((faction) => faction.id));
  return [...factions, ...(modded?.factions ?? []).filter((faction) => !listedIds.has(faction.id))];
}

function rollingFaction({ faction, content }: SampleSettings, factions: readonly PlanFaction[]): string {
  const vanillaFactions = factions.filter((candidate) => candidate.vanilla);
  const mayStay = faction !== '' && (content === 'modded' || vanillaFactions.some((candidate) => candidate.id === faction));
  if (mayStay) {
    return faction;
  }
  return (content === 'vanilla' ? vanillaFactions[0] : (vanillaFactions[0] ?? factions[0]))?.id ?? '';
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
  const { plan, factions, elitePlan, fleetTypes, issues, context, skillTypeIcons, facts, factsNote, factionProblem, model, onEdit, archetypeEdits, buildaroundEdits, unsaved } = props;
  const { onSave, onBack } = props;
  const [pickedSettings, setSettings] = useState<SampleSettings>({
    content: DEFAULT_CONTENT,
    faction: '',
    fleetType: fleetTypes[0] ?? '',
    fleetPoints: DEFAULT_FLEET_POINTS,
    level: DEFAULT_LEVEL,
    seed: DEFAULT_SEED,
    gates: 'met',
  });
  const settings = { ...pickedSettings, faction: rollingFaction(pickedSettings, factions) };
  const { modded, note, loading } = useModdedContent(settings.content);
  const generatedFleets = useGeneratedFleets(plan.id);
  const slotHulls = useSlotHulls(plan.id, settings);
  const pickedFactions = factionOptions(sampleFactions(factions, settings.content, modded));
  const switchContent = (content: SampleContent) => setSettings({ ...settings, content });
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
            {elitePlan ? <ArchetypeSettings elitePlan={elitePlan} edits={archetypeEdits} /> : null}
            {archetypeEdits.techPlacement ? (
              <Text size="sm" c="dimmed">
                {planFactionsText(factions)}
              </Text>
            ) : null}
            <WarningCount problems={issues} label={plan.id} />
            {factsNote ? (
              <Text size="xs" c="dimmed">
                {factsNote}
              </Text>
            ) : null}
          </Group>
          {elitePlan ? (
            <Group gap={6} wrap="nowrap" align="flex-start" maw={AURAS_WIDTH}>
              <Tooltip label={AURAS_NOTE} multiline maw={NOTE_WIDTH}>
                <Text size="xs" fw={700}>
                  Auras
                </Text>
              </Tooltip>
              <AuraSelect
                label={`${plan.id} auras`}
                owner={{ kind: 'archetype', id: plan.id }}
                auras={elitePlan.auras}
                placeholder="None"
                edits={buildaroundEdits.auraEdits}
              />
            </Group>
          ) : null}
          <InlineWarnings problems={issuesOf(issues, null)} label="Plan" />
          <Group gap="md" align="flex-end" justify="space-between">
            {factions.length === 0 ? (
              <Text size="xs" c="dimmed">
                {archetypeEdits.techPlacement
                  ? 'No market faction is within reach of its tech, so there is no fleet to build.'
                  : (factionProblem ?? 'Checking which factions roll it...')}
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
            <ElitePlanWeapons elitePlan={elitePlan} unknownWeapons={facts?.plans[plan.id]?.unknownWeapons ?? []} facts={facts} />
          </Group>
          {factions.length > 0 && settings.faction === '' ? <Text size="xs">No vanilla faction is within reach of its tech.</Text> : null}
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
          slotHulls={settings.faction === '' ? null : slotHulls}
          fleets={generatedFleets.fleets}
          model={model}
          onEdit={onEdit}
          buildaroundEdits={buildaroundEdits}
        />
      </Stack>
    </Box>
  );
}
