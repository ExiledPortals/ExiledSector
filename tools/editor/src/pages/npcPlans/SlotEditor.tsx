import { Alert, Fieldset, SimpleGrid, Stack } from '@mantine/core';
import { IconAlertTriangle } from '@tabler/icons-react';
import type { ReactNode } from 'react';
import { CommitTextarea, CommitTextInput } from '../../shared/CommitInputs.tsx';
import { splitList } from '../../shared/csv.ts';
import { FIELD_INFO } from './fieldInfo.ts';
import { FieldLabel } from './FieldLabel.tsx';
import { joinList, type PlanSlot } from './model/plans.ts';
import type { NamedOption, SlotOptions } from './model/slotOptions.ts';
import { NamedMultiSelect, NamedSelect } from './NamedPickers.tsx';
import { WeightedListInput } from './WeightedListInput.tsx';

interface SlotEditorProps {
  slot: PlanSlot;
  issues: readonly string[];
  options: SlotOptions;
  onEdit: (recipe: (slot: PlanSlot) => void) => void;
}

type ListField = 'hulls' | 'complement' | 'pressure' | 'spike' | 'finisher';
type PickField = 'main' | 'range' | 'role' | 'job';
type TextField = ListField | PickField | 'slot' | 'share' | 'safetyOverrides' | 'convertedHangar' | 'note' | 'treeFocus' | 'officerSkills';

function EditorSection({ title, children }: { title: string; children: ReactNode }) {
  return (
    <Fieldset legend={title} p="sm" variant="filled">
      <Stack gap="xs">{children}</Stack>
    </Fieldset>
  );
}

export function SlotEditor({ slot, issues, options, onEdit }: SlotEditorProps) {
  const setText = (field: TextField, text: string) =>
    onEdit((draft) => {
      draft[field] = text.trim();
    });
  const listInput = (field: ListField, label: string, info: string, choices: readonly NamedOption[]) => (
    <NamedMultiSelect
      label={<FieldLabel text={label} info={info} />}
      options={choices}
      values={splitList(slot[field])}
      onChange={(picked) => setText(field, joinList(picked))}
    />
  );
  const pickInput = (field: PickField, label: string, info: string, choices: readonly NamedOption[]) => (
    <NamedSelect label={<FieldLabel text={label} info={info} />} options={choices} value={slot[field]} onChange={(picked) => setText(field, picked)} />
  );
  const textInput = (field: 'slot' | 'share' | 'safetyOverrides' | 'convertedHangar', label: string, info: string, placeholder?: string) => (
    <CommitTextInput
      size="xs"
      label={<FieldLabel text={label} info={info} />}
      placeholder={placeholder}
      value={slot[field]}
      onCommit={(text) => setText(field, text)}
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
      <EditorSection title="Which ships">
        <SimpleGrid cols={2} spacing="sm" verticalSpacing="xs">
          {textInput('slot', 'Slot id', FIELD_INFO.slotId)}
          {textInput('share', 'Share', FIELD_INFO.share, `0.2-0.4, 0.3 or ${options.npcPlans.restShare}`)}
        </SimpleGrid>
        {listInput('hulls', 'Hulls', FIELD_INFO.hulls, options.hulls)}
      </EditorSection>
      <EditorSection title="How it fights">
        <SimpleGrid cols={3} spacing="sm" verticalSpacing="xs">
          {pickInput('main', 'Main group', FIELD_INFO.main, options.groups)}
          {listInput('complement', 'Complement groups', FIELD_INFO.complement, options.groups)}
          {pickInput('range', 'Range', FIELD_INFO.range, options.ranges)}
        </SimpleGrid>
      </EditorSection>
      <EditorSection title="Damage jobs">
        <SimpleGrid cols={3} spacing="sm" verticalSpacing="xs">
          {listInput('pressure', 'Pressure', FIELD_INFO.pressure, options.groups)}
          {listInput('spike', 'Spike', FIELD_INFO.spike, options.groups)}
          {listInput('finisher', 'Armour cracking', FIELD_INFO.finisher, options.groups)}
        </SimpleGrid>
      </EditorSection>
      <EditorSection title="Build">
        <SimpleGrid cols={2} spacing="sm" verticalSpacing="xs">
          {pickInput('role', 'Role', FIELD_INFO.role, options.roles)}
          {pickInput('job', 'Job', FIELD_INFO.job, options.jobs)}
          <WeightedListInput
            label="Tree focus"
            info={FIELD_INFO.treeFocus}
            value={slot.treeFocus}
            options={options.treeFocusTags}
            onChange={(text) => setText('treeFocus', text)}
          />
          <WeightedListInput
            label="Officer skills"
            info={FIELD_INFO.officerSkills}
            value={slot.officerSkills}
            options={options.officerSkills}
            onChange={(text) => setText('officerSkills', text)}
          />
        </SimpleGrid>
      </EditorSection>
      <EditorSection title="Extras">
        <SimpleGrid cols={2} spacing="sm" verticalSpacing="xs">
          {textInput('safetyOverrides', 'Safety Overrides chance', FIELD_INFO.safetyOverrides)}
          {textInput('convertedHangar', 'Converted Hangar chance', FIELD_INFO.convertedHangar)}
        </SimpleGrid>
        <CommitTextarea size="xs" label={<FieldLabel text="Note" info={FIELD_INFO.note} />} value={slot.note} onCommit={(text) => setText('note', text)} />
      </EditorSection>
    </Stack>
  );
}
