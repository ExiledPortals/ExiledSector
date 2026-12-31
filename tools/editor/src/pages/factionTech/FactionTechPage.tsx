import { Badge, Box, Button, Divider, Group, Loader, NativeSelect, NumberInput, ScrollArea, Stack, Switch, Table, Text, TextInput, Tooltip, UnstyledButton } from '@mantine/core';
import { useElementSize } from '@mantine/hooks';
import { useEffect, useRef, useState } from 'react';
import { DataToolbar } from '../../shared/DataToolbar.tsx';
import { DocumentState } from '../../shared/DocumentState.tsx';
import { clampTech, formatTech, TECH_LEVELS, TECH_MAX, TECH_MIN } from '../../shared/techLine.ts';
import { useDataDocument, type DataDocument } from '../../shared/useDataDocument.ts';
import { DEFAULT_CONTENT, type SampleContent } from '../../shared/sampleContent/sampleContent.ts';
import { SampleContentSwitch } from '../../shared/sampleContent/SampleContentSwitch.tsx';
import { useModdedContent } from '../../shared/sampleContent/useModdedContent.ts';
import {
  FACTION_TECH_RESOURCE,
  isOnLine,
  matchesSearch,
  overrideProblems,
  parseOverridesCsv,
  placeLabels,
  serializeOverridesCsv,
  setMarketOverride,
  setOverride,
  sharePercent,
  techRows,
  type FactionTechRow,
  type TechOverrides,
} from './model/factionTech.ts';
import { useFactionTech } from './useFactionTech.ts';

const SEARCH_WIDTH = 240;
const OVERRIDE_WIDTH = 90;
const MARKET_WIDTH = 120;
const TOOLTIP_WIDTH = 320;
const FALLBACK_LINE_WIDTH = 1200;
const AXIS_TOP = 34;
const AXIS_HEIGHT = 4;
const DOT_SIZE = 10;
const FIRST_LANE_TOP = AXIS_TOP + 22;
const LANE_HEIGHT = 26;
const LABEL_HEIGHT = 20;
const SCALE_STEP = 25;
const AUTOMATED_COLOUR = 'var(--mantine-color-gray-6)';
const OVERRIDE_COLOUR = 'var(--mantine-color-orange-6)';
const FACTION_COLOUR = 'var(--mantine-color-blue-6)';
const AXIS_GRADIENT = 'linear-gradient(to right, var(--mantine-color-orange-7), var(--mantine-color-gray-5), var(--mantine-color-cyan-6))';
const AUTOMATED_NOTE = 'Automated faction, shown on the line for reference.';
const MARKET_NOTE =
  'A market faction can roll every archetype within reach of its tech. Derived: Nexerelin lists it as a playable faction. Every other faction rolls none.';
const MARKET_DERIVED = 'derived';
const MARKET_YES = 'yes';
const MARKET_NO = 'no';
const UNLOADED_NOTE = 'Not in the loaded content, so only its override is shown.';
const DERIVED_NOTE =
  'The mean tech of the faction\u2019s combat hulls, counted by hull size (frigates 1, destroyers 2, cruisers 3, capitals 4), with low tech at 0, midline at 50 and high tech at 100. A skin counts as its base hull, and a hull of another design type as the tech it resembles most.';

export function FactionTechPage() {
  const document = useDataDocument<TechOverrides>({
    key: 'faction-tech',
    noun: 'tech override',
    fileNames: [FACTION_TECH_RESOURCE],
    parse: (files) => parseOverridesCsv(files[FACTION_TECH_RESOURCE].content),
    serialize: (model) => ({ [FACTION_TECH_RESOURCE]: serializeOverridesCsv(model) }),
    validate: overrideProblems,
    savedMessage: () => 'Saved the faction tech',
  });
  return (
    <DocumentState state={document.state} onRetry={() => void document.reload()}>
      {(model) => <FactionTechView model={model} document={document} />}
    </DocumentState>
  );
}

function colourOf(row: FactionTechRow): string {
  if (row.faction.automated) {
    return AUTOMATED_COLOUR;
  }
  return row.override === null ? FACTION_COLOUR : OVERRIDE_COLOUR;
}

