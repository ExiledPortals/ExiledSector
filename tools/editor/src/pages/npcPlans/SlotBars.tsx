import { Box, Group, Stack, Text } from '@mantine/core';
import type { ReactNode } from 'react';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { slotBuilds } from './model/facts.ts';
import { slotTargets } from './model/makeup.ts';
import type { PlacementEdit } from './model/placements.ts';
import { issuesOf, type PlanIssue } from './model/planChecks.ts';
import { groupName, slotName } from './model/planNames.ts';
import type { BuildPlan, ShipBuild } from './model/plans.ts';
import { slotMainGroup } from './model/slotText.ts';
import { ShareEditor } from './ShareEditor.tsx';
import { groupColour } from './slotDisplay.ts';
import { InlineWarnings } from './Warnings.tsx';

const PERCENT = 100;
const COLOUR_EDGE = 4;

function shareWidth(fraction: number): string {
  return `${Math.round(fraction * PERCENT * 10) / 10}%`;
}

interface ShareBarProps {
  colour: string;
  target: number;
  optional: boolean;
  label: string;
  children: ReactNode;
}

function ShareBar({ colour, target, optional, label, children }: ShareBarProps) {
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
        aria-label={`${label} target fill`}
        pos="absolute"
        top={0}
        bottom={0}
        left={0}
        style={{ width: shareWidth(target), background: `var(--mantine-color-${colour}-${optional ? 'light' : 'light-hover'})` }}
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
  shipBuilds: ReadonlyMap<string, ShipBuild>;
  onEdit: PlacementEdit;
}

export function SlotBars({ plan, issues, npcPlans, shipBuilds, onEdit }: SlotBarsProps) {
  const targets = slotTargets(plan.slots, npcPlans);
  return (
    <Stack gap={4} aria-label={`${plan.id} slots`}>
      {plan.slots.map((slot, slotIndex) => {
        const builds = slotBuilds(slot, shipBuilds);
        const mainGroup = slotMainGroup(builds);
        const target = targets[slotIndex];
        return (
          <ShareBar
            key={`${slot.slot}-${slotIndex}`}
            colour={groupColour(mainGroup)}
            target={target?.target ?? 0}
            optional={target?.optional ?? false}
            label={`${plan.id} ${slot.slot}`}
          >
            <Group gap="xs" wrap="nowrap" justify="space-between" aria-label={`Placement ${plan.id} ${slot.slot}`}>
              <Group gap="xs" wrap="nowrap" style={{ minWidth: 0 }}>
                <Text size="sm" fw={700} truncate aria-label={`${plan.id} ${slot.slot} bar text`} title={`${groupName(mainGroup)} slot ${slot.slot}`}>
                  {slotName(slot, slotIndex)}
                </Text>
                <InlineWarnings problems={issuesOf(issues, slotIndex)} label={`${plan.id} ${slot.slot}`} />
              </Group>
              <ShareEditor plan={plan} slotIndex={slotIndex} words={npcPlans} onEdit={onEdit} />
            </Group>
          </ShareBar>
        );
      })}
    </Stack>
  );
}
