import { Anchor, Badge, Group, Paper, Stack, Text } from '@mantine/core';
import { useState } from 'react';
import { gameHullSizeName, groupNoun, humanise, tagNoun } from './model/planNames.ts';
import { bigNodes, gearText, measureText, shipWeapons, shipWings, smallNodeCounts, type SampleShip } from './model/sampleFleets.ts';
import { groupColour } from './slotDisplay.ts';
import { ShipPicture } from './ShipPicture.tsx';

const KEYSTONE = 'KEYSTONE';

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

function FitBadge({ ship, slotMain }: { ship: SampleShip; slotMain: string }) {
  const fightsWith = ship.mainGroup === null ? 'no main group' : groupNoun(ship.mainGroup);
  return (
    <Badge size="sm" variant="light" tt="none" color={ship.matchesSlot ? groupColour(slotMain) : 'orange'}>
      {ship.matchesSlot ? `fights with ${fightsWith}` : `fights with ${fightsWith}, slot wants ${groupNoun(slotMain)}`}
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

export function SampleShipRow({ ship, slotMain }: { ship: SampleShip; slotMain: string | null }) {
  const weapons = shipWeapons(ship);
  const roleJob = [ship.role ? `${humanise(ship.role).toLowerCase()} role` : '', ship.job ? `${humanise(ship.job).toLowerCase()} job` : ''].filter((part) => part !== '');
  return (
    <Paper withBorder p={6} aria-label={`Ship ${ship.name}`} display="flex" style={{ gap: 'var(--mantine-spacing-xs)', alignItems: 'flex-start' }}>
      {ship.picture ? <ShipPicture picture={ship.picture} shipName={ship.name} hullName={ship.hullName} wingNames={Object.fromEntries(ship.wings.map((wing) => [wing.id, wing.name]))} /> : null}
      <Stack gap={2} flex={1} miw={0}>
        <Group gap={6}>
          <Text size="sm" fw={700}>
            {ship.hullName}
          </Text>
          <Text size="xs" c="dimmed">
            {gameHullSizeName(ship.hullSize)}, {ship.dp} DP{roleJob.length > 0 ? `, ${roleJob.join(', ')}` : ''}
          </Text>
          {slotMain === null ? null : <FitBadge ship={ship} slotMain={slotMain} />}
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
        </Group>
        <Line label="Weapons">{gearText(weapons.main)}</Line>
        <Line label="PD">{gearText(weapons.pointDefense)}</Line>
        <Line label="Wings">{gearText(shipWings(ship))}</Line>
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
