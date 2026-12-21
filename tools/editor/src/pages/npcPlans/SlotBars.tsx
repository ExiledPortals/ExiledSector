import { Box, Group, Stack, Text, UnstyledButton } from '@mantine/core';
import type { ReactNode } from 'react';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { slotFacts, type BuildPlanFacts } from './model/facts.ts';
import { slotBounds, type SlotBounds } from './model/makeup.ts';
import { issuesOf, type PlanIssue } from './model/planChecks.ts';
import { groupName, slotName } from './model/planNames.ts';
import type { BuildPlan } from './model/plans.ts';
import { fitsText, fittingHulls, shareText, slotOverview } from './model/slotText.ts';
import { groupColour } from './slotDisplay.ts';
import { InlineWarnings } from './Warnings.tsx';

const PERCENT = 100;
const COLOUR_EDGE = 4;

function shareWidth(fraction: number): string {
  return `${Math.round(fraction * PERCENT * 10) / 10}%`;
}

interface ShareBarProps {
  colour: string;
  solid: number;
  light: number;
  label: string;
  children: ReactNode;
}

export function ShareBar({ colour, solid, light, label, children }: ShareBarProps) {
  return (
    <Box
      pos="relative"
      style={{
        border: '1px solid var(--mantine-color-default-border)',
        borderLeft: `${COLOUR_EDGE}px solid var(--mantine-color-${colour}-filled)`,
        borderRadius: 'var(--mantine-radius-sm)',
        overflow: 'hidden',
      }}
    >
      <Box
        aria-label={`${label} largest share`}
        pos="absolute"
        top={0}
        bottom={0}
        left={0}
        style={{ width: shareWidth(Math.max(solid, light)), background: `var(--mantine-color-${colour}-light)` }}
      />
      <Box
        aria-label={`${label} smallest share`}
        pos="absolute"
        top={0}
        bottom={0}
        left={0}
        style={{ width: shareWidth(solid), background: `var(--mantine-color-${colour}-light-hover)` }}
      />
      <Box pos="relative" px={8} py={4}>
        {children}
      </Box>
    </Box>
  );
}

interface SlotBarsProps {
  plan: BuildPlan;
  issues: readonly PlanIssue[];
  npcPlans: NpcPlanVocabulary;
  facts: BuildPlanFacts | null;
  onSelectSlot?: (slotIndex: number) => void;
}

function barShares(bounds: SlotBounds | null): { solid: number; light: number } {
  return bounds ? { solid: bounds.min, light: bounds.max } : { solid: 0, light: 0 };
}

export function SlotBars({ plan, issues, npcPlans, facts, onSelectSlot }: SlotBarsProps) {
  const bounds = slotBounds(plan.slots, npcPlans.restShare);
  return (
    <Stack gap={4} aria-label={`${plan.id} slots`}>
      {plan.slots.map((slot, slotIndex) => {
        const fits = fitsText(fittingHulls(slotFacts(facts, plan.id, slot.slot), facts));
        const shares = barShares(bounds[slotIndex]);
        const bar = (
          <ShareBar colour={groupColour(slot.main)} solid={shares.solid} light={shares.light} label={`${plan.id} ${slot.slot}`}>
            <Group gap="xs" wrap="nowrap" justify="space-between" align="flex-start">
              <Text size="sm" aria-label={`${plan.id} ${slot.slot} bar text`} title={`${groupName(slot.main)} slot ${slot.slot}`}>
                <Text span inherit fw={700}>
                  {slotName(slot, slotIndex)}, {shareText(slot.share, npcPlans.restShare)}:
                </Text>{' '}
                {slotOverview(slot, npcPlans)}
                {fits === '' ? '' : ` ${fits}`}
              </Text>
              <InlineWarnings problems={issuesOf(issues, slotIndex)} label={`${plan.id} ${slot.slot}`} />
            </Group>
          </ShareBar>
        );
        return onSelectSlot ? (
          <UnstyledButton key={slotIndex} onClick={() => onSelectSlot(slotIndex)} aria-label={`Open ${plan.id} ${slot.slot}`} w="100%">
            {bar}
          </UnstyledButton>
        ) : (
          <Box key={slotIndex}>{bar}</Box>
        );
      })}
    </Stack>
  );
}
