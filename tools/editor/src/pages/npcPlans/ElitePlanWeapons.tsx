import { Badge, Group, Stack, Text, Tooltip } from '@mantine/core';
import type { BuildPlanFacts } from './model/facts.ts';
import { weaponName } from './model/planNames.ts';
import { weightOf, type ElitePlan, type WeightedEntry } from './model/plans.ts';

const PANEL_WIDTH = 280;
const TOOLTIP_WIDTH = 320;
const KEPT_OUT_WEIGHT = 0;

type WeaponStanding = 'known' | 'added' | 'keptOut';

const STANDING_COLOURS: Record<WeaponStanding, string> = { known: 'blue', added: 'grape', keptOut: 'gray' };

function standingOf(entry: WeightedEntry, unknownWeapons: ReadonlySet<string>): WeaponStanding {
  if (weightOf(entry) <= KEPT_OUT_WEIGHT) {
    return 'keptOut';
  }
  return unknownWeapons.has(entry.id) ? 'added' : 'known';
}

function standingText(standing: WeaponStanding, weight: number): string {
  switch (standing) {
    case 'keptOut':
      return 'Weight 0: elite fleets on this plan never fit it.';
    case 'added':
      return `Weight ${weight}. The plan's factions do not know it, so elite fleets add it to what they can fit.`;
    default:
      return `Weight ${weight}. The plan's factions know it, and elite fleets favour it.`;
  }
}

interface ElitePlanWeaponsProps {
  elitePlan: ElitePlan | null;
  unknownWeapons: readonly string[];
  facts: BuildPlanFacts | null;
}

export function ElitePlanWeapons({ elitePlan, unknownWeapons, facts }: ElitePlanWeaponsProps) {
  if (!elitePlan || elitePlan.weaponWeights.length === 0) {
    return null;
  }
  const unknown = new Set(unknownWeapons);
  return (
    <Stack gap={4} w={PANEL_WIDTH} style={{ flexShrink: 0 }} aria-label="Weapon weights">
      <Tooltip
        multiline
        maw={TOOLTIP_WIDTH}
        label="Elite fleets on this plan lean toward these weapons by weight, and fit them even when their faction does not know them. Their hulls stay the faction's own."
      >
        <Text size="sm" fw={700} w="fit-content">
          Weapon weights
        </Text>
      </Tooltip>
      <Group gap={4}>
        {elitePlan.weaponWeights.map((entry) => {
          const standing = standingOf(entry, unknown);
          return (
            <Tooltip key={entry.id} multiline maw={TOOLTIP_WIDTH} label={standingText(standing, weightOf(entry))}>
              <Badge
                size="sm"
                variant="light"
                color={STANDING_COLOURS[standing]}
                tt="none"
                td={standing === 'keptOut' ? 'line-through' : undefined}
                rightSection={standing === 'keptOut' ? null : weightOf(entry)}
                aria-label={`Weapon weight ${entry.id}`}
              >
                {weaponName(facts, entry.id)}
              </Badge>
            </Tooltip>
          );
        })}
      </Group>
    </Stack>
  );
}
