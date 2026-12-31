import { Alert, Box, Button, Center, Divider, Group, Loader, Select, Stack, Text } from '@mantine/core';
import { IconAlertTriangle, IconLayoutSidebarLeftCollapse, IconLayoutSidebarLeftExpand } from '@tabler/icons-react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useMemo, useState } from 'react';
import { codeRevision } from '../../api/tooltipCode.ts';
import { useVocabulary, type Vocabulary } from '../../api/vocabulary.ts';
import { DataToolbar } from '../../shared/DataToolbar.tsx';
import { DocumentState } from '../../shared/DocumentState.tsx';
import { ANSWER_QUERY_OPTIONS } from '../../shared/sampleContent/answerQuery.ts';
import { useDataDocument, type DataDocument } from '../../shared/useDataDocument.ts';
import { fetchBuildPlanFacts, planFactsRequests, type BuildPlanFactsResult } from './model/facts.ts';
import { archetypeIds, blockingProblems, joinedPlan, joinedPlans, placementProblems, type PlacementEdit } from './model/placements.ts';
import type { PlanCheckContext } from './model/checkProblems.ts';
import { planIssues } from './model/planChecks.ts';
import type { BuildPlan } from './model/plans.ts';
import {
  elitePlanIds,
  factionsOfPlan,
  NPC_PLANS_RESOURCES,
  parseNpcPlansModel,
  pickAuras,
  planCheckContext,
  planFactionOptions,
  serializeNpcPlansModel,
  setAuraWeight,
  setBuildaroundGrants,
  setSplashChance,
  setTechPosition,
  VANILLA_FLEET_TYPES,
  vanillaFactionIdsOfPlan,
  weightedWeaponsOfPlan,
  type NpcPlansModel,
} from './model/workspace.ts';
import { PlanCards, type PlanCardView } from './PlanCards.tsx';
import type { ArchetypeEdits } from './ArchetypeSettings.tsx';
import type { AuraEdits } from './AuraSelect.tsx';
import type { BuildaroundEdits } from './BuildaroundGrants.tsx';
import { techRows, type TechOverrides, type TechPlacement } from '../factionTech/model/factionTech.ts';
import { useFactionTech } from '../factionTech/useFactionTech.ts';
import { PlanDetail } from './PlanDetail.tsx';
import { SlotLibrary } from './SlotLibrary.tsx';
import { useAuraOptions } from './useAuraOptions.ts';

const FILL = { flex: 1, minHeight: 0 };

export function NpcPlansPage() {
  const vocabulary = useVocabulary();
  if (vocabulary.isError) {
    return (
      <Alert m="md" color="red" icon={<IconAlertTriangle />} title="Could not load editor_vocabulary.json">
        {vocabulary.error.message}
      </Alert>
    );
  }
  if (!vocabulary.data) {
    return (
      <Center h="100%">
        <Loader />
      </Center>
    );
  }
  return <NpcPlansDocument vocabulary={vocabulary.data} />;
}

function NpcPlansDocument({ vocabulary }: { vocabulary: Vocabulary }) {
  const queryClient = useQueryClient();
  const { npcPlans } = vocabulary;
  const document = useDataDocument<NpcPlansModel>({
    key: 'npc-plans',
    noun: 'plan',
    fileNames: NPC_PLANS_RESOURCES,
    parse: parseNpcPlansModel,
    serialize: serializeNpcPlansModel,
    validate: (model) => blockingProblems(model, npcPlans),
    warnings: (model) => placementProblems(model, npcPlans),
    savedMessage: () => {
      void queryClient.invalidateQueries({ queryKey: ['slotHulls'] });
      return 'Saved the plans';
    },
  });
  return (
    <DocumentState state={document.state} onRetry={() => void document.reload()}>
      {(model) => <NpcPlansView model={model} vocabulary={vocabulary} document={document} />}
    </DocumentState>
  );
}

interface PlacedFactions {
  techPlacement: TechPlacement | null;
  settled: boolean;
  problem: string | null;
  retry: () => void;
}

function usePlacedFactions(techOverrides: TechOverrides): PlacedFactions {
  const moddedTech = useFactionTech('modded');
  const vanillaTech = useFactionTech('vanilla');
  const { factions, reach } = moddedTech.factions ? moddedTech : vanillaTech;
  const techPlacement = useMemo(
    () => (factions && reach !== null ? { rows: techRows(factions, techOverrides), reach } : null),
    [factions, reach, techOverrides],
  );
  const failedReads = [moddedTech, vanillaTech].filter((factionTech) => factionTech.failed);
  return {
    techPlacement,
    settled: techPlacement !== null || (!moddedTech.loading && !vanillaTech.loading),
    problem: failedReads[0]?.note ?? null,
    retry: () => failedReads.forEach((factionTech) => factionTech.retry()),
  };
}

function useBuildPlanFacts(plans: readonly BuildPlan[], context: PlanCheckContext, factionsSettled: boolean) {
  const requests = useMemo(
    () =>
      planFactsRequests(
        plans,
        context.shipBuilds,
        (planId) => vanillaFactionIdsOfPlan(context, planId),
        (planId) => weightedWeaponsOfPlan(context, planId),
      ),
    [plans, context],
  );
  return useQuery({
    queryKey: ['buildPlanFacts', JSON.stringify(requests), codeRevision()],
    queryFn: (): Promise<BuildPlanFactsResult> => fetchBuildPlanFacts(requests),
    enabled: factionsSettled,
    placeholderData: (previous) => previous,
    ...ANSWER_QUERY_OPTIONS,
  });
}

