import { Anchor, Badge, Group, Paper, Stack, Text, Tooltip } from '@mantine/core';
import { IconCheck, IconMinus, IconX } from '@tabler/icons-react';
import { Fragment, useState, type ReactNode } from 'react';
import type { SampleContent } from '../../shared/sampleContent/sampleContent.ts';
import { buildaroundName } from './model/buildarounds.ts';
import { capitalise, gameHullSizeName, groupNoun, humanise, tagNoun } from './model/planNames.ts';
import {
  bigNodes,
  gearEntryText,
  measureText,
  shipWeaponRuleText,
  shipWeapons,
  shipWings,
  smallNodeCounts,
  type GearLine,
  type SampleBuildaround,
  type SampleShip,
  type UnslottedReason,
} from './model/sampleFleets.ts';
import { groupColour } from './slotDisplay.ts';
import { ShipPicture } from './ShipPicture.tsx';

const KEYSTONE = 'KEYSTONE';
const NOTE_WIDTH = 280;
const MARK_SIZE = 12;
const SCRIPTED_WEAPONS_NOTE = "Carries weapons that run their own scripts. These numbers count only the weapons' data, not what the scripts do.";
const UNRUN_HULL_MODS_NOTE = "Its built-in hull mods run their own scripts. These numbers leave out what they do, so in the game its weapons and tree may differ.";

function Line({ label, children }: { label: string; children: string }) {
  if (children === '') {
    return null;
  }
  return (
    <Text size="xs" lh={1.4}>
      <Text span inherit c="dimmed">
        {label}:
      </Text>{' '}
      {children}
    </Text>
  );
}

function FromMod({ mod, children }: { mod: string | null | undefined; children: string }) {
  return mod ? (
    <Tooltip label={`From ${mod}`} withArrow>
      <Text span inherit td="underline dotted">
        {children}
      </Text>
    </Tooltip>
  ) : (
    children
  );
}

function GearList({ label, lines }: { label: string; lines: readonly GearLine[] }) {
  if (lines.length === 0) {
    return null;
  }
  return (
    <Text size="xs" lh={1.4} aria-label={`${label} line`}>
      <Text span inherit c="dimmed">
        {label}:
      </Text>{' '}
      {lines.map((line, index) => (
        <Fragment key={`${line.name}|${line.range ?? ''}|${line.mod ?? ''}`}>
          {index > 0 ? ', ' : ''}
          <FromMod mod={line.mod}>{gearEntryText(line)}</FromMod>
        </Fragment>
      ))}
    </Text>
  );
}

function FitBadge({ ship, wantedMain }: { ship: SampleShip; wantedMain: string }) {
  const fightsWith = ship.mainGroup === null ? 'no main group' : groupNoun(ship.mainGroup);
  return (
    <Badge size="sm" variant="light" tt="none" color={ship.matchesSlot ? groupColour(wantedMain) : 'orange'}>
      {ship.matchesSlot ? `fights with ${fightsWith}` : `fights with ${fightsWith}, slot wants ${groupNoun(wantedMain)}`}
    </Badge>
  );
}

type CheckState = 'met' | 'missed' | 'not applying';

function CheckRow({ state, children, note }: { state: CheckState; children: string; note?: ReactNode }) {
  const mark = state === 'met' ? <IconCheck size={MARK_SIZE} color="var(--mantine-color-teal-5)" /> : state === 'missed' ? <IconX size={MARK_SIZE} color="var(--mantine-color-red-5)" /> : <IconMinus size={MARK_SIZE} color="var(--mantine-color-dimmed)" />;
  return (
    <Group gap={4} wrap="nowrap" aria-label={`${children} ${state}`}>
      {mark}
      <Text size="xs" c={state === 'not applying' ? 'dimmed' : undefined}>
        {children}
      </Text>
      {note}
    </Group>
  );
}

