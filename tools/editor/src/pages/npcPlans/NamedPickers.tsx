import { Group, MultiSelect, Select, Stack, Text, type ComboboxItem, type ComboboxLikeRenderOptionInput, type OptionsFilter } from '@mantine/core';
import type { ReactNode } from 'react';
import type { NamedOption } from './model/slotOptions.ts';

const DROPDOWN_HEIGHT = 320;

function pickerData(options: readonly NamedOption[], currentValues: readonly string[]): ComboboxItem[] {
  const known = new Set(options.map((option) => option.value));
  const unknown = currentValues.filter((value) => value !== '' && !known.has(value)).map((value) => ({ value, label: `${value} (unknown)` }));
  return [...unknown, ...options.map(({ value, label }) => ({ value, label }))];
}

const matchLabelOrId: OptionsFilter = ({ options, search }) => {
  const needle = search.trim().toLowerCase();
  return options.filter((option) => 'value' in option && (option.label.toLowerCase().includes(needle) || option.value.toLowerCase().includes(needle)));
};

function optionRenderer(options: readonly NamedOption[]) {
  const optionsByValue = new Map(options.map((option) => [option.value, option]));
  return function NamedOptionView({ option }: ComboboxLikeRenderOptionInput<ComboboxItem>) {
    const description = optionsByValue.get(option.value)?.description;
    return (
      <Stack gap={0}>
        <Group gap={6} wrap="nowrap">
          <Text size="sm">{option.label}</Text>
          {option.label === option.value || !optionsByValue.has(option.value) ? null : (
            <Text size="xs" c="dimmed" ff="monospace">
              {option.value}
            </Text>
          )}
        </Group>
        {description ? (
          <Text size="xs" c="dimmed">
            {description}
          </Text>
        ) : null}
      </Stack>
    );
  };
}

interface NamedSelectProps {
  label?: ReactNode;
  ariaLabel?: string;
  options: readonly NamedOption[];
  value: string;
  onChange: (value: string) => void;
  flex?: number;
}

export function NamedSelect({ label, ariaLabel, options, value, onChange, flex }: NamedSelectProps) {
  return (
    <Select
      size="xs"
      label={label}
      aria-label={ariaLabel}
      flex={flex}
      searchable
      maxDropdownHeight={DROPDOWN_HEIGHT}
      data={pickerData(options, [value])}
      value={value === '' ? null : value}
      filter={matchLabelOrId}
      renderOption={optionRenderer(options)}
      onChange={(picked) => onChange(picked ?? '')}
    />
  );
}

interface NamedMultiSelectProps {
  label: ReactNode;
  options: readonly NamedOption[];
  values: readonly string[];
  onChange: (values: string[]) => void;
}

export function NamedMultiSelect({ label, options, values, onChange }: NamedMultiSelectProps) {
  return (
    <MultiSelect
      size="xs"
      label={label}
      searchable
      maxDropdownHeight={DROPDOWN_HEIGHT}
      data={pickerData(options, values)}
      value={[...values]}
      filter={matchLabelOrId}
      renderOption={optionRenderer(options)}
      onChange={onChange}
    />
  );
}
