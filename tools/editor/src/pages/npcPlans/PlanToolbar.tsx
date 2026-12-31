import { ActionIcon, Button, Group, NumberInput, SegmentedControl, Select, Tooltip } from '@mantine/core';
import { IconDice5, IconPlus } from '@tabler/icons-react';
import type { ModdedContent, SampleContent } from '../../shared/sampleContent/sampleContent.ts';
import { SampleContentSwitch } from '../../shared/sampleContent/SampleContentSwitch.tsx';
import { DEFAULT_FLEET_POINTS, fleetTypeName, randomSeed, type GateSetting, type SampleSettings } from './model/sampleFleets.ts';
import type { FactionOption } from './model/workspace.ts';

const INPUT_WIDTH = 110;
const WIDE_INPUT_WIDTH = 180;
const NOTE_WIDTH = 340;
const GATE_OPTIONS = [
  { value: 'met', label: 'Gates met' },
  { value: 'unmet', label: 'Gates not met' },
];
const GATES_NOTE =
  'Node gates as after the player has met every one of them, or as in a new game before any. A buildaround whose required node waits behind an unmet gate is not used, so its slot stays empty.';
const GENERATE_MORE_NOTE = 'Adds another fleet with the next seed to the columns.';

function whole(value: number | string, fallback: number): number {
  const number = typeof value === 'number' ? value : Number(value);
  return Number.isFinite(number) && value !== '' ? Math.round(number) : fallback;
}

interface PlanToolbarProps {
  factions: readonly FactionOption[];
  fleetTypes: readonly string[];
  settings: SampleSettings;
  onSettings: (settings: SampleSettings) => void;
  generating: boolean;
  canGenerateMore: boolean;
  onGenerate: () => void;
  onGenerateMore: () => void;
  unsaved: boolean;
  modded: ModdedContent | null;
  moddedLoading: boolean;
  moddedNote: string | null;
  onContent: (content: SampleContent) => void;
}

export function PlanToolbar(props: PlanToolbarProps) {
  const { factions, fleetTypes, settings, onSettings, generating, canGenerateMore, onGenerate, onGenerateMore, unsaved, modded, moddedLoading, moddedNote, onContent } = props;
  const noFaction = factions.length === 0;
  return (
    <Group gap="xs" align="flex-end" aria-label="Generate fleet">
      {factions.length > 1 ? (
        <Select
          size="xs"
          w={WIDE_INPUT_WIDTH}
          label="Faction"
          allowDeselect={false}
          data={factions}
          value={settings.faction}
          onChange={(faction) => onSettings({ ...settings, faction: faction ?? settings.faction })}
        />
      ) : null}
      <Select
        size="xs"
        w={WIDE_INPUT_WIDTH}
        label="Fleet type"
        allowDeselect={false}
        data={fleetTypes.map((fleetType) => ({ value: fleetType, label: fleetTypeName(fleetType) }))}
        value={settings.fleetType}
        onChange={(fleetType) => onSettings({ ...settings, fleetType: fleetType ?? settings.fleetType })}
      />
      <NumberInput
        size="xs"
        w={INPUT_WIDTH}
        label="Fleet points"
        min={1}
        value={settings.fleetPoints}
        onChange={(value) => onSettings({ ...settings, fleetPoints: whole(value, DEFAULT_FLEET_POINTS) })}
      />
      <NumberInput
        size="xs"
        w={INPUT_WIDTH}
        label="Level"
        placeholder="as in game"
        min={1}
        value={settings.level ?? ''}
        onChange={(value) => onSettings({ ...settings, level: value === '' ? null : whole(value, 1) })}
      />
      <NumberInput size="xs" w={INPUT_WIDTH} label="Seed" min={1} value={settings.seed} onChange={(value) => onSettings({ ...settings, seed: whole(value, settings.seed) })} />
      <Tooltip label="Random seed">
        <ActionIcon size="input-xs" variant="default" aria-label="Random seed" onClick={() => onSettings({ ...settings, seed: randomSeed() })}>
          <IconDice5 size={16} />
        </ActionIcon>
      </Tooltip>
      <Button size="xs" onClick={onGenerate} loading={generating} disabled={noFaction}>
        {unsaved ? 'Save and generate' : 'Generate'}
      </Button>
      <Tooltip label={GENERATE_MORE_NOTE}>
        <Button size="xs" variant="default" leftSection={<IconPlus size={14} />} onClick={onGenerateMore} disabled={noFaction || generating || !canGenerateMore}>
          Generate more
        </Button>
      </Tooltip>
      <Tooltip label={GATES_NOTE} multiline maw={NOTE_WIDTH}>
        <SegmentedControl
          size="xs"
          aria-label="Gates"
          data={GATE_OPTIONS}
          value={settings.gates}
          onChange={(gates) => onSettings({ ...settings, gates: gates as GateSetting })}
        />
      </Tooltip>
      <SampleContentSwitch content={settings.content} modded={modded} loading={moddedLoading} note={moddedNote} onContent={onContent} />
    </Group>
  );
}
