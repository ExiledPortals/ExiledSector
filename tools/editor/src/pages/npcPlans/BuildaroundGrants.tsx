import { Group, NumberInput, Stack, Text, Tooltip } from '@mantine/core';
import { AuraSelect, type AuraEdits } from './AuraSelect.tsx';
import type { Buildaround } from './model/plans.ts';

const INPUT_WIDTH = 64;
const TOOLTIP_WIDTH = 300;
const MAX_PERCENT = 100;
const MAX_AURA_SHIPS = 30;
const DEFAULT_AURA_SHIPS = '1';
const CRITICAL_STRIKE_NOTE = 'Critical strike chance every ship of this buildaround starts with. Their trees then favour critical strike nodes.';
const AURA_COUNT_NOTE = 'How many auras each aura ship of this buildaround carries. Their trees then take flux reservation nodes.';
const AURA_SHIPS_NOTE = 'How many ships per fleet carry the auras, largest first. The others follow the buildaround without auras.';

export type BuildaroundGrantFields = Pick<Buildaround, 'criticalStrikeChance' | 'auraCount' | 'auraShips'>;

export interface BuildaroundEdits {
  auraEdits: AuraEdits;
  onGrants: (buildaroundId: string, changes: Partial<BuildaroundGrantFields>) => void;
}

interface GrantInputProps {
  text: string;
  note: string;
  label: string;
  value: number | '';
  min: number;
  max: number;
  suffix?: string;
  placeholder?: string;
  onChange: (cell: string) => void;
}

function GrantInput({ text, note, label, value, min, max, suffix, placeholder, onChange }: GrantInputProps) {
  return (
    <Group gap={4} wrap="nowrap">
      <Tooltip multiline maw={TOOLTIP_WIDTH} label={note}>
        <Text size="xs" c="dimmed">
          {text}
        </Text>
      </Tooltip>
      <NumberInput
        size="xs"
        w={INPUT_WIDTH}
        aria-label={label}
        suffix={suffix}
        placeholder={placeholder}
        min={min}
        max={max}
        clampBehavior="strict"
        allowDecimal={false}
        allowNegative={false}
        value={value}
        onChange={(changed) => onChange(changed === '' || Number(changed) === 0 ? '' : String(changed))}
      />
    </Group>
  );
}

function shownNumber(cell: string): number | '' {
  const number = Number(cell);
  return cell.trim() === '' || !Number.isFinite(number) ? '' : number;
}

interface BuildaroundGrantsProps {
  slotId: string;
  buildaround: Buildaround;
  maxAuras: number;
  edits: BuildaroundEdits;
}

export function BuildaroundGrants({ slotId, buildaround, maxAuras, edits }: BuildaroundGrantsProps) {
  const labelStart = `${slotId} ${buildaround.id}`;
  const change = (changes: Partial<BuildaroundGrantFields>) => edits.onGrants(buildaround.id, changes);
  return (
    <Stack gap={4}>
      <Group gap="xs">
        <GrantInput
          text="Base crit"
          note={CRITICAL_STRIKE_NOTE}
          label={`${labelStart} base crit`}
          value={shownNumber(buildaround.criticalStrikeChance)}
          min={0}
          max={MAX_PERCENT}
          suffix="%"
          onChange={(criticalStrikeChance) => change({ criticalStrikeChance })}
        />
        <GrantInput
          text="Auras"
          note={AURA_COUNT_NOTE}
          label={`${labelStart} auras`}
          value={shownNumber(buildaround.auraCount)}
          min={0}
          max={maxAuras}
          onChange={(auraCount) => change({ auraCount })}
        />
        {buildaround.auraCount === '' ? null : (
          <GrantInput
            text="Aura ships"
            note={AURA_SHIPS_NOTE}
            label={`${labelStart} aura ships`}
            value={shownNumber(buildaround.auraShips)}
            placeholder={DEFAULT_AURA_SHIPS}
            min={1}
            max={MAX_AURA_SHIPS}
            onChange={(auraShips) => change({ auraShips })}
          />
        )}
      </Group>
      {buildaround.auraCount === '' ? null : (
        <AuraSelect
          label={`${labelStart} aura list`}
          owner={{ kind: 'buildaround', id: buildaround.id }}
          auras={buildaround.auras}
          placeholder="The archetype's auras"
          edits={edits.auraEdits}
        />
      )}
    </Stack>
  );
}
