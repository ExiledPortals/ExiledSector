import { Group, MultiSelect, Stack, Text } from '@mantine/core';
import { CommitNumberInput } from '../../shared/CommitInputs.tsx';
import { auraEntries, auraName, type AuraOption } from './model/auras.ts';
import type { AuraOwner } from './model/workspace.ts';

const DROPDOWN_WIDTH = 420;
const DROPDOWN_HEIGHT = 420;
const WEIGHT_INPUT_WIDTH = 48;

export interface AuraEdits {
  auraOptions: readonly AuraOption[];
  onPick: (owner: AuraOwner, auraIds: readonly string[]) => void;
  onWeight: (owner: AuraOwner, auraId: string, weight: string) => void;
}

interface AuraSelectProps {
  label: string;
  owner: AuraOwner;
  auras: string;
  placeholder: string;
  edits: AuraEdits;
}

export function AuraSelect({ label, owner, auras, placeholder, edits }: AuraSelectProps) {
  const listedAuras = auraEntries(auras);
  const tooltipLinesById = new Map(edits.auraOptions.map((option) => [option.id, option.tooltipLines]));
  return (
    <Stack gap={4} style={{ flex: 1, minWidth: 0 }}>
      <MultiSelect
        size="xs"
        aria-label={label}
        placeholder={listedAuras.length === 0 ? placeholder : undefined}
        data={edits.auraOptions.map((option) => ({ value: option.id, label: option.name }))}
        value={listedAuras.map((entry) => entry.id)}
        onChange={(auraIds) => edits.onPick(owner, auraIds)}
        searchable
        maxDropdownHeight={DROPDOWN_HEIGHT}
        comboboxProps={{ width: DROPDOWN_WIDTH, position: 'bottom-start' }}
        renderOption={({ option }) => (
          <div>
            <Text size="sm">{option.label}</Text>
            {(tooltipLinesById.get(option.value) ?? []).map((tooltipLine) => (
              <Text key={tooltipLine} size="xs" c="dimmed">
                {tooltipLine}
              </Text>
            ))}
          </div>
        )}
      />
      {listedAuras.length === 0 ? null : (
        <Group gap="xs">
          {listedAuras.map((entry) => (
            <Group key={entry.id} gap={4} wrap="nowrap">
              <Text size="xs">{auraName(entry.id)}</Text>
              <CommitNumberInput
                size="xs"
                w={WEIGHT_INPUT_WIDTH}
                aria-label={`${label} ${entry.id} weight`}
                placeholder="1"
                value={entry.weight === '' ? null : Number(entry.weight)}
                onCommit={(weight) => {
                  if (Number.isFinite(weight) && weight >= 0) {
                    edits.onWeight(owner, entry.id, String(weight));
                  }
                }}
              />
            </Group>
          ))}
        </Group>
      )}
    </Stack>
  );
}
