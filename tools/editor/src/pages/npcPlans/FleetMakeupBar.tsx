import { Box, Text, Tooltip } from '@mantine/core';
import { fleetMakeup, type MakeupSegment } from './model/makeup.ts';
import { groupName, slotName } from './model/planNames.ts';
import type { PlanSlot } from './model/plans.ts';
import { shareRangeText } from './model/slotText.ts';
import { groupColour } from './slotDisplay.ts';

const PERCENT = 100;
const BAR_HEIGHT = 22;
const LABEL_STYLE = {
  position: 'absolute',
  inset: 0,
  padding: '0 6px',
  lineHeight: `${BAR_HEIGHT}px`,
  color: 'white',
  textShadow: '0 0 3px rgba(0, 0, 0, 0.9)',
  whiteSpace: 'nowrap',
  overflow: 'hidden',
  textOverflow: 'ellipsis',
} as const;

function segmentText(segment: MakeupSegment, slot: PlanSlot): string {
  const share = shareRangeText(segment.min, segment.max);
  return `${slotName(slot, segment.slotIndex)}: ${segment.rest ? `the rest, ${share}` : share} of the fleet, ${groupName(slot.main).toLowerCase()}`;
}

function width(fraction: number, scale: number): string {
  return `${(fraction / scale) * PERCENT}%`;
}

interface FleetMakeupBarProps {
  slots: readonly PlanSlot[];
  restShare: string;
  onSelectSlot?: (slotIndex: number) => void;
}

export function FleetMakeupBar({ slots, restShare, onSelectSlot }: FleetMakeupBarProps) {
  const makeup = fleetMakeup(slots, restShare);
  return (
    <Box
      aria-label="Fleet makeup"
      style={{ display: 'flex', height: BAR_HEIGHT, borderRadius: 4, overflow: 'hidden', border: '1px solid var(--mantine-color-default-border)' }}
    >
      {makeup.segments.map((segment) => {
        const slot = slots[segment.slotIndex];
        const colour = groupColour(slot.main);
        const solid = segment.max > 0 ? (segment.min / segment.max) * PERCENT : 0;
        const text = segmentText(segment, slot);
        return (
          <Tooltip key={segment.slotIndex} label={text}>
            <Box
              aria-label={text}
              onClick={onSelectSlot ? () => onSelectSlot(segment.slotIndex) : undefined}
              style={{
                position: 'relative',
                width: width(segment.max, makeup.scale),
                background: `linear-gradient(to right, var(--mantine-color-${colour}-filled) ${solid}%, var(--mantine-color-${colour}-light) ${solid}%)`,
                borderRight: '1px solid var(--mantine-color-body)',
                cursor: onSelectSlot ? 'pointer' : undefined,
              }}
            >
              <Text size="xs" fw={600} style={LABEL_STYLE}>
                {slotName(slot, segment.slotIndex)}
              </Text>
            </Box>
          </Tooltip>
        );
      })}
      {makeup.unfilled > 0 ? <Box aria-label={`Unfilled: ${shareRangeText(makeup.unfilled, makeup.unfilled)} of the fleet`} style={{ flex: 1 }} /> : null}
    </Box>
  );
}