function FactionTechView({ model, document }: { model: TechOverrides; document: DataDocument<TechOverrides> }) {
  const [content, setContent] = useState<SampleContent>(DEFAULT_CONTENT);
  const [search, setSearch] = useState('');
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [everyFaction, setEveryFaction] = useState(false);
  const modded = useModdedContent(content);
  const factionTech = useFactionTech(content);
  const rows = factionTech.factions ? techRows(factionTech.factions, model).filter((row) => matchesSearch(row, search)) : [];
  const lineRows = rows.filter(isOnLine);
  const tableRows = everyFaction ? rows : lineRows;
  const edits: FactionEdits = {
    onOverride: (factionId, position) => document.update((draft) => setOverride(draft as TechOverrides, factionId, position)),
    onMarket: (factionId, market) => document.update((draft) => setMarketOverride(draft as TechOverrides, factionId, market)),
  };
  return (
    <Stack h="100%" gap={0}>
      <Box px="md" py="xs">
        <DataToolbar document={document}>
          <SampleContentSwitch content={content} modded={modded.modded} loading={modded.loading} note={modded.note} onContent={setContent} />
          <TextInput size="xs" w={SEARCH_WIDTH} placeholder="Search factions" aria-label="Faction search" value={search} onChange={(event) => setSearch(event.currentTarget.value)} />
        </DataToolbar>
      </Box>
      <Divider />
      <ScrollArea style={{ flex: 1, minHeight: 0 }}>
        {factionTech.factions === null ? (
          <Group gap="xs" p="md">
            {factionTech.loading ? <Loader size="xs" /> : null}
            <Text size="sm" c="dimmed" aria-label="Faction tech note">
              {factionTech.note ?? 'Reading the factions...'}
            </Text>
            {factionTech.failed ? (
              <Button size="xs" variant="default" onClick={factionTech.retry}>
                Retry
              </Button>
            ) : null}
          </Group>
        ) : (
          <Stack gap="md" p="md">
            <TechLegend />
            <TechLine rows={lineRows} selectedId={selectedId} onSelect={setSelectedId} />
            <UnplacedFactions rows={lineRows} />
            <Switch
              size="xs"
              label="Every faction"
              checked={everyFaction}
              onChange={(event) => setEveryFaction(event.currentTarget.checked)}
            />
            <FactionTechTable rows={tableRows} selectedId={selectedId} onSelect={setSelectedId} edits={edits} />
          </Stack>
        )}
      </ScrollArea>
    </Stack>
  );
}

function LegendDot({ colour, label }: { colour: string; label: string }) {
  return (
    <Group gap={4} wrap="nowrap">
      <Box w={DOT_SIZE} h={DOT_SIZE} style={{ borderRadius: '50%', background: colour }} />
      <Text size="xs">{label}</Text>
    </Group>
  );
}

function TechLegend() {
  return (
    <Group gap="md">
      <LegendDot colour={FACTION_COLOUR} label="Derived" />
      <LegendDot colour={OVERRIDE_COLOUR} label="Overridden" />
      <LegendDot colour={AUTOMATED_COLOUR} label="Automated" />
    </Group>
  );
}

