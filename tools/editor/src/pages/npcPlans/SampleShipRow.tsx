import { Anchor, Badge, Group, Paper, Stack, Text, Tooltip } from '@mantine/core';
import { Fragment, useState } from 'react';
import { buildaroundName } from './model/buildarounds.ts';
import { gameHullSizeName, groupNoun, humanise, tagNoun } from './model/planNames.ts';
import {
  bigNodes,
  buildaroundShortfall,
  gearEntryText,
  measureText,
  shipWeapons,
  shipWings,
  smallNodeCounts,
  type GearLine,
  type SampleBuildaround,
  type SampleContent,
  type SampleShip,
} from './model/sampleFleets.ts';
import { groupColour } from './slotDisplay.ts';
import { ShipPicture } from './ShipPicture.tsx';

const KEYSTONE = 'KEYSTONE';
const NOTE_WIDTH = 280;
const SCRIPTED_WEAPONS_NOTE = "Carries weapons that run their own scripts. These numbers count only the weapons' data, not what the scripts do.";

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

function BuildaroundBadge({ buildaround }: { buildaround: SampleBuildaround }) {
  return (
    <Badge size="sm" variant="outline" tt="none" color={buildaround.met ? 'teal' : 'orange'} title={buildaround.id} aria-label={`Buildaround ${buildaround.id}`}>
      {buildaroundName(buildaround.id)} {buildaround.met ? 'met' : 'not met'}
    </Badge>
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
          {open ? 'hide nodes' : `all ${ship.nodes.length} nodes`}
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

interface SampleShipRowProps {
  ship: SampleShip;
  wantedMain: string | null;
  content: SampleContent;
}

export function SampleShipRow({ ship, wantedMain, content }: SampleShipRowProps) {
  const weapons = shipWeapons(ship);
  const roleJob = [
    ship.build ? `Ship Build ${ship.build}` : '',
    ship.role ? `${humanise(ship.role).toLowerCase()} role` : '',
    ship.job ? `${humanise(ship.job).toLowerCase()} job` : '',
  ].filter((part) => part !== '');
  return (
    <Paper withBorder p={6} aria-label={`Ship ${ship.name}`} display="flex" style={{ gap: 'var(--mantine-spacing-xs)', alignItems: 'flex-start' }}>
      {ship.picture ? <ShipPicture picture={ship.picture} content={content} shipName={ship.name} hullName={ship.hullName} wingNames={Object.fromEntries(ship.wings.map((wing) => [wing.id, wing.name]))} /> : null}
      <Stack gap={2} flex={1} miw={0}>
        <Group gap={6}>
          <Text size="sm" fw={700} aria-label={`${ship.name} hull`}>
            <FromMod mod={ship.mod}>{ship.hullName}</FromMod>
          </Text>
          <Text size="xs" c="dimmed">
            {gameHullSizeName(ship.hullSize)}, {ship.dp} DP{roleJob.length > 0 ? `, ${roleJob.join(', ')}` : ''}
          </Text>
          {wantedMain === null ? null : <FitBadge ship={ship} wantedMain={wantedMain} />}
          {ship.buildaround ? <BuildaroundBadge buildaround={ship.buildaround} /> : null}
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
        </Group>
        <Line label="Buildaround">{ship.buildaround && !ship.buildaround.met ? buildaroundShortfall(ship.buildaround) : ''}</Line>
        <GearList label="Weapons" lines={weapons.main} />
        <GearList label="PD" lines={weapons.pointDefense} />
        <GearList label="Wings" lines={shipWings(ship)} />
        <TreeLine ship={ship} />
        <Line label="Officer">{ship.officerSkills.map((skill) => `${skill.name}${skill.elite ? ' (elite)' : ''}`).join(', ')}</Line>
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
