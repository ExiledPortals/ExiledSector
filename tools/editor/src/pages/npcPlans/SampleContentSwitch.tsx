import { Group, Loader, SegmentedControl, Stack, Text, Tooltip } from '@mantine/core';
import { moddedSummary, type ModdedContent, type SampleContent } from './model/sampleFleets.ts';

const SUMMARY_WIDTH = 360;
const CONTENT_OPTIONS = [
  { value: 'vanilla', label: 'Vanilla' },
  { value: 'modded', label: 'Modded' },
];
const SWITCH_NOTE =
  'Builds the sample fleets and checks the hulls of each slot from the base game, or from the base game plus the mods enabled in the Starsector install chosen in the sidebar.';
const LOADING_NOTE = 'Loading the mods enabled in the Starsector install. The first load takes about two minutes.';

interface SampleContentSwitchProps {
  content: SampleContent;
  modded: ModdedContent | null;
  loading: boolean;
  note: string | null;
  onContent: (content: SampleContent) => void;
}

export function SampleContentSwitch({ content, modded, loading, note, onContent }: SampleContentSwitchProps) {
  const lines = [SWITCH_NOTE, ...(content === 'modded' && modded ? moddedSummary(modded) : [])];
  return (
    <Group gap={6} wrap="nowrap">
      <Tooltip
        multiline
        maw={SUMMARY_WIDTH}
        label={
          <Stack gap={2} aria-label="Sample content note">
            {lines.map((line) => (
              <Text key={line} size="xs">
                {line}
              </Text>
            ))}
          </Stack>
        }
      >
        <SegmentedControl size="xs" aria-label="Sample content" data={CONTENT_OPTIONS} value={content} onChange={(value) => onContent(value as SampleContent)} />
      </Tooltip>
      {loading ? (
        <Tooltip label={LOADING_NOTE} multiline maw={SUMMARY_WIDTH}>
          <Loader size="xs" aria-label="Loading the modded content" />
        </Tooltip>
      ) : null}
      {note ? (
        <Text size="xs" c="red" aria-label="Modded content problem">
          {note}
        </Text>
      ) : null}
    </Group>
  );
}