function TechLine({ rows, selectedId, onSelect }: { rows: readonly FactionTechRow[]; selectedId: string | null; onSelect: (factionId: string) => void }) {
  const { ref, width } = useElementSize();
  const lineWidth = width > 0 ? width : FALLBACK_LINE_WIDTH;
  const placed = placeLabels(rows, lineWidth);
  const laneCount = Math.max(1, ...placed.map((label) => label.lane + 1));
  const scale = Array.from({ length: (TECH_MAX - TECH_MIN) / SCALE_STEP + 1 }, (_, index) => TECH_MIN + index * SCALE_STEP);
  return (
    <Box ref={ref} pos="relative" h={FIRST_LANE_TOP + laneCount * LANE_HEIGHT} aria-label="Tech line">
      {TECH_LEVELS.map((techLevel) => (
        <Text
          key={techLevel.id}
          size="sm"
          fw={700}
          pos="absolute"
          top={0}
          style={{ left: `${techLevel.position}%`, transform: `translateX(-${techLevel.position}%)` }}
        >
          {techLevel.label}
        </Text>
      ))}
      {scale.map((position) => (
        <Text key={position} size="xs" c="dimmed" pos="absolute" top={AXIS_TOP - 16} style={{ left: `${position}%`, transform: `translateX(-${position}%)` }}>
          {position}
        </Text>
      ))}
      <Box pos="absolute" top={AXIS_TOP} left={0} right={0} h={AXIS_HEIGHT} style={{ borderRadius: AXIS_HEIGHT, background: AXIS_GRADIENT }} />
      {placed.map((label) => {
        const labelTop = FIRST_LANE_TOP + label.lane * LANE_HEIGHT;
        const selected = label.row.faction.id === selectedId;
        const colour = colourOf(label.row);
        return (
          <Box key={label.row.faction.id}>
            <Box
              pos="absolute"
              top={AXIS_TOP + AXIS_HEIGHT / 2 - DOT_SIZE / 2}
              w={DOT_SIZE}
              h={DOT_SIZE}
              style={{ left: `${label.position}%`, transform: 'translateX(-50%)', borderRadius: '50%', background: colour }}
            />
            <Box
              pos="absolute"
              top={AXIS_TOP + AXIS_HEIGHT}
              w={1}
              h={labelTop - AXIS_TOP - AXIS_HEIGHT}
              style={{ left: `${label.position}%`, background: colour, opacity: 0.5 }}
            />
            <UnstyledButton
              pos="absolute"
              top={labelTop}
              left={label.labelLeft}
              w={label.labelWidth}
              h={LABEL_HEIGHT}
              aria-label={`Place ${label.row.faction.id}`}
              title={`${label.row.faction.name} (${label.row.faction.id}): ${formatTech(label.position)}`}
              onClick={() => onSelect(label.row.faction.id)}
              style={{
                border: `1px solid ${colour}`,
                borderRadius: 4,
                background: selected ? colour : 'var(--mantine-color-body)',
                color: selected ? 'var(--mantine-color-white)' : undefined,
                textAlign: 'center',
              }}
            >
              <Text size="xs" truncate>
                {label.row.faction.name}
              </Text>
            </UnstyledButton>
          </Box>
        );
      })}
    </Box>
  );
}

function UnplacedFactions({ rows }: { rows: readonly FactionTechRow[] }) {
  const unplaced = rows.filter((row) => row.loaded && row.position === null);
  if (unplaced.length === 0) {
    return null;
  }
  return (
    <Text size="sm" aria-label="Factions without combat hulls">
      {`No combat hulls: ${unplaced.map((row) => row.faction.name).join(', ')}`}
    </Text>
  );
}

interface FactionEdits {
  onOverride: (factionId: string, position: number | null) => void;
  onMarket: (factionId: string, market: boolean | null) => void;
}

interface FactionTechTableProps {
  rows: readonly FactionTechRow[];
  selectedId: string | null;
  onSelect: (factionId: string) => void;
  edits: FactionEdits;
}

function FactionTechTable({ rows, selectedId, onSelect, edits }: FactionTechTableProps) {
  return (
    <Table striped highlightOnHover aria-label="Faction tech">
      <Table.Thead>
        <Table.Tr>
          <Table.Th>Faction</Table.Th>
          <Table.Th>Mod</Table.Th>
          <Table.Th>
            <Tooltip multiline maw={TOOLTIP_WIDTH} label={MARKET_NOTE}>
              <Text size="sm" fw={700} w="fit-content">
                Market
              </Text>
            </Tooltip>
          </Table.Th>
          <Table.Th>Combat hulls</Table.Th>
          {TECH_LEVELS.map((techLevel) => (
            <Table.Th key={techLevel.id}>{techLevel.label}</Table.Th>
          ))}
          <Table.Th>
            <Tooltip multiline maw={TOOLTIP_WIDTH} label={DERIVED_NOTE}>
              <Text size="sm" fw={700} w="fit-content">
                Derived
              </Text>
            </Tooltip>
          </Table.Th>
          <Table.Th>Override</Table.Th>
          <Table.Th>Tech</Table.Th>
        </Table.Tr>
      </Table.Thead>
      <Table.Tbody>
        {rows.map((row) => (
          <FactionTechTableRow key={row.faction.id} row={row} selected={row.faction.id === selectedId} onSelect={onSelect} edits={edits} />
        ))}
      </Table.Tbody>
    </Table>
  );
}

