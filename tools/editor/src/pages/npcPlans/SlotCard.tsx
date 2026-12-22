import { Badge, Group, Paper, Stack, Text, Tooltip } from '@mantine/core';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { buildaroundName } from './model/buildarounds.ts';
import { buildFacts, type BuildFacts, type BuildPlanFacts, type HullFacts } from './model/facts.ts';
import type { Problem } from './model/planChecks.ts';
import { gameHullSizeName, groupName, groupNoun, slotName } from './model/planNames.ts';
import type { Buildaround, PlanSlot, ShipBuild } from './model/plans.ts';
import type { SampleSettings } from './model/sampleFleets.ts';
import { buildaroundDetails, buildOverview, fittingHulls, shareText, shipBuildDetails, slotExtraDetails, slotMainGroup, type SlotDetail } from './model/slotText.ts';
import { groupColour } from './slotDisplay.ts';
import { SlotExamples } from './SlotExamples.tsx';
import { InlineWarnings } from './Warnings.tsx';

const SIZE_LETTERS: Record<string, string> = { SMALL: 'S', MEDIUM: 'M', LARGE: 'L' };
const NO_SHIELD = 'NONE';
const PHASE_SHIELD = 'PHASE';
const STRIKECRAFT_GROUP = 'strikecraft';
const PERCENT = 100;
const COLOUR_EDGE = 4;
const DETAIL_WIDTH = 360;
const LISTED_GEAR = 4;

function defenceText(hull: HullFacts): string {
  if (hull.phase || hull.shield === PHASE_SHIELD) {
    return 'Phase cloak';
  }
  return hull.shield === NO_SHIELD || hull.shield === '' ? 'No shield' : `${hull.shield.charAt(0)}${hull.shield.slice(1).toLowerCase()} shield`;
}

function hullDetail(hull: HullFacts, facts: BuildPlanFacts): string {
  const slots = hull.slots.map((slot) => `${slot.count}${SIZE_LETTERS[slot.size] ?? slot.size} ${slot.type.toLowerCase()}`);
  const builtIns = [
    ...new Set([...hull.builtInWeapons.map((weaponId) => facts.weapons[weaponId]?.name ?? weaponId), ...hull.builtInWings.map((wingId) => facts.wings[wingId]?.name ?? wingId)]),
  ];
  return [
    defenceText(hull),
    hull.bays > 0 ? `${hull.bays} fighter bay${hull.bays === 1 ? '' : 's'}` : '',
    slots.length > 0 ? `Slots: ${slots.join(', ')}` : 'No weapon slots',
    builtIns.length > 0 ? `Built in: ${builtIns.join(', ')}` : '',
  ]
    .filter((part) => part !== '')
    .join('. ');
}

function gearNames(ids: readonly string[], facts: BuildPlanFacts): string[] {
  return [...new Set(ids.map((id) => facts.weapons[id]?.name ?? facts.wings[id]?.name ?? id))].sort((first, second) => first.localeCompare(second));
}

interface BuildFactsProps {
  label: string;
  build: ShipBuild;
  found: BuildFacts;
  facts: BuildPlanFacts;
}

function FittingHulls({ label, build, found, facts }: BuildFactsProps) {
  const hulls = fittingHulls(found.hulls, facts);
  return (
    <Group gap={4} aria-label={`${label} fitting hulls`}>
      {hulls.length === 0 ? (
        <Text size="xs" c="orange">
          No hull fits
        </Text>
      ) : (
        hulls.map(({ id }) => {
          const hull = facts.hulls[id];
          if (!hull) {
            return null;
          }
          const fit =
            build.main === STRIKECRAFT_GROUP
              ? `${hull.bays} bay${hull.bays === 1 ? '' : 's'}`
              : `${Math.round((hull.groupShares[build.main] ?? 0) * PERCENT)}% ${groupNoun(build.main)}`;
          return (
            <Tooltip key={id} label={hullDetail(hull, facts)} multiline maw={DETAIL_WIDTH}>
              <Badge variant="light" color="gray" tt="none" size="md" fw={500}>
                {hull.name} · {gameHullSizeName(hull.size)} · {fit}
              </Badge>
            </Tooltip>
          );
        })
      )}
    </Group>
  );
}

function KnownGear({ label, found, facts }: BuildFactsProps) {
  return (
    <Group gap="xs" aria-label={`${label} known gear`}>
      {Object.entries(found.groups).map(([group, ids]) => {
        const names = gearNames(ids, facts);
        const noun = group === STRIKECRAFT_GROUP ? 'wings' : 'weapons';
        const listed = names.length <= LISTED_GEAR ? names.join(', ') : `${names.length} ${noun}`;
        return (
          <Tooltip key={group} label={names.join(', ')} multiline maw={DETAIL_WIDTH} disabled={names.length <= LISTED_GEAR}>
            <Text size="xs">
              <Text span inherit fw={600} c={`${groupColour(group)}.4`}>
                {groupName(group)}:
              </Text>{' '}
              {names.length === 0 ? (
                <Text span inherit c="orange">
                  none known
                </Text>
              ) : (
                listed
              )}
            </Text>
          </Tooltip>
        );
      })}
    </Group>
  );
}

