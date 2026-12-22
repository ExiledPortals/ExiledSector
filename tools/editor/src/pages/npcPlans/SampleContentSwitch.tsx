import { Group, Loader, SegmentedControl, Stack, Text, Tooltip } from '@mantine/core';
import { modListSummary, type ModListContent, type SampleContent } from './model/sampleFleets.ts';

const SUMMARY_WIDTH = 360;
const CONTENT_OPTIONS = [
  { value: 'vanilla', label: 'Vanilla' },
  { value: 'modlist', label: 'C: modlist' },
];
const SWITCH_NOTE = 'Builds the sample fleet and slot examples from the base game, or from the base game plus the mods enabled on the C: install.';
const LOADING_NOTE = 'Loading the mods enabled on the C: install. The first load takes about two minutes.';

interface SampleContentSwitchProps {
  content: SampleContent;
  modList: ModListContent | null;
  loading: boolean;
  note: string | null;
  onContent: (content: SampleContent) => void;
}

export function SampleContentSwitch({ content, modList, loading, note, onContent }: SampleContentSwitchProps) {
  const lines = [SWITCH_NOTE, ...(content === 'modlist' && modList ? modListSummary(modList) : [])];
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
          <Loader size="xs" aria-label="Loading the C: modlist" />
        </Tooltip>
      ) : null}
      {note ? (
        <Text size="xs" c="red" aria-label="Modlist problem">
          {note}
        </Text>
      ) : null}
    </Group>
  );
}