function BuildaroundChecklist({ buildaround, hasOfficer }: { buildaround: SampleBuildaround; hasOfficer: boolean }) {
  return (
    <Stack gap={1} aria-label={`Buildaround ${buildaround.id}`}>
      <Group gap={6}>
        <Text size="xs" c="dimmed">
          Buildaround:
        </Text>
        <Text size="xs" fw={600} title={buildaround.id}>
          {buildaroundName(buildaround.id)}
        </Text>
        <Badge size="xs" variant="outline" tt="none" color={buildaround.met ? 'teal' : 'orange'}>
          {buildaround.met ? 'met' : 'not met'}
        </Badge>
        {buildaround.affinity === null ? null : (
          <Badge size="xs" variant="light" color="gray" tt="none">
            {`${humanise(buildaround.affinity).toLowerCase()} affinity`}
          </Badge>
        )}
        {buildaround.root === null ? null : (
          <Badge size="xs" variant="light" color="gray" tt="none">
            {`${humanise(buildaround.root).toLowerCase()} root`}
          </Badge>
        )}
        {buildaround.wingRole === null ? null : (
          <Badge size="xs" variant="light" color="gray" tt="none">
            {`${buildaround.wingRole} wings`}
          </Badge>
        )}
      </Group>
      {buildaround.nodes.map((node) => {
        if (!node.applies) {
          return (
            <CheckRow key={node.id} state="not applying">
              {`${node.name}, does not apply`}
            </CheckRow>
          );
        }
        if (node.chance !== null && !node.taken) {
          return (
            <CheckRow key={node.id} state="not applying">
              {`${node.name}, not rolled`}
            </CheckRow>
          );
        }
        const progress = node.needed > 1 ? `${node.name}, ${Math.min(node.takenCount, node.needed)} of ${node.needed}` : node.name;
        if (node.optional && !node.taken) {
          return (
            <CheckRow key={node.id} state="not applying">
              {`${progress}, optional`}
            </CheckRow>
          );
        }
        const integratedNote = node.integratedOnShip ? (
          <Badge size="xs" variant="light" color="grape" tt="none">
            integrated
          </Badge>
        ) : node.integrated && node.taken ? (
          <Badge size="xs" variant="light" color="orange" tt="none">
            not integrated
          </Badge>
        ) : null;
        return (
          <CheckRow key={node.id} state={node.taken ? 'met' : 'missed'} note={integratedNote}>
            {progress}
          </CheckRow>
        );
      })}
      {buildaround.weaponRules.map((rule) => (
        <CheckRow key={rule.rule} state={rule.met ? 'met' : 'missed'}>
          {shipWeaponRuleText(rule)}
        </CheckRow>
      ))}
      {buildaround.wings.map((wing) => (
        <CheckRow key={wing.id} state={wing.present ? 'met' : 'missed'}>
          {wing.everyBay ? `${wing.name}, ${Math.min(wing.carried, wing.needed)} of ${wing.needed} bays` : wing.present ? wing.name : `${wing.name} missing`}
        </CheckRow>
      ))}
      {buildaround.officerSkills.map((skill) => (
        <CheckRow key={skill.id} state={!hasOfficer ? 'not applying' : skill.present ? 'met' : 'missed'}>
          {!hasOfficer ? `Officer: ${skill.name}, no officer` : skill.present ? `Officer: ${skill.name}` : `Officer: ${skill.name} missing`}
        </CheckRow>
      ))}
    </Stack>
  );
}

function TreeLine({ ship }: { ship: SampleShip }) {
  const [open, setOpen] = useState(false);
  const big = bigNodes(ship);
  const small = smallNodeCounts(ship);
  return (
    <Stack gap={2}>
      <Text size="xs" lh={1.4}>
        <Text span inherit c="dimmed">
          Tree:
        </Text>{' '}
        {big.map((node, index) => (
          <Text span inherit key={`${node.id}-${index}`} fw={node.tier === KEYSTONE ? 700 : undefined}>
            {index > 0 ? ', ' : ''}
            {node.name}
          </Text>
        ))}
        {small.length > 0 ? `; small nodes ${small.map((entry) => `${entry.count} ${tagNoun(entry.tag)}`).join(', ')}` : ''}{' '}
        <Anchor component="button" size="xs" onClick={() => setOpen(!open)} aria-expanded={open} aria-label={`All nodes of ${ship.name}`}>
          {open ? 'hide nodes' : `show all ${ship.nodes.length} nodes`}
        </Anchor>
      </Text>
      {open ? (
        <Text size="xs" c="dimmed" aria-label={`${ship.name} nodes`}>
          {ship.nodes.map((node) => `${node.name}${node.charged ? ' (charged)' : ''}`).join(', ')}
        </Text>
      ) : null}
    </Stack>
  );
}

function UnslottedReasons({ reasons, slotNames }: { reasons: readonly UnslottedReason[]; slotNames: ReadonlyMap<string, string> }) {
  return (
    <Stack gap={0} aria-label="Why no slot">
      <Text size="xs" c="orange">
        Fits no slot:
      </Text>
      {reasons.map((reason) => (
        <Text key={reason.slot} size="xs" pl="xs">
          <Text span inherit c="dimmed">
            {slotNames.get(reason.slot) ?? reason.slot}:
          </Text>{' '}
          {reason.reason}
        </Text>
      ))}
    </Stack>
  );
}

