import { Button, Group, Loader, Stack, Text } from '@mantine/core';
import { IconDice5 } from '@tabler/icons-react';
import { useState } from 'react';
import { fetchSlotExamples, rerolledSeed, type SampleSettings, type SlotExamplesResult } from './model/sampleFleets.ts';
import type { PlanSlot } from './model/plans.ts';
import { SampleShipRow } from './SampleShipRow.tsx';
import { useSampleRequest } from './useSampleRequest.ts';

interface SlotExamplesProps {
  planId: string;
  slot: PlanSlot;
  settings: SampleSettings;
  onSettings: (settings: SampleSettings) => void;
}

export function SlotExamples({ planId, slot, settings, onSettings }: SlotExamplesProps) {
  const [examples, runExamples] = useSampleRequest<SlotExamplesResult>();
  const [builtSeed, setBuiltSeed] = useState(settings.seed);
  const build = (exampleSettings: SampleSettings) => {
    setBuiltSeed(exampleSettings.seed);
    runExamples(() => fetchSlotExamples(planId, slot.slot, exampleSettings));
  };
  const reroll = () => {
    const rerolled = { ...settings, seed: rerolledSeed(settings.seed) };
    onSettings(rerolled);
    build(rerolled);
  };
  return (
    <Stack gap={4} aria-label={`${slot.slot} examples`}>
      <Group gap="xs">
        <Text size="xs" fw={700}>
          Examples
        </Text>
        <Button size="compact-xs" variant="light" onClick={() => build(settings)} disabled={settings.faction === ''} aria-label={`Build ${slot.slot} examples`}>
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
            {examples.result.fittingHulls} {examples.result.fittingHulls === 1 ? 'hull fits' : 'hulls fit'}, seed {builtSeed}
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
        ? examples.result.ships.map((ship) => <SampleShipRow key={ship.name} ship={ship} slotMain={slot.main} content={examples.result.content} />)
        : null}
    </Stack>
  );
}
