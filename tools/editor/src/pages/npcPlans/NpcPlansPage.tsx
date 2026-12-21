import { Alert, Box, Button, Center, Divider, Loader, Select, Stack, Text } from '@mantine/core';
import { IconAlertTriangle, IconPlus } from '@tabler/icons-react';
import { useQuery } from '@tanstack/react-query';
import { useMemo, useRef, useState } from 'react';
import { codeRevision } from '../../api/tooltipCode.ts';
import { useVocabulary, type Vocabulary } from '../../api/vocabulary.ts';
import { DataToolbar } from '../../shared/DataToolbar.tsx';
import { DocumentState } from '../../shared/DocumentState.tsx';
import { useDataDocument, type DataDocument } from '../../shared/useDataDocument.ts';
import { fetchBuildPlanFacts, planFactsRequests, type BuildPlanFacts, type BuildPlanFactsResult } from './model/facts.ts';
import { allPlanWarnings, planIssues, type PlanCheckContext } from './model/planChecks.ts';
import { factionName } from './model/planNames.ts';
import { addPlan, addSlot, copyPlan, copySlot, movePlan, moveSlot, removePlan, removeSlot, type PlanSlot } from './model/plans.ts';
import { slotOptions as buildSlotOptions, type SlotOptions } from './model/slotOptions.ts';
import {
  factionsOfPlan,
  NPC_PLANS_RESOURCES,
  npcPlansFiles,
  parseNpcPlansModel,
  planCheckContext,
  planFactionOptions,
  savedNpcPlansMessage,
  shipThemeTagIds,
  type NpcPlansModel,
} from './model/workspace.ts';
import { PlanDetail, type PlanEdits } from './PlanDetail.tsx';
import { PlanCards, type PlanCardView } from './PlanCards.tsx';

const FACTS_RETRY_MS = 1500;
const NEW_PLAN_ID = 'new_plan';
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
  return <NpcPlansWorkspace vocabulary={vocabulary.data} />;
}

function NpcPlansWorkspace({ vocabulary }: { vocabulary: Vocabulary }) {
  const factsRef = useRef<BuildPlanFacts | null>(null);
  const document = useDataDocument<NpcPlansModel>({
    key: 'npc-plans',
    noun: 'NPC plan',
    fileNames: NPC_PLANS_RESOURCES,
    parse: parseNpcPlansModel,
    serialize: npcPlansFiles,
    validate: () => [],
    warnings: (model) => allPlanWarnings(model.plansFile.plans, planCheckContext(model, vocabulary), factsRef.current),
    savedMessage: savedNpcPlansMessage,
  });
  return (
    <Stack h="100%" gap={0}>
      <DocumentState state={document.state} onRetry={() => void document.reload()}>
        {(model) => <NpcPlansEditor document={document} model={model} vocabulary={vocabulary} factsRef={factsRef} />}
      </DocumentState>
    </Stack>
  );
}

interface NpcPlansEditorProps {
  document: DataDocument<NpcPlansModel>;
  model: NpcPlansModel;
  vocabulary: Vocabulary;
  factsRef: { current: BuildPlanFacts | null };
}

function useBuildPlanFacts(model: NpcPlansModel, context: PlanCheckContext) {
  const requests = useMemo(() => planFactsRequests(model.plansFile.plans, (planId) => factionsOfPlan(context, planId)), [model.plansFile.plans, context]);
  return useQuery({
    queryKey: ['buildPlanFacts', JSON.stringify(requests), codeRevision()],
    queryFn: (): Promise<BuildPlanFactsResult> => fetchBuildPlanFacts(requests),
    placeholderData: (previous) => previous,
    refetchInterval: (query) => (query.state.data && 'pending' in query.state.data && query.state.data.pending ? FACTS_RETRY_MS : false),
    staleTime: Infinity,
  });
}

