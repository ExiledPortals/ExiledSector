import { Button, Group, Loader, NumberInput, Paper, SegmentedControl, Select, Stack, Text, Title, Tooltip } from '@mantine/core';
import { IconDice5 } from '@tabler/icons-react';
import { useState } from 'react';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { slotBounds } from './model/makeup.ts';
import { groupNoun, joinWords, slotName } from './model/planNames.ts';
import { slotBuilds } from './model/facts.ts';
import type { BuildPlan, ShipBuild } from './model/plans.ts';
import {
  DEFAULT_FLEET_POINTS,
  fetchSampleFleet,
  fleetDp,
  fleetTypeName,
  measureText,
  rerolledSeed,
  shipsBySlot,
  wantedMainGroup,
  type SampleContent,
  type SampleFleet,
  type SampleFleetResult,
  type SampleSettings,
} from './model/sampleFleets.ts';
import { shareRangeText, slotMainGroup } from './model/slotText.ts';
import { SampleShipRow } from './SampleShipRow.tsx';
import { ShareBar } from './SlotBars.tsx';
import { groupColour } from './slotDisplay.ts';
import { useSampleRequest } from './useSampleRequest.ts';

const INPUT_WIDTH = 120;
const WIDE_INPUT_WIDTH = 180;
const ELITE = 'elite';
const PLAIN = 'plain';
const FLEET_VIEWS = [
  { value: ELITE, label: 'Elite fleet' },
  { value: PLAIN, label: 'Plain fleet' },
];
const VIEWS_TOOLTIP_WIDTH = 340;
const VIEWS_TOOLTIP =
  "Elite fleet: this plan's weapons, tree focus and officers, built at uncapped quality with the elite tree boosts. Plain fleet: the same ships as the faction builds them when it is not elite, from its vanilla weapons.";

function whole(value: number | string, fallback: number): number {
  const number = typeof value === 'number' ? value : Number(value);
  return Number.isFinite(number) && value !== '' ? Math.round(number) : fallback;
}

export interface FactionOption {
  value: string;
  label: string;
}

interface SettingsProps {
  factions: readonly FactionOption[];
  fleetTypes: readonly string[];
  settings: SampleSettings;
  onSettings: (settings: SampleSettings) => void;
  fleetPoints: number;
  onFleetPoints: (fleetPoints: number) => void;
}

function FleetSettings({ factions, fleetTypes, settings, onSettings, fleetPoints, onFleetPoints }: SettingsProps) {
  return (
    <Group gap="xs" align="flex-end">
      {factions.length > 1 ? (
        <Select
          size="xs"
          w={WIDE_INPUT_WIDTH}
          label="Faction"
          allowDeselect={false}
          data={factions}
          value={settings.faction}
          onChange={(faction) => onSettings({ ...settings, faction: faction ?? settings.faction })}
        />
      ) : null}
      <Select
        size="xs"
        w={WIDE_INPUT_WIDTH}
        label="Fleet type"
        allowDeselect={false}
        data={fleetTypes.map((fleetType) => ({ value: fleetType, label: fleetTypeName(fleetType) }))}
        value={settings.fleetType}
        onChange={(fleetType) => onSettings({ ...settings, fleetType: fleetType ?? settings.fleetType })}
      />
      <NumberInput size="xs" w={INPUT_WIDTH} label="Fleet points" min={1} value={fleetPoints} onChange={(value) => onFleetPoints(whole(value, DEFAULT_FLEET_POINTS))} />
      <NumberInput
        size="xs"
        w={INPUT_WIDTH}
        label="Level"
        placeholder="as in game"
        min={1}
        value={settings.level ?? ''}
        onChange={(value) => onSettings({ ...settings, level: value === '' ? null : whole(value, 1) })}
      />
      <NumberInput size="xs" w={INPUT_WIDTH} label="Seed" min={1} value={settings.seed} onChange={(value) => onSettings({ ...settings, seed: whole(value, settings.seed) })} />
    </Group>
  );
}

function FleetSummary({ fleet, planned }: { fleet: SampleFleet; planned: boolean }) {
  const totalDp = fleetDp(fleet);
  const split = Object.entries(fleet.dpByGroup)
    .sort((first, second) => second[1] - first[1])
    .map(([group, dp]) => `${groupNoun(group)} ${Math.round(dp)} DP`);
  const parts = [
    `${fleet.ships.length} ships, ${Math.round(totalDp)} DP`,
    planned ? `plan realised ${measureText(fleet.realised)}` : '',
    fleet.concentratedGroup ? `concentration ${measureText(fleet.concentration)} in ${groupNoun(fleet.concentratedGroup)}` : '',
  ].filter((part) => part !== '');
  return (
    <Stack gap={0} aria-label="Fleet summary">
      <Text size="sm">{parts.join(', ')}.</Text>
      <Text size="xs" c="dimmed">
        Weapon groups by DP: {joinWords(split)}.
      </Text>
    </Stack>
  );
}

interface FleetBySlotProps {
  plan: BuildPlan;
  fleet: SampleFleet;
  content: SampleContent;
  npcPlans: NpcPlanVocabulary;
  shipBuilds: ReadonlyMap<string, ShipBuild>;
}

