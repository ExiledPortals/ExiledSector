import { Badge, Group, Text, Tooltip } from '@mantine/core';
import { IconAlertTriangle } from '@tabler/icons-react';
import type { Problem } from './model/checkProblems.ts';

const WARNING_ICON_SIZE = 12;
const WARNING_LIST_WIDTH = 420;

function WarningList({ problems }: { problems: readonly Problem[] }) {
  return (
    <>
      {problems.map((problem) => (
        <div key={problem.message}>{problem.message}</div>
      ))}
    </>
  );
}

export function WarningCount({ problems, label }: { problems: readonly Problem[]; label: string }) {
  if (problems.length === 0) {
    return null;
  }
  return (
    <Tooltip multiline maw={WARNING_LIST_WIDTH} label={<WarningList problems={problems} />}>
      <Badge size="sm" color="orange" variant="filled" leftSection={<IconAlertTriangle size={11} />} aria-label={`${label} warnings`}>
        {problems.length} {problems.length === 1 ? 'warning' : 'warnings'}
      </Badge>
    </Tooltip>
  );
}

export function InlineWarnings({ problems, label }: { problems: readonly Problem[]; label: string }) {
  if (problems.length === 0) {
    return null;
  }
  return (
    <Tooltip multiline maw={WARNING_LIST_WIDTH} label={<WarningList problems={problems} />}>
      <Group gap={4} wrap="nowrap" aria-label={`${label} warnings`} style={{ flexShrink: 0 }}>
        <IconAlertTriangle size={WARNING_ICON_SIZE} color="var(--mantine-color-orange-text)" style={{ flexShrink: 0 }} />
        <Text size="xs" c="orange" fw={600}>
          {[...new Set(problems.map((problem) => problem.short))].join(', ')}
        </Text>
      </Group>
    </Tooltip>
  );
}