function DetailLines({ details, label }: { details: readonly SlotDetail[]; label: string }) {
  if (details.length === 0) {
    return null;
  }
  return (
    <Stack gap={0} aria-label={label}>
      {details.map((detail) => (
        <Text key={detail.label} size="xs" lh={1.5}>
          <Text span inherit c="dimmed">
            {detail.label}:
          </Text>{' '}
          {detail.text}
        </Text>
      ))}
    </Stack>
  );
}

function SlotNote({ note }: { note: string }) {
  if (note === '') {
    return null;
  }
  return (
    <Tooltip label={note} multiline maw={DETAIL_WIDTH}>
      <Text size="xs" fs="italic" c="dimmed" lineClamp={1} aria-label="Slot note">
        {note}
      </Text>
    </Tooltip>
  );
}

interface BuildaroundRulesProps {
  slotId: string;
  buildaroundId: string;
  buildaround: Buildaround | null;
  skillTypeNames: ReadonlyMap<string, string>;
  hullSizes: readonly string[];
  facts: BuildPlanFacts | null;
}

function BuildaroundRules({ slotId, buildaroundId, buildaround, skillTypeNames, hullSizes, facts }: BuildaroundRulesProps) {
  const details = buildaround ? buildaroundDetails(buildaround, skillTypeNames, hullSizes, facts) : [];
  return (
    <Stack gap={0} aria-label={`${slotId} buildaround`}>
      <Text size="xs" lh={1.5}>
        <Text span inherit c="dimmed">
          Buildaround:
        </Text>{' '}
        <Text span inherit fw={600} title={buildaroundId}>
          {buildaroundName(buildaroundId)}
        </Text>
      </Text>
      {details.map((detail) => (
        <Text key={detail.label} size="xs" lh={1.5} pl="sm">
          <Text span inherit c="dimmed">
            {detail.label}:
          </Text>{' '}
          {detail.text}
        </Text>
      ))}
    </Stack>
  );
}

interface ShipBuildSectionProps {
  slotId: string;
  build: ShipBuild;
  found: BuildFacts | null;
  facts: BuildPlanFacts | null;
  factsStatus: string;
  npcPlans: NpcPlanVocabulary;
}

function ShipBuildSection({ slotId, build, found, facts, factsStatus, npcPlans }: ShipBuildSectionProps) {
  const label = `${slotId} ${build.id}`;
  return (
    <Stack gap={4} aria-label={`${slotId} Ship Build ${build.id}`} pl="xs" style={{ borderLeft: `2px solid var(--mantine-color-${groupColour(build.main)}-light)` }}>
      <Text size="xs" lh={1.5}>
        <Text span inherit c="dimmed">
          Ship Build:
        </Text>{' '}
        <Text span inherit fw={600}>
          {build.id}
        </Text>
        , {buildOverview(build, npcPlans)}
      </Text>
      <DetailLines details={shipBuildDetails(build, facts)} label={`${label} summary`} />
      {facts && found ? (
        <>
          <FittingHulls label={label} build={build} found={found} facts={facts} />
          <KnownGear label={label} build={build} found={found} facts={facts} />
        </>
      ) : (
        <Text size="xs" c="dimmed">
          {factsStatus}
        </Text>
      )}
    </Stack>
  );
}

interface SlotCardProps {
  planId: string;
  slot: PlanSlot;
  slotIndex: number;
  showNote: boolean;
  npcPlans: NpcPlanVocabulary;
  problems: readonly Problem[];
  builds: readonly ShipBuild[];
  buildaround: Buildaround | null;
  skillTypeNames: ReadonlyMap<string, string>;
  facts: BuildPlanFacts | null;
  factsStatus: string;
  settings: SampleSettings;
  onSettings: (settings: SampleSettings) => void;
}

export function SlotCard(props: SlotCardProps) {
  const { planId, slot, slotIndex, showNote, npcPlans, problems, builds, buildaround, skillTypeNames, facts, factsStatus, settings, onSettings } = props;
  return (
    <Paper
      withBorder
      p="sm"
      aria-label={`Slot ${slot.slot}`}
      style={{ borderLeft: `${COLOUR_EDGE}px solid var(--mantine-color-${groupColour(slotMainGroup(builds))}-filled)` }}
    >
      <Stack gap={6}>
        <Group gap="xs" justify="space-between" wrap="nowrap">
          <Group gap="xs" align="baseline">
            <Text fw={700} title={slot.slot}>
              {slotName(slot, slotIndex)}
            </Text>
            <Text size="sm" c="dimmed">
              {shareText(slot.share, npcPlans.restShare)}
            </Text>
          </Group>
          <InlineWarnings problems={problems} label={`${slot.slot} slot`} />
        </Group>
        {slot.buildaround === '' ? null : (
          <BuildaroundRules
            slotId={slot.slot}
            buildaroundId={slot.buildaround}
            buildaround={buildaround}
            skillTypeNames={skillTypeNames}
            hullSizes={npcPlans.hullSizes}
            facts={facts}
          />
        )}
        <DetailLines details={slotExtraDetails(slot, facts)} label={`${slot.slot} slot additions`} />
        {showNote ? <SlotNote note={slot.note} /> : null}
        {builds.map((build) => (
          <ShipBuildSection
            key={build.id}
            slotId={slot.slot}
            build={build}
            found={buildFacts(facts, planId, build.id)}
            facts={facts}
            factsStatus={factsStatus}
            npcPlans={npcPlans}
          />
        ))}
        <SlotExamples planId={planId} slot={slot} builds={builds} settings={settings} onSettings={onSettings} />
      </Stack>
    </Paper>
  );
}
