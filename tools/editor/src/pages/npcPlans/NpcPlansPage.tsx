import { Alert, Box, Button, Center, Divider, Group, Loader, Select, Stack, Text } from '@mantine/core';
import { IconAlertTriangle, IconRefresh } from '@tabler/icons-react';
import { useQuery } from '@tanstack/react-query';
import { useMemo, useState } from 'react';
import { fetchDataFiles } from '../../api/client.ts';
import { codeRevision } from '../../api/tooltipCode.ts';
import { useVocabulary, type Vocabulary } from '../../api/vocabulary.ts';
import { DocumentLoadError, DocumentLoading } from '../../shared/DocumentState.tsx';
import { fetchBuildPlanFacts, planFactsRequests, type BuildPlanFactsResult } from './model/facts.ts';
import { planIssues, type PlanCheckContext } from './model/planChecks.ts';
import { factionName } from './model/planNames.ts';
import {
  factionsOfPlan,
  NPC_PLANS_RESOURCES,
  parseNpcPlansModel,
  planCheckContext,
  planFactionOptions,
  rollsForAnyFactionOf,
  VANILLA_FLEET_TYPES,
  weightedWeaponsOfPlan,
  type NpcPlansModel,
} from './model/workspace.ts';
import { PlanCards, type PlanCardView } from './PlanCards.tsx';
import { PlanDetail } from './PlanDetail.tsx';

const FACTS_RETRY_MS = 1500;
const FILL = { flex: 1, minHeight: 0 };

export function NpcPlansPage() {
  const vocabulary = useVocabulary();
  const plansFiles = useQuery({
    queryKey: ['npcPlansFiles'],
    queryFn: async () => parseNpcPlansModel(await fetchDataFiles(NPC_PLANS_RESOURCES)),
    staleTime: Infinity,
  });
  if (vocabulary.isError) {
    return (
      <Alert m="md" color="red" icon={<IconAlertTriangle />} title="Could not load editor_vocabulary.json">
        {vocabulary.error.message}
      </Alert>
    );
  }
  if (plansFiles.isError) {
    return <DocumentLoadError message={plansFiles.error.message} onRetry={() => void plansFiles.refetch()} />;
  }
  if (!vocabulary.data || !plansFiles.data) {
    return vocabulary.data ? (
      <DocumentLoading />
    ) : (
      <Center h="100%">
        <Loader />
      </Center>
    );
  }
  return (
    <NpcPlansView
      model={plansFiles.data}
      vocabulary={vocabulary.data}
      reloading={plansFiles.isFetching}
      onReload={() => void plansFiles.refetch()}
    />
  );
}

function useBuildPlanFacts(model: NpcPlansModel, context: PlanCheckContext) {
  const requests = useMemo(
    () =>
      planFactsRequests(
        model.plansFile.plans,
        context.shipBuilds,
        (planId) => factionsOfPlan(context, planId),
        (planId) => weightedWeaponsOfPlan(context, planId),
      ),
    [model.plansFile.plans, context],
  );
  return useQuery({
    queryKey: ['buildPlanFacts', JSON.stringify(requests), codeRevision()],
    queryFn: (): Promise<BuildPlanFactsResult> => fetchBuildPlanFacts(requests),
    placeholderData: (previous) => previous,
    refetchInterval: (query) => (query.state.data && 'pending' in query.state.data && query.state.data.pending ? FACTS_RETRY_MS : false),
    staleTime: Infinity,
  });
}

interface NpcPlansViewProps {
  model: NpcPlansModel;
  vocabulary: Vocabulary;
  reloading: boolean;
  onReload: () => void;
}

function NpcPlansView({ model, vocabulary, reloading, onReload }: NpcPlansViewProps) {
  const [factionFilter, setFactionFilter] = useState<string | null>(null);
  const [openPlanIndex, setOpenPlanIndex] = useState<number | null>(null);
  const context = useMemo(() => planCheckContext(model, vocabulary), [model, vocabulary]);
  const factsQuery = useBuildPlanFacts(model, context);
  const factsResult = factsQuery.data;
  const facts = factsResult && 'facts' in factsResult ? factsResult.facts : null;
  const factsNote = factsResult && 'note' in factsResult ? factsResult.note : null;
  const plans = model.plansFile.plans;
  const cards: PlanCardView[] = useMemo(
    () =>
      plans
        .map((plan, planIndex) => ({
          plan,
          planIndex,
          factions: factionsOfPlan(context, plan.id),
          anyFaction: rollsForAnyFactionOf(context, plan.id),
          issues: planIssues(plan, plans, context, facts),
        }))
        .filter((row) => factionFilter === null || row.factions.includes(factionFilter)),
    [plans, context, facts, factionFilter],
  );
  const openPlan = openPlanIndex === null ? undefined : plans[openPlanIndex];
  const warningCount = cards.reduce((sum, card) => sum + card.issues.length, 0);

  return (
    <Stack h="100%" gap={0}>
      <Group px="md" py="xs" gap="sm">
        <Text size="xs" c={factsNote ? 'dimmed' : undefined}>
          {factsNote ?? (facts ? `${warningCount} warnings` : 'Checking hulls and weapons...')}
        </Text>
        <Select
          size="xs"
          w={200}
          placeholder="All factions"
          aria-label="Faction filter"
          clearable
          data={planFactionOptions(model, context).map((factionId) => ({ value: factionId, label: factionName(facts, factionId) }))}
          value={factionFilter}
          onChange={setFactionFilter}
        />
        <Button size="xs" variant="default" leftSection={<IconRefresh size={14} />} loading={reloading} onClick={onReload}>
          Reload files
        </Button>
      </Group>
      <Divider />
      <Box style={FILL}>
        {openPlan && openPlanIndex !== null ? (
          <PlanDetail
            key={openPlanIndex}
            plan={openPlan}
            planIndex={openPlanIndex}
            factions={factionsOfPlan(context, openPlan.id)}
            elitePlan={context.elitePlans.get(openPlan.id) ?? null}
            fleetTypes={VANILLA_FLEET_TYPES}
            issues={planIssues(openPlan, plans, context, facts)}
            context={context}
            skillTypeIcons={model.skillTypeIcons}
            facts={facts}
            factsNote={factsNote}
            onBack={() => setOpenPlanIndex(null)}
          />
        ) : (
          <PlanCards cards={cards} context={context} facts={facts} onOpen={setOpenPlanIndex} />
        )}
      </Box>
    </Stack>
  );
}
