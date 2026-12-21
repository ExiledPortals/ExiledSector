import { Group, Select } from '@mantine/core';
import { withCurrentOption } from '../../shared/arrays.ts';
import { CommitTextInput } from '../../shared/CommitInputs.tsx';
import { EditableRows } from '../../shared/EditableRows.tsx';
import { formatWeights, parseWeights, type WeightedEntry } from './model/plans.ts';

const NEW_ENTRY_WEIGHT = '1';
const WEIGHT_WIDTH = 80;

interface WeightedListInputProps {
  label: string;
  value: string;
  options: readonly string[];
  onChange: (text: string) => void;
}

export function WeightedListInput({ label, value, options, onChange }: WeightedListInputProps) {
  const entries = parseWeights(value);
  const editEntries = (recipe: (rows: WeightedEntry[]) => void) => {
    const edited = parseWeights(value);
    recipe(edited);
    onChange(formatWeights(edited));
  };
  return (
    <EditableRows
      label={label}
      rows={entries}
      emptyText="None"
      addLabel="Add entry"
      newRow={() => ({ id: options.find((option) => !entries.some((entry) => entry.id === option)) ?? '', weight: NEW_ENTRY_WEIGHT })}
      onEditRows={editEntries}
      renderRow={(entry, index, { editRow, rowButtons }) => (
        <Group gap={6} wrap="nowrap">
          <Select
            size="xs"
            searchable
            flex={1}
            aria-label={`${label} ${index + 1}`}
            data={[...withCurrentOption(options, entry.id)]}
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
