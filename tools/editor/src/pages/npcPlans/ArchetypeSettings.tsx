import { Group, NumberInput, Slider, Text, Tooltip } from '@mantine/core';
import { useEffect, useState } from 'react';
import { clampTech, formatTech, parseTechPosition, TECH_LEVELS, TECH_MAX, TECH_MIN } from '../../shared/techLine.ts';
import { reachedFactions, type TechPlacement } from '../factionTech/model/factionTech.ts';
import { splashChanceFromPercent, splashChancePercent, type ElitePlan } from './model/plans.ts';

const TECH_SLIDER_WIDTH = 170;
const TECH_INPUT_WIDTH = 64;
const SPLASH_INPUT_WIDTH = 76;
const TOOLTIP_WIDTH = 340;
const PERCENT = 100;
const UNPLACED_TECH_POSITION = 50;
const TECH_NOTE =
  'Where this archetype sits from low tech (0) to high tech (100). Every market faction within reach of it can roll the archetype. Faction positions are on the Faction tech page.';
const SPLASH_NOTE =
  "How often each ship in this archetype's fleets swaps a weapon or wing for one its faction does not know. Empty uses the fleet's splash rates. Automated ships never splash.";


export interface ArchetypeEdits {
  techPlacement: TechPlacement | null;
  onTech: (planId: string, position: number) => void;
  onSplashChance: (planId: string, splashChance: string) => void;
  onAuras: (planId: string, auras: string) => void;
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

  return (
    <Group gap="md" wrap="nowrap" align="center">
      <Group gap={6} wrap="nowrap">

        <Tooltip multiline maw={TOOLTIP_WIDTH} label={TECH_NOTE}>
          <Text size="xs" fw={700}>
            Tech
          </Text>
        </Tooltip>
        <TechSlider
          planId={elitePlan.id}
          position={parseTechPosition(elitePlan.tech) ?? UNPLACED_TECH_POSITION}
          techPlacement={edits.techPlacement}
          onTech={(position) => edits.onTech(elitePlan.id, position)}
        />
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
  techPlacement: TechPlacement | null;
  onTech: (position: number) => void;
}

function TechSlider({ planId, position, techPlacement, onTech }: TechSliderProps) {
  const [dragged, setDragged] = useState(position);
  useEffect(() => setDragged(position), [position]);
  const reach = techPlacement?.reach ?? 0;
  const bandStart = clampTech(dragged - reach);
  const bandEnd = clampTech(dragged + reach);
  const reached = techPlacement ? reachedFactions(techPlacement, dragged) : null;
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
