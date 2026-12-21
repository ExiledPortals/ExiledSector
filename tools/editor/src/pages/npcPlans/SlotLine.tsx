import { Box, Group, Stack, Text, UnstyledButton } from '@mantine/core';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import type { BuildPlanFacts, SlotFacts } from './model/facts.ts';
import { slotName } from './model/planNames.ts';
import type { PlanSlot } from './model/plans.ts';
import { fittingHulls, fitsText, shareText, slotOverview } from './model/slotText.ts';
import { groupColour } from './slotDisplay.ts';
import { InlineWarnings } from './Warnings.tsx';

const COLOUR_STRIP_WIDTH = 4;

interface SlotLineProps {
  planId: string;
  slot: PlanSlot;
  slotIndex: number;
  npcPlans: NpcPlanVocabulary;
  warnings: readonly string[];
  slotFacts: SlotFacts | null;
  facts: BuildPlanFacts | null;
  onOpen: () => void;
}

export function SlotLine({ planId, slot, slotIndex, npcPlans, warnings, slotFacts, facts, onOpen }: SlotLineProps) {
  const name = slotName(slot, slotIndex);
  const fits = fitsText(fittingHulls(slotFacts, facts));
  return (
    <UnstyledButton onClick={onOpen} aria-label={`Open ${planId} ${slot.slot}`} title={slot.slot} w="100%">
      <Group gap={8} wrap="nowrap" align="stretch">
        <Box w={COLOUR_STRIP_WIDTH} style={{ flexShrink: 0, borderRadius: 2, background: `var(--mantine-color-${groupColour(slot.main)}-filled)` }} />
        <Stack gap={0}>
          <Text size="sm">
            <Text span fw={700} inherit>
              {name}
            </Text>
            , {shareText(slot.share, npcPlans.restShare)}: {slotOverview(slot, npcPlans)}
            {fits === '' ? '' : ` ${fits}`}
          </Text>
          <InlineWarnings warnings={warnings} label={`${planId} ${slot.slot}`} />
        </Stack>
      </Group>
    </UnstyledButton>
  );
}
