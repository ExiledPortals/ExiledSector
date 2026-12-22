import { Button, Group, Loader, Stack, Text } from '@mantine/core';
import { IconDice5 } from '@tabler/icons-react';
import { useState } from 'react';
import { fetchSlotExamples, rerolledSeed, wantedMainGroup, type SampleSettings, type SlotExamplesResult } from './model/sampleFleets.ts';
import type { PlanSlot, ShipBuild } from './model/plans.ts';
import { SampleShipRow } from './SampleShipRow.tsx';
import { useSampleRequest } from './useSampleRequest.ts';

interface SlotExamplesProps {
  planId: string;
  slot: PlanSlot;
  builds: readonly ShipBuild[];
  settings: SampleSettings;
  onSettings: (settings: SampleSettings) => void;
}

function hullCountText(result: SlotExamplesResult, hasBuildaround: boolean): string {
  const fitting = `${result.fittingHulls} ${result.fittingHulls === 1 ? 'hull fits' : 'hulls fit'}`;
  return hasBuildaround ? `${fitting}, ${result.turnedAwayHulls} turned away by the buildaround` : fitting;
}

export function SlotExamples({ planId, slot, builds, settings, onSettings }: SlotExamplesProps) {
  const [examples, runExamples] = useSampleRequest<SlotExamplesResult>();
  const [builtSeed, setBuiltSeed] = useState(settings.seed);
  const buildExamples = (exampleSettings: SampleSettings) => {
    setBuiltSeed(exampleSettings.seed);
    runExamples(() => fetchSlotExamples(planId, slot.slot, exampleSettings));
  };
  const reroll = () => {
    const rerolled = { ...settings, seed: rerolledSeed(settings.seed) };
    onSettings(rerolled);
    buildExamples(rerolled);
  };
  return (
    <Stack gap={4} aria-label={`${slot.slot} examples`}>
      <Group gap="xs">
        <Text size="xs" fw={700}>
          Examples
        </Text>
        <Button size="compact-xs" variant="light" onClick={() => buildExamples(settings)} disabled={settings.faction === ''} aria-label={`Build ${slot.slot} examples`}>
          Build
        </Button>
        <Button
          size="compact-xs"
          variant="default"
          leftSection={<IconDice5 size={12} />}
          onClick={reroll}
          disabled={settings.faction === ''}
          aria-label={`Reroll ${slot.slot} examples`}
        >
          Reroll
        </Button>
        {examples.status === 'done' ? (
          <Text size="xs" c="dimmed">
            {hullCountText(examples.result, slot.buildaround !== '')}, seed {builtSeed}
          </Text>
        ) : null}
      </Group>
      {examples.status === 'loading' ? (
        <Group gap="xs">
          <Loader size="xs" />
          <Text size="xs" c="dimmed">
            Building example ships...
          </Text>
        </Group>
      ) : null}
      {examples.status === 'note' ? (
        <Text size="xs" c="dimmed">
          {examples.note}
        </Text>
      ) : null}
      {examples.status === 'done'
        ? examples.result.ships.map((ship) => (
            <SampleShipRow key={ship.name} ship={ship} wantedMain={wantedMainGroup(ship, builds)} content={examples.result.content} />
          ))
        : null}
    </Stack>
  );
}
