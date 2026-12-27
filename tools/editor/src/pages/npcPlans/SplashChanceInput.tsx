import { NumberInput, Stack, Text, Tooltip } from '@mantine/core';
import { splashChanceFromPercent, splashChancePercent } from './model/plans.ts';

const INPUT_WIDTH = 96;
const TOOLTIP_WIDTH = 320;
const PERCENT = 100;

function percentOf(value: number | string): number | null {
  const number = typeof value === 'number' ? value : Number(value);
  return value === '' || !Number.isFinite(number) ? null : Math.max(0, Math.min(PERCENT, Math.round(number)));
}

interface SplashChanceInputProps {
  planId: string;
  splashChance: string;
  onChange: (splashChance: string) => void;
}

export function SplashChanceInput({ planId, splashChance, onChange }: SplashChanceInputProps) {
  const percent = splashChancePercent(splashChance);
  return (
    <Stack gap={4} style={{ flexShrink: 0 }}>
      <Tooltip
        multiline
        maw={TOOLTIP_WIDTH}
        label="How often each ship in this plan's elite fleets swaps a weapon or wing for one its faction does not know. Empty uses the fleet's splash rates. Automated ships never splash."
      >
        <Text size="sm" fw={700} w="fit-content">
          Splash chance
        </Text>
      </Tooltip>
      <NumberInput
        size="xs"
        w={INPUT_WIDTH}
        aria-label={`${planId} splash chance`}
        suffix="%"
        min={0}
        max={PERCENT}
        allowDecimal={false}
        value={percent ?? ''}
        onChange={(value) => onChange(splashChanceFromPercent(percentOf(value)))}
      />
    </Stack>
  );
}