interface FactionTechTableRowProps {
  row: FactionTechRow;
  selected: boolean;
  onSelect: (factionId: string) => void;
  edits: FactionEdits;
}

function marketChoice(marketOverride: boolean | null): string {
  if (marketOverride === null) {
    return MARKET_DERIVED;
  }
  return marketOverride ? MARKET_YES : MARKET_NO;
}

function marketOverrideFrom(choice: string): boolean | null {
  return choice === MARKET_DERIVED ? null : choice === MARKET_YES;
}

function FactionTechTableRow({ row, selected, onSelect, edits }: FactionTechTableRowProps) {
  const { faction, override, position, marketOverride, loaded } = row;
  const tableRow = useRef<HTMLTableRowElement>(null);
  const overrideInput = useRef<HTMLInputElement>(null);
  useEffect(() => {
    if (selected) {
      tableRow.current?.scrollIntoView?.({ block: 'center' });
      overrideInput.current?.focus();
    }
  }, [selected]);
  return (
    <Table.Tr
      ref={tableRow}
      aria-label={`Faction ${faction.id}`}
      bg={selected ? 'var(--mantine-color-blue-light)' : undefined}
      onClick={() => onSelect(faction.id)}
    >
      <Table.Td>
        <Group gap={6} wrap="nowrap">
          <Text size="sm" title={faction.id}>
            {faction.name}
          </Text>
          {faction.automated ? (
            <Tooltip multiline maw={TOOLTIP_WIDTH} label={AUTOMATED_NOTE}>
              <Badge size="xs" variant="light" color="gray">
                Automated
              </Badge>
            </Tooltip>
          ) : null}
          {loaded ? null : (
            <Tooltip multiline maw={TOOLTIP_WIDTH} label={UNLOADED_NOTE}>
              <Badge size="xs" variant="light" color="orange">
                Not loaded
              </Badge>
            </Tooltip>
          )}
        </Group>
      </Table.Td>
      <Table.Td>
        <Text size="sm">{loaded ? (faction.mod ?? 'Vanilla') : ''}</Text>
      </Table.Td>
      <Table.Td>
        <NativeSelect
          size="xs"
          w={MARKET_WIDTH}
          aria-label={`${faction.id} market`}
          value={marketChoice(marketOverride)}
          data={[
            { value: MARKET_DERIVED, label: `Derived: ${faction.nexerelin ? 'yes' : 'no'}` },
            { value: MARKET_YES, label: 'Yes' },
            { value: MARKET_NO, label: 'No' },
          ]}
          onClick={(event) => event.stopPropagation()}
          onChange={(event) => edits.onMarket(faction.id, marketOverrideFrom(event.currentTarget.value))}
        />
      </Table.Td>
      <Table.Td>
        <Text size="sm">{loaded ? faction.hulls : ''}</Text>
      </Table.Td>
      {TECH_LEVELS.map((techLevel) => (
        <Table.Td key={techLevel.id}>
          <Text size="sm" aria-label={`${faction.id} ${techLevel.id} share`}>
            {loaded && faction.hulls > 0 ? `${sharePercent(faction, techLevel.id)}%` : ''}
          </Text>
        </Table.Td>
      ))}
      <Table.Td>
        <Text size="sm" aria-label={`${faction.id} derived`}>
          {faction.derived === null ? (loaded ? 'None' : '') : formatTech(faction.derived)}
        </Text>
      </Table.Td>
      <Table.Td>
        <NumberInput
          ref={overrideInput}
          size="xs"
          w={OVERRIDE_WIDTH}
          aria-label={`${faction.id} override`}
          placeholder="Derived"
          min={TECH_MIN}
          max={TECH_MAX}
          allowDecimal={false}
          allowNegative={false}
          value={override ?? ''}
          onChange={(value) => edits.onOverride(faction.id, value === '' || !Number.isFinite(Number(value)) ? null : clampTech(Number(value)))}
        />
      </Table.Td>
      <Table.Td>
        <Text size="sm" fw={override === null ? undefined : 700} aria-label={`${faction.id} tech`}>
          {position === null ? 'None' : formatTech(position)}
        </Text>
      </Table.Td>
    </Table.Tr>
  );
}