function officerText(ship: SampleShip): string {
  const personality = ship.personality ? humanise(ship.personality).toLowerCase() : '';
  const officer = ship.officerLevel > 0 ? `officer level ${ship.officerLevel}` : 'no officer';
  return capitalise([officer, personality].filter((part) => part !== '').join(', '));
}

interface ShipCardProps {
  ship: SampleShip;
  seed: number;
  content: SampleContent;
  wantedMain: string | null;
  slotNames: ReadonlyMap<string, string>;
}

export function ShipCard({ ship, seed, content, wantedMain, slotNames }: ShipCardProps) {
  const weapons = shipWeapons(ship);
  const roleJob = [
    ship.build ? `Ship Build ${ship.build}` : '',
    ship.role ? `${humanise(ship.role).toLowerCase()} role` : '',
    ship.job ? `${humanise(ship.job).toLowerCase()} job` : '',
  ].filter((part) => part !== '');
  return (
    <Paper withBorder p={6} aria-label={`Ship ${ship.name}`}>
      <Stack gap={3}>
        {ship.picture ? (
          <ShipPicture picture={ship.picture} content={content} shipName={ship.name} hullName={ship.hullName} wingNames={Object.fromEntries(ship.wings.map((wing) => [wing.id, wing.name]))} />
        ) : null}
        <Group gap={6} align="baseline">
          <Text size="sm" fw={700} aria-label={`${ship.name} hull`}>
            <FromMod mod={ship.mod}>{ship.hullName}</FromMod>
          </Text>
          <Text size="xs" c="dimmed">
            {gameHullSizeName(ship.hullSize)}, {ship.dp} DP
          </Text>
          <Text size="xs" c="dimmed" ml="auto">
            seed {seed}
          </Text>
        </Group>
        <Text size="xs" aria-label={`${ship.name} officer`}>
          {officerText(ship)}
        </Text>
        {roleJob.length > 0 ? (
          <Text size="xs" c="dimmed">
            {capitalise(roleJob.join(', '))}
          </Text>
        ) : null}
        <Group gap={4}>
          {wantedMain === null ? null : <FitBadge ship={ship} wantedMain={wantedMain} />}
          {ship.safetyOverrides ? (
            <Badge size="sm" variant="outline" color="red" tt="none">
              Safety Overrides
            </Badge>
          ) : null}
          {ship.convertedHangar ? (
            <Badge size="sm" variant="outline" color="green" tt="none">
              Converted Hangar
            </Badge>
          ) : null}
          {ship.scriptedWeapons ? (
            <Tooltip label={SCRIPTED_WEAPONS_NOTE} multiline maw={NOTE_WIDTH} withArrow>
              <Badge size="sm" variant="outline" color="gray" tt="none">
                scripted weapons
              </Badge>
            </Tooltip>
          ) : null}
          {ship.unrunHullMods ? (
            <Tooltip label={`${ship.unrunHullMods.join(', ')}. ${UNRUN_HULL_MODS_NOTE}`} multiline maw={NOTE_WIDTH} withArrow>
              <Badge size="sm" variant="outline" color="gray" tt="none">
                scripted hull mods
              </Badge>
            </Tooltip>
          ) : null}
        </Group>
        {ship.buildaround ? <BuildaroundChecklist buildaround={ship.buildaround} hasOfficer={ship.officerSkills.length > 0} /> : null}
        {ship.unslottedReasons ? <UnslottedReasons reasons={ship.unslottedReasons} slotNames={slotNames} /> : null}
        <GearList label="Weapons" lines={weapons.main} />
        <GearList label="PD" lines={weapons.pointDefense} />
        <GearList label="Wings" lines={shipWings(ship)} />
        <TreeLine ship={ship} />
        <Line label="Officer skills">{ship.officerSkills.map((skill) => `${skill.name}${skill.elite ? ' (elite)' : ''}`).join(', ')}</Line>
        <Line label="Measures">
          {[
            `dedication ${measureText(ship.dedication)}`,
            `amplification ${measureText(ship.statAmplification)} (tags ${measureText(ship.tagAmplification)})`,
            `spill ${measureText(ship.statSpill)} (tags ${measureText(ship.tagSpill)})`,
            `range fit ${measureText(ship.rangeCoherence)}`,
            `officer fit ${measureText(ship.officerFit)}`,
          ].join(' · ')}
        </Line>
      </Stack>
    </Paper>
  );
}
