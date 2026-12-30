import { MultiSelect, Text } from '@mantine/core';
import { auraIds, aurasWithIds, type AuraOption } from './model/auras.ts';

const DROPDOWN_WIDTH = 420;
const DROPDOWN_HEIGHT = 420;

interface AuraSelectProps {
  label: string;
  auras: string;
  auraOptions: readonly AuraOption[];
  placeholder: string;
  onChange: (auras: string) => void;
}

export function AuraSelect({ label, auras, auraOptions, placeholder, onChange }: AuraSelectProps) {
  const picked = [...new Set(auraIds(auras))];
  const tooltipLinesById = new Map(auraOptions.map((option) => [option.id, option.tooltipLines]));
  return (
    <MultiSelect
      size="xs"
      aria-label={label}
      placeholder={picked.length === 0 ? placeholder : undefined}
      data={auraOptions.map((option) => ({ value: option.id, label: option.name }))}
      value={picked}
      onChange={(ids) => onChange(aurasWithIds(auras, ids))}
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
      style={{ flex: 1, minWidth: 0 }}
    />
  );
}
