import { Tooltip } from '@mantine/core';
import { IconInfoCircle } from '@tabler/icons-react';

const INFO_ICON_SIZE = 13;
const INFO_WIDTH = 320;
const LABEL_STYLE = { display: 'inline-flex', alignItems: 'center', gap: 4 } as const;

export function FieldLabel({ text, info }: { text: string; info: string }) {
  return (
    <span style={LABEL_STYLE}>
      {text}
      <Tooltip label={info} multiline maw={INFO_WIDTH} withArrow>
        <IconInfoCircle size={INFO_ICON_SIZE} aria-label={`About ${text}`} style={{ cursor: 'help', opacity: 0.7 }} />
      </Tooltip>
    </span>
  );
}