function FactionProblem({ problem, onRetry }: { problem: string | null; onRetry: () => void }) {
  if (problem === null) {
    return null;
  }
  return (
    <Group gap={6} wrap="nowrap">
      <Text size="xs" c="red" aria-label="Faction tech problem">
        {problem}
      </Text>
      <Button size="compact-xs" variant="default" onClick={onRetry}>
        Retry
      </Button>
    </Group>
  );
}

interface NpcPlansViewProps {
  model: NpcPlansModel;
  vocabulary: Vocabulary;
  document: DataDocument<NpcPlansModel>;
}

function NpcPlansView({ model, vocabulary, document }: NpcPlansViewProps) {
  const [factionFilter, setFactionFilter] = useState<string | null>(null);
  const [openPlanId, setOpenPlanId] = useState<string | null>(null);
  const [libraryShown, setLibraryShown] = useState(true);
  const { techPlacement, settled, problem: factionProblem, retry: retryFactions } = usePlacedFactions(model.techOverrides);
  const context = useMemo(() => planCheckContext(model, vocabulary, techPlacement), [model, vocabulary, techPlacement]);
  const plans = useMemo(() => joinedPlans(model), [model]);
  const planIds = useMemo(() => archetypeIds(model, elitePlanIds(model)), [model]);
  const factsQuery = useBuildPlanFacts(plans, context, settled);
  const factsResult = factsQuery.data;
  const facts = factsResult && 'facts' in factsResult ? factsResult.facts : null;
  const factsNote = factsResult && 'note' in factsResult ? factsResult.note : null;
  const onEdit: PlacementEdit = (recipe) => document.update((draft) => recipe(draft as NpcPlansModel));

  const archetypeEdits: ArchetypeEdits = {
    techPlacement,
    onTech: (planId, position) => document.update((draft) => setTechPosition(draft as NpcPlansModel, planId, position)),
    onSplashChance: (planId, splashChance) => document.update((draft) => setSplashChance(draft as NpcPlansModel, planId, splashChance)),
  };
  const auraEdits: AuraEdits = {
    auraOptions: useAuraOptions(context, model.hullItemLines),
    onPick: (owner, auraIds) => document.update((draft) => pickAuras(draft as NpcPlansModel, owner, auraIds)),
    onWeight: (owner, auraId, weight) => document.update((draft) => setAuraWeight(draft as NpcPlansModel, owner, auraId, weight)),
  };
  const buildaroundEdits: BuildaroundEdits = {
    auraEdits,
    onGrants: (buildaroundId, changes) => document.update((draft) => setBuildaroundGrants(draft as NpcPlansModel, buildaroundId, changes)),
  };
  const cards: PlanCardView[] = useMemo(
    () =>
      planIds
        .map((planId) => {
          const plan = plans.find((candidate) => candidate.id === planId) ?? joinedPlan(model, planId);
          return {
            plan,
            factions: factionsOfPlan(context, planId),
            issues: planIssues(plan, plans, context, facts),
          };
        })
        .filter((row) => factionFilter === null || row.factions.some((faction) => faction.id === factionFilter)),
    [planIds, plans, model, context, facts, factionFilter],
  );
  const openPlan = openPlanId === null ? undefined : (plans.find((plan) => plan.id === openPlanId) ?? joinedPlan(model, openPlanId));
  const warningCount = cards.reduce((sum, card) => sum + card.issues.length, 0);

  return (
    <Stack h="100%" gap={0}>
      <Box px="md" py="xs">
        <DataToolbar document={document}>
          <Text size="xs" c={factsNote ? 'dimmed' : undefined} aria-label="Warning total">
            {factsNote ?? (facts ? `${warningCount} warnings` : 'Checking hulls and weapons...')}
          </Text>
          <FactionProblem problem={factionProblem} onRetry={retryFactions} />
          <Select
            size="xs"
            w={200}
            placeholder="All factions"
            aria-label="Faction filter"
            clearable
            data={planFactionOptions(planIds, context)}
            value={factionFilter}
            onChange={setFactionFilter}
          />
          {openPlan ? null : (
            <Button
              size="xs"
              variant="default"
              leftSection={libraryShown ? <IconLayoutSidebarLeftCollapse size={14} /> : <IconLayoutSidebarLeftExpand size={14} />}
              onClick={() => setLibraryShown(!libraryShown)}
            >
              {libraryShown ? 'Hide slot library' : 'Show slot library'}
            </Button>
          )}
        </DataToolbar>
      </Box>
      <Divider />
      <Box style={FILL}>
        {openPlan ? (
          <PlanDetail
            key={openPlan.id}
            plan={openPlan}
            factions={factionsOfPlan(context, openPlan.id)}
            elitePlan={context.elitePlans.get(openPlan.id) ?? null}
            fleetTypes={VANILLA_FLEET_TYPES}
            issues={planIssues(openPlan, plans, context, facts)}
            context={context}
            skillTypeIcons={model.skillTypeIcons}
            facts={facts}
            factsNote={factsNote}
            factionProblem={factionProblem}
            model={model}
            onEdit={onEdit}
            archetypeEdits={archetypeEdits}
            buildaroundEdits={buildaroundEdits}
            unsaved={document.dirty}
            onSave={document.save}
            onBack={() => setOpenPlanId(null)}
          />
        ) : (
          <Group align="stretch" gap={0} wrap="nowrap" h="100%">
            {libraryShown ? (
              <>
                <SlotLibrary model={model} npcPlans={context.npcPlans} shipBuilds={context.shipBuilds} />
                <Divider orientation="vertical" />
              </>
            ) : null}
            <Box style={{ flex: 1, minWidth: 0 }}>
              <PlanCards cards={cards} context={context} model={model} onEdit={onEdit} archetypeEdits={archetypeEdits} onOpen={setOpenPlanId} />
            </Box>
          </Group>
        )}
      </Box>
    </Stack>
  );
}