function NpcPlansEditor({ document, model, vocabulary, factsRef }: NpcPlansEditorProps) {
  const [factionFilter, setFactionFilter] = useState<string | null>(null);
  const [selection, setSelection] = useState<{ planIndex: number; slotIndex: number } | null>(null);
  const context = useMemo(() => planCheckContext(model, vocabulary), [model, vocabulary]);
  const factsQuery = useBuildPlanFacts(model, context);
  const factsResult = factsQuery.data;
  const facts = factsResult && 'facts' in factsResult ? factsResult.facts : null;
  const factsNote = factsResult && 'note' in factsResult ? factsResult.note : null;
  factsRef.current = facts;
  const plans = model.plansFile.plans;
  const cards: PlanCardView[] = useMemo(
    () =>
      plans
        .map((plan, planIndex) => ({ plan, planIndex, factions: factionsOfPlan(context, plan.id), issues: planIssues(plan, plans, context, facts) }))
        .filter((row) => factionFilter === null || row.factions.includes(factionFilter)),
    [plans, context, facts, factionFilter],
  );
  const slotOptions: SlotOptions = useMemo(
    () => buildSlotOptions({ npcPlans: vocabulary.npcPlans, roles: model.roles, jobs: model.jobs, shipThemeTags: shipThemeTagIds(vocabulary), facts }),
    [vocabulary, model.roles, model.jobs, facts],
  );
  const editPlans = (recipe: (draftPlans: NpcPlansModel['plansFile']['plans']) => void) =>
    document.update((draft) => {
      recipe(draft.plansFile.plans);
    });
  const selectedPlan = selection ? plans[selection.planIndex] : undefined;
  const warningCount = cards.reduce((sum, card) => sum + card.issues.length, 0);

  return (
    <>
      <Box px="md" py="xs">
        <DataToolbar document={document}>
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
          <Button
            size="xs"
            variant="default"
            leftSection={<IconPlus size={14} />}
            onClick={() => {
              editPlans((draftPlans) => void addPlan(draftPlans, NEW_PLAN_ID));
              setSelection({ planIndex: plans.length, slotIndex: 0 });
            }}
          >
            Add plan
          </Button>
        </DataToolbar>
      </Box>
      <Divider />
      <Box style={FILL}>
        {selectedPlan && selection ? (
          <PlanDetail
            plan={selectedPlan}
            factions={factionsOfPlan(context, selectedPlan.id)}
            issues={planIssues(selectedPlan, plans, context, facts)}
            selectedSlotIndex={selection.slotIndex}
            options={slotOptions}
            facts={facts}
            factsNote={factsNote}
            edits={planEdits(editPlans, selection.planIndex, selectedPlan.slots.length, (slotIndex) => setSelection({ planIndex: selection.planIndex, slotIndex }))}
            onSelectSlot={(slotIndex) => setSelection({ planIndex: selection.planIndex, slotIndex })}
            onBack={() => setSelection(null)}
          />
        ) : (
          <PlanCards
            cards={cards}
            planCount={plans.length}
            npcPlans={vocabulary.npcPlans}
            facts={facts}
            onOpen={(planIndex, slotIndex) => setSelection({ planIndex, slotIndex })}
            onMovePlan={(from, to) => editPlans((draftPlans) => movePlan(draftPlans, from, to))}
            onCopyPlan={(planIndex) => editPlans((draftPlans) => void copyPlan(draftPlans, planIndex))}
            onRemovePlan={(planIndex) => editPlans((draftPlans) => removePlan(draftPlans, planIndex))}
          />
        )}
      </Box>
    </>
  );
}

function planEdits(
  editPlans: (recipe: (draftPlans: NpcPlansModel['plansFile']['plans']) => void) => void,
  planIndex: number,
  slotCount: number,
  selectSlot: (slotIndex: number) => void,
): PlanEdits {
  return {
    renamePlan: (planId) =>
      editPlans((draftPlans) => {
        draftPlans[planIndex].id = planId;
      }),
    editSlot: (slotIndex, recipe: (slot: PlanSlot) => void) => editPlans((draftPlans) => recipe(draftPlans[planIndex].slots[slotIndex])),
    addSlot: () => {
      editPlans((draftPlans) => void addSlot(draftPlans[planIndex]));
      selectSlot(slotCount);
    },
    copySlot: (slotIndex) => {
      editPlans((draftPlans) => void copySlot(draftPlans[planIndex], slotIndex));
      selectSlot(slotIndex + 1);
    },
    removeSlot: (slotIndex) => {
      editPlans((draftPlans) => removeSlot(draftPlans[planIndex], slotIndex));
      selectSlot(Math.max(0, slotIndex - 1));
    },
    moveSlot: (from, to) => {
      editPlans((draftPlans) => moveSlot(draftPlans[planIndex], from, to));
      selectSlot(to);
    },
  };
}
