import { Checkbox, Group, NumberInput, Slider, Text, Tooltip } from '@mantine/core';
import { useEffect, useState } from 'react';
import { clampTech, formatTech, parseTechPosition, TECH_LEVELS, TECH_MAX, TECH_MIN } from '../../shared/techLine.ts';
import { reachedFactions, type FactionTechRow } from '../factionTech/model/factionTech.ts';
import { splashChanceFromPercent, splashChancePercent, type ElitePlan } from './model/plans.ts';

const TECH_SLIDER_WIDTH = 170;
const TECH_INPUT_WIDTH = 64;
const SPLASH_INPUT_WIDTH = 76;
const TOOLTIP_WIDTH = 340;
const PERCENT = 100;
const NEW_TECH_POSITION = 50;
const TECH_NOTE =
  'Where this archetype sits from low tech (0) to high tech (100). Every faction within reach of it rolls the archetype, except automated ones; factions it names keep their own weight. Unticked, it rolls by name and volume alone. Faction positions are on the Faction tech page.';
const SPLASH_NOTE =
  "How often each ship in this archetype's fleets swaps a weapon or wing for one its faction does not know. Empty uses the fleet's splash rates. Automated ships never splash.";

export interface TechPlacement {
  rows: FactionTechRow[] | null;
  reach: number | null;
}

export interface ArchetypeEdits {
  techPlacement: TechPlacement;
  onTech: (planId: string, position: number | null) => void;
  onSplashChance: (planId: string, splashChance: string) => void;
}

function percentOf(value: number | string): number | null {
  const number = typeof value === 'number' ? value : Number(value);
  return value === '' || !Number.isFinite(number) ? null : Math.max(0, Math.min(PERCENT, Math.round(number)));
}

interface ArchetypeSettingsProps {
  elitePlan: ElitePlan;
  edits: ArchetypeEdits;
}

export function ArchetypeSettings({ elitePlan, edits }: ArchetypeSettingsProps) {
  const savedPosition = parseTechPosition(elitePlan.tech);
  const onTech = (position: number | null) => edits.onTech(elitePlan.id, position);
  return (
    <Group gap="md" wrap="nowrap" align="center">
      <Group gap={6} wrap="nowrap">
        <Checkbox
          size="xs"
          aria-label={`${elitePlan.id} rolls by tech`}
          checked={savedPosition !== null}
          onChange={(event) => onTech(event.currentTarget.checked ? NEW_TECH_POSITION : null)}
        />
        <Tooltip multiline maw={TOOLTIP_WIDTH} label={TECH_NOTE}>
          <Text size="xs" fw={700}>
            Tech
          </Text>
        </Tooltip>
        {savedPosition === null ? null : <TechSlider planId={elitePlan.id} position={savedPosition} techPlacement={edits.techPlacement} onTech={onTech} />}
      </Group>
      <Group gap={6} wrap="nowrap">
        <Tooltip multiline maw={TOOLTIP_WIDTH} label={SPLASH_NOTE}>
          <Text size="xs" fw={700}>
            Splash
          </Text>
        </Tooltip>
        <NumberInput
          size="xs"
          w={SPLASH_INPUT_WIDTH}
          aria-label={`${elitePlan.id} splash chance`}
          suffix="%"
          min={0}
          max={PERCENT}
          allowDecimal={false}
          value={splashChancePercent(elitePlan.splashChance) ?? ''}
          onChange={(value) => edits.onSplashChance(elitePlan.id, splashChanceFromPercent(percentOf(value)))}
        />
      </Group>
    </Group>
  );
}

interface TechSliderProps {
  planId: string;
  position: number;
  techPlacement: TechPlacement;
  onTech: (position: number | null) => void;
}

function TechSlider({ planId, position, techPlacement, onTech }: TechSliderProps) {
  const [dragged, setDragged] = useState(position);
  useEffect(() => setDragged(position), [position]);
  const { rows, reach } = techPlacement;
  const bandStart = reach === null ? dragged : clampTech(dragged - reach);
  const bandEnd = reach === null ? dragged : clampTech(dragged + reach);
  const reached = rows && reach !== null ? reachedFactions(rows, dragged, reach) : null;
  return (
    <>
      <Slider
        w={TECH_SLIDER_WIDTH}
        size="sm"
        min={TECH_MIN}
        max={TECH_MAX}
        step={1}
        label={null}
        marks={TECH_LEVELS.map((techLevel) => ({ value: techLevel.position }))}
        thumbLabel={`${planId} tech slider`}
        value={dragged}
        onChange={setDragged}
        onChangeEnd={(value) => onTech(value)}
        styles={{ bar: { insetInlineStart: `${bandStart}%`, width: `${bandEnd - bandStart}%`, opacity: 0.45 } }}
      />
      <NumberInput
        size="xs"
        w={TECH_INPUT_WIDTH}
        aria-label={`${planId} tech`}
        min={TECH_MIN}
        max={TECH_MAX}
        allowDecimal={false}
        allowNegative={false}
        value={position}
        onChange={(value) => {
          if (value !== '' && Number.isFinite(Number(value))) {
            onTech(clampTech(Number(value)));
          }
        }}
      />
      {reached === null ? null : (
        <Tooltip
          multiline
          maw={TOOLTIP_WIDTH}
          label={`${formatTech(bandStart)} to ${formatTech(bandEnd)}: ${reached.map((row) => row.faction.name).join(', ') || 'no faction'}`}
        >
          <Text size="xs" c="dimmed" aria-label={`${planId} reached factions`}>
            {`${reached.length} ${reached.length === 1 ? 'faction' : 'factions'}`}
          </Text>
        </Tooltip>
      )}
    </>
  );
}
