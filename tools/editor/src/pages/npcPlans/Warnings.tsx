import { Badge, Group, Text, Tooltip } from '@mantine/core';
import { IconAlertTriangle } from '@tabler/icons-react';

const WARNING_ICON_SIZE = 12;
const WARNING_LIST_WIDTH = 420;

export function WarningCount({ warnings, label }: { warnings: readonly string[]; label: string }) {
  if (warnings.length === 0) {
    return null;
  }
  return (
    <Tooltip multiline maw={WARNING_LIST_WIDTH} label={warnings.map((warning) => <div key={warning}>{warning}</div>)}>
      <Badge size="sm" color="orange" variant="filled" leftSection={<IconAlertTriangle size={11} />} aria-label={`${label} warnings`}>
        {warnings.length} {warnings.length === 1 ? 'warning' : 'warnings'}
      </Badge>
    </Tooltip>
  );
}

export function InlineWarnings({ warnings, label }: { warnings: readonly string[]; label: string }) {
  if (warnings.length === 0) {
    return null;
  }
  return (
    <Group gap={4} wrap="nowrap" align="flex-start" aria-label={`${label} warnings`}>
      <IconAlertTriangle size={WARNING_ICON_SIZE} color="var(--mantine-color-orange-text)" style={{ flexShrink: 0, marginTop: 2 }} />
      <Text size="xs" c="orange">
        {warnings.join('; ')}
      </Text>
    </Group>
  );
}
