import { parseCsvRecords, serializeCsvRecords, type CsvColumn, type CsvRecord, type CsvRecords } from '../../../shared/csv.ts';
import { parseTechPosition, techCell, TECH_MAX, withinReach } from '../../../shared/techLine.ts';
import { describeRequest, type SampleAnswer, type SampleContent } from '../../npcPlans/model/sampleFleets.ts';

export const FACTION_TECH_RESOURCE = 'npc-faction-tech';
const PERCENT = 100;
const LABEL_CHARACTER_WIDTH = 7;
const LABEL_PADDING = 18;
const LABEL_GAP = 6;

export interface TechOverride extends CsvRecord {
  market: string;
  tech: string;
  note: string;
}

export type TechOverrides = CsvRecords<TechOverride>;

export interface FactionTech {
  id: string;
  name: string;
  hulls: number;
  shares: Record<string, number>;
  derived: number | null;
  automated: boolean;
  nexerelin: boolean;
  mod?: string;
}

export interface FactionTechResult {
  content: SampleContent;
  reach: number;
  factions: FactionTech[];
}

export interface FactionTechRow {
  faction: FactionTech;
  override: number | null;
  position: number | null;
  marketOverride: boolean | null;
  market: boolean;
  loaded: boolean;
}

export interface TechPlacement {
  rows: readonly FactionTechRow[];
  reach: number;
}

export interface PlacedLabel {
  row: FactionTechRow;
  position: number;
  lane: number;
  labelLeft: number;
  labelWidth: number;
}

export const OVERRIDE_COLUMNS: readonly CsvColumn<TechOverride>[] = [
  { column: 'faction', field: 'id' },
  { column: 'market', field: 'market' },
  { column: 'tech', field: 'tech' },
  { column: 'note', field: 'note' },
];
const MARKET_YES = new Set(['yes', 'true', 'y', '1']);
const MARKET_NO = new Set(['no', 'false', 'n', '0']);

export function parseOverridesCsv(text: string): TechOverrides {
  return parseCsvRecords(text, OVERRIDE_COLUMNS);
}

export function serializeOverridesCsv(model: TechOverrides): string {
  return serializeCsvRecords(model.table, model.records, OVERRIDE_COLUMNS);
}

export function parseMarket(text: string): boolean | null {
  const flag = text.trim().toLowerCase();
  if (MARKET_YES.has(flag)) {
    return true;
  }
  return MARKET_NO.has(flag) ? false : null;
}

function recordOf(model: TechOverrides, factionId: string): TechOverride | undefined {
  return model.records.find((candidate) => candidate.id.trim() === factionId);
}

export function overrideOf(model: TechOverrides, factionId: string): number | null {
  const record = recordOf(model, factionId);
  return record ? parseTechPosition(record.tech) : null;
}

export function marketOverrideOf(model: TechOverrides, factionId: string): boolean | null {
  const record = recordOf(model, factionId);
  return record ? parseMarket(record.market) : null;
}

function updateRecord(model: TechOverrides, factionId: string, change: (record: TechOverride) => void): void {
  let record = recordOf(model, factionId);
  if (!record) {
    record = { cells: [], id: factionId, market: '', tech: '', note: '' };
    model.records.push(record);
  }
  change(record);
  if ([record.market, record.tech, record.note].every((cell) => cell.trim() === '')) {
    model.records.splice(model.records.indexOf(record), 1);
  }
}

export function setOverride(model: TechOverrides, factionId: string, position: number | null): void {
  updateRecord(model, factionId, (record) => {
    record.tech = techCell(position);
  });
}

export function setMarketOverride(model: TechOverrides, factionId: string, market: boolean | null): void {
  updateRecord(model, factionId, (record) => {
    record.market = market === null ? '' : market ? 'yes' : 'no';
  });
}

export function overrideProblems(model: TechOverrides): string[] {
  const techProblems = model.records
    .filter((record) => record.tech.trim() !== '' && parseTechPosition(record.tech) === null)
    .map((record) => `${record.id} has the tech "${record.tech}", which is not a number from 0 to 100`);
  const marketProblems = model.records
    .filter((record) => record.market.trim() !== '' && parseMarket(record.market) === null)
    .map((record) => `${record.id} has the market "${record.market}", which is not yes or no`);
  return [...techProblems, ...marketProblems];
}

function rowOf(faction: FactionTech, model: TechOverrides, loaded: boolean): FactionTechRow {
  const override = overrideOf(model, faction.id);
  const marketOverride = marketOverrideOf(model, faction.id);
  return { faction, override, position: override ?? faction.derived, marketOverride, market: marketOverride ?? faction.nexerelin, loaded };
}

export function techRows(factions: readonly FactionTech[], model: TechOverrides): FactionTechRow[] {
  const loadedIds = new Set(factions.map((faction) => faction.id));
  const unloaded = model.records
    .map((record) => record.id.trim())
    .filter((factionId) => factionId !== '' && !loadedIds.has(factionId))
    .filter((factionId) => overrideOf(model, factionId) !== null || marketOverrideOf(model, factionId) !== null)
    .map((factionId) => rowOf({ id: factionId, name: factionId, hulls: 0, shares: {}, derived: null, automated: false, nexerelin: false }, model, false));
  return [...factions.map((faction) => rowOf(faction, model, true)), ...unloaded];
}

export function isOnLine(row: FactionTechRow): boolean {
  return row.market || row.faction.automated;
}

export function reachedFactions({ rows, reach }: TechPlacement, planPosition: number): FactionTechRow[] {
  return rows.filter((row) => row.market && row.position !== null && withinReach(planPosition, row.position, reach));
}

export function factionsRolling(placement: TechPlacement, tech: string): FactionTechRow[] {
  const planPosition = parseTechPosition(tech);
  return planPosition === null ? [] : reachedFactions(placement, planPosition);
}

export function sharePercent(faction: FactionTech, techLevelId: string): number {
  return Math.round((faction.shares[techLevelId] ?? 0) * PERCENT);
}

export function matchesSearch(row: FactionTechRow, search: string): boolean {
  const needle = search.trim().toLowerCase();
  return needle === '' || [row.faction.id, row.faction.name, row.faction.mod ?? ''].some((text) => text.toLowerCase().includes(needle));
}

export function placeLabels(rows: readonly FactionTechRow[], lineWidth: number): PlacedLabel[] {
  const laneEnds: number[] = [];
  return rows
    .filter((row): row is FactionTechRow & { position: number } => row.position !== null)
    .sort((first, second) => first.position - second.position || first.faction.name.localeCompare(second.faction.name))
    .map((row) => {
      const labelWidth = Math.min(lineWidth, row.faction.name.length * LABEL_CHARACTER_WIDTH + LABEL_PADDING);
      const centre = (row.position / TECH_MAX) * lineWidth;
      const labelLeft = Math.max(0, Math.min(lineWidth - labelWidth, centre - labelWidth / 2));
      let lane = laneEnds.findIndex((laneEnd) => laneEnd + LABEL_GAP <= labelLeft);
      if (lane < 0) {
        lane = laneEnds.length;
        laneEnds.push(0);
      }
      laneEnds[lane] = labelLeft + labelWidth;
      return { row, position: row.position, lane, labelLeft, labelWidth };
    });
}

export function fetchFactionTech(content: SampleContent): Promise<SampleAnswer<FactionTechResult>> {
  return describeRequest({ factionTech: { content } }, (answer) => 'factions' in answer);
}