function mainGroupsText(builds: readonly ShipBuild[]): string {
  return joinWords([...new Set(builds.map((build) => groupNoun(build.main)))], 'or');
}

function FleetBySlot({ plan, fleet, content, npcPlans, shipBuilds }: FleetBySlotProps) {
  const totalDp = fleetDp(fleet);
  const bounds = slotBounds(plan.slots, npcPlans.restShare);
  const groups = shipsBySlot(
    fleet,
    plan.slots.map((slot) => slot.slot),
  );
  return (
    <Stack gap="xs">
      {groups.map((group, slotIndex) => {
        const slot = plan.slots[slotIndex];
        const builds = slotBuilds(slot, shipBuilds);
        const share = totalDp > 0 ? group.dp / totalDp : 0;
        const planned = bounds[slotIndex];
        return (
          <Stack key={group.slotId} gap={4} aria-label={`Fleet slot ${group.slotId}`}>
            <ShareBar colour={groupColour(slotMainGroup(builds))} solid={share} light={0} label={`Fleet ${group.slotId}`}>
              <Text size="sm" aria-label={`Fleet ${group.slotId} bar text`}>
                <Text span inherit fw={700}>
                  {slotName(slot, slotIndex)}, {shareRangeText(share, share)}
                </Text>
                {planned ? ` of DP, plan ${shareRangeText(planned.min, planned.max)}` : ' of DP'}: {group.ships.length} {group.ships.length === 1 ? 'ship' : 'ships'}
                {group.ships.length > 0 && builds.length > 0 ? `, ${group.matching} fight with ${mainGroupsText(builds)}` : ''}
              </Text>
            </ShareBar>
            {group.ships.map((ship) => (
              <SampleShipRow key={ship.name} ship={ship} wantedMain={wantedMainGroup(ship, builds)} content={content} />
            ))}
          </Stack>
        );
      })}
    </Stack>
  );
}

interface FleetPanelProps {
  plan: BuildPlan;
  factions: readonly FactionOption[];
  fleetTypes: readonly string[];
  npcPlans: NpcPlanVocabulary;
  shipBuilds: ReadonlyMap<string, ShipBuild>;
  settings: SampleSettings;
  onSettings: (settings: SampleSettings) => void;
}

export function FleetPanel({ plan, factions, fleetTypes, npcPlans, shipBuilds, settings, onSettings }: FleetPanelProps) {
  const [fleetPoints, setFleetPoints] = useState(DEFAULT_FLEET_POINTS);
  const [fleetView, setFleetView] = useState(ELITE);
  const [fleet, runFleet] = useSampleRequest<SampleFleetResult>();
  const generate = (fleetSettings: SampleSettings) => runFleet(() => fetchSampleFleet(plan.id, fleetSettings, fleetPoints));
  const reroll = () => {
    const rerolled = { ...settings, seed: rerolledSeed(settings.seed) };
    onSettings(rerolled);
    generate(rerolled);
  };
  const shownFleet = fleet.status === 'done' ? (fleetView === PLAIN ? fleet.result.plain : fleet.result.elite) : null;
  return (
    <Paper withBorder p="sm" aria-label="Generate fleet">
      <Stack gap="xs">
        <Title order={5}>Generate fleet</Title>
        {factions.length === 0 ? (
          <Text size="xs" c="dimmed">
            The plan names no faction, so there is no fleet to build.
          </Text>
        ) : (
          <>
            <FleetSettings
              factions={factions}
              fleetTypes={fleetTypes}
              settings={settings}
              onSettings={onSettings}
              fleetPoints={fleetPoints}
              onFleetPoints={setFleetPoints}
            />
            <Group gap="xs">
              <Button size="xs" onClick={() => generate(settings)} loading={fleet.status === 'loading'}>
                Generate
              </Button>
              <Button size="xs" variant="default" leftSection={<IconDice5 size={14} />} onClick={reroll} disabled={fleet.status === 'loading'}>
                Reroll
              </Button>
            </Group>
          </>
        )}
        {fleet.status === 'loading' ? (
          <Group gap="xs">
            <Loader size="xs" />
            <Text size="xs" c="dimmed">
              Building the elite fleet and the plain fleet...
            </Text>
          </Group>
        ) : null}
        {fleet.status === 'note' ? (
          <Text size="xs" c="dimmed">
            {fleet.note}
          </Text>
        ) : null}
        {fleet.status === 'done' && shownFleet ? (
          <>
            <Tooltip multiline maw={VIEWS_TOOLTIP_WIDTH} label={VIEWS_TOOLTIP}>
              <SegmentedControl size="xs" w="fit-content" aria-label="Fleet shown" data={FLEET_VIEWS} value={fleetView} onChange={setFleetView} />
            </Tooltip>
            <FleetSummary fleet={shownFleet} planned={fleet.result.elitePlanId !== null} />
            <FleetBySlot plan={plan} fleet={shownFleet} content={fleet.result.content} npcPlans={npcPlans} shipBuilds={shipBuilds} />
          </>
        ) : null}
      </Stack>
    </Paper>
  );
}
