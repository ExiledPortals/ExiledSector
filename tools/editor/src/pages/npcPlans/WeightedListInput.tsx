import { Group } from '@mantine/core';
import { CommitTextInput } from '../../shared/CommitInputs.tsx';
import { EditableRows } from '../../shared/EditableRows.tsx';
import { FieldLabel } from './FieldLabel.tsx';
import { formatWeights, parseWeights, type WeightedEntry } from './model/plans.ts';
import type { NamedOption } from './model/slotOptions.ts';
import { NamedSelect } from './NamedPickers.tsx';

const NEW_ENTRY_WEIGHT = '1';
const WEIGHT_WIDTH = 80;

interface WeightedListInputProps {
  label: string;
  info: string;
  value: string;
  options: readonly NamedOption[];
  onChange: (text: string) => void;
}

export function WeightedListInput({ label, info, value, options, onChange }: WeightedListInputProps) {
  const entries = parseWeights(value);
  const editEntries = (recipe: (rows: WeightedEntry[]) => void) => {
    const edited = parseWeights(value);
    recipe(edited);
    onChange(formatWeights(edited));
  };
  return (
    <EditableRows
      label={<FieldLabel text={label} info={info} />}
      rows={entries}
      emptyText="None"
      addLabel="Add entry"
      newRow={() => ({ id: options.find((option) => !entries.some((entry) => entry.id === option.value))?.value ?? '', weight: NEW_ENTRY_WEIGHT })}
      onEditRows={editEntries}
      renderRow={(entry, index, { editRow, rowButtons }) => (
        <Group gap={6} wrap="nowrap">
          <NamedSelect
            flex={1}
            ariaLabel={`${label} ${index + 1}`}
            options={options}
            value={entry.id}
            onChange={(picked) => {
              if (picked) {
                editRow((row) => {
                  row.id = picked;
                });
              }
            }}
          />
          <CommitTextInput
            size="xs"
            w={WEIGHT_WIDTH}
            aria-label={`${label} ${index + 1} weight`}
            value={entry.weight}
            onCommit={(weight) =>
              editRow((row) => {
                row.weight = weight;
              })
            }
          />
          {rowButtons}
        </Group>
      )}
    />
  );
}
