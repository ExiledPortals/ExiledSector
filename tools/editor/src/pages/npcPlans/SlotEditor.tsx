import { Alert, MultiSelect, Select, SimpleGrid, Stack } from '@mantine/core';
import { IconAlertTriangle } from '@tabler/icons-react';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { withCurrentOption, withCurrentOptions } from '../../shared/arrays.ts';
import { CommitTextarea, CommitTextInput } from '../../shared/CommitInputs.tsx';
import { splitList } from '../../shared/csv.ts';
import { joinList, type PlanSlot } from './model/plans.ts';
import { WeightedListInput } from './WeightedListInput.tsx';

export interface SlotOptions {
  npcPlans: NpcPlanVocabulary;
  roleIds: readonly string[];
  jobIds: readonly string[];
  treeFocusTags: readonly string[];
}

interface SlotEditorProps {
  slot: PlanSlot;
  issues: readonly string[];
  options: SlotOptions;
  onEdit: (recipe: (slot: PlanSlot) => void) => void;
}

type ListField = 'hulls' | 'complement' | 'pressure' | 'spike' | 'finisher';
type TextField = ListField | 'slot' | 'share' | 'safetyOverrides' | 'convertedHangar' | 'note' | 'main' | 'range' | 'role' | 'job' | 'treeFocus' | 'officerSkills';

function hullOptions(npcPlans: NpcPlanVocabulary): string[] {
  return [...npcPlans.hullSizes, ...npcPlans.hullFacts, ...npcPlans.hullFacts.map((fact) => `${npcPlans.notFactPrefix}${fact}`)];
}

export function SlotEditor({ slot, issues, options, onEdit }: SlotEditorProps) {
  const { npcPlans } = options;
  const setText = (field: TextField, text: string) =>
    onEdit((draft) => {
      draft[field] = text.trim();
    });
  const listInput = (field: ListField, label: string, choices: readonly string[]) => (
    <MultiSelect
      size="xs"
      label={label}
      searchable
      data={[...withCurrentOptions(choices, splitList(slot[field]))]}
      value={splitList(slot[field])}
      onChange={(picked) => setText(field, joinList(picked))}
    />
  );
  const pickInput = (field: 'main' | 'range' | 'role' | 'job', label: string, choices: readonly string[]) => (
    <Select
      size="xs"
      label={label}
      searchable
      data={[...withCurrentOption(choices, slot[field])]}
      value={slot[field] === '' ? null : slot[field]}
      onChange={(picked) => setText(field, picked ?? '')}
    />
  );
  return (
    <Stack gap="sm">
      {issues.length > 0 ? (
        <Alert color="orange" icon={<IconAlertTriangle />} p="xs" title="Warnings" aria-label="Slot warnings">
          {issues.map((issue) => (
            <div key={issue}>{issue}</div>
          ))}
        </Alert>
      ) : null}
      <SimpleGrid cols={3} spacing="sm" verticalSpacing="xs">
        <CommitTextInput size="xs" label="Slot id" value={slot.slot} onCommit={(text) => setText('slot', text)} />
        <CommitTextInput
          size="xs"
          label="Share"
          placeholder={`0.2-0.4, 0.3 or ${npcPlans.restShare}`}
          value={slot.share}
          onCommit={(text) => setText('share', text)}
        />
        {pickInput('range', 'Range', npcPlans.ranges)}
        {listInput('hulls', 'Hulls', hullOptions(npcPlans))}
        {pickInput('main', 'Main group', npcPlans.groups)}
        {listInput('complement', 'Complement groups', npcPlans.groups)}
        {pickInput('role', 'Role', options.roleIds)}
        {pickInput('job', 'Job', options.jobIds)}
        <div />
        {listInput('pressure', 'Pressure groups', npcPlans.groups)}
        {listInput('spike', 'Spike groups', npcPlans.groups)}
        {listInput('finisher', 'Finisher groups', npcPlans.groups)}
        <CommitTextInput size="xs" label="Safety overrides chance" value={slot.safetyOverrides} onCommit={(text) => setText('safetyOverrides', text)} />
        <CommitTextInput size="xs" label="Converted hangar chance" value={slot.convertedHangar} onCommit={(text) => setText('convertedHangar', text)} />
      </SimpleGrid>
      <SimpleGrid cols={2} spacing="sm">
        <WeightedListInput label="Tree focus" value={slot.treeFocus} options={options.treeFocusTags} onChange={(text) => setText('treeFocus', text)} />
        <WeightedListInput label="Officer skills" value={slot.officerSkills} options={npcPlans.officerSkills} onChange={(text) => setText('officerSkills', text)} />
      </SimpleGrid>
      <CommitTextarea size="xs" label="Note" value={slot.note} onCommit={(text) => setText('note', text)} />
    </Stack>
  );
}
