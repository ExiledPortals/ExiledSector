import { SERVER_HINT } from '../../../api/client.ts';
import type { ShipPicture } from './shipPicture.ts';

export const QUALITIES = ['LOW', 'FACTION', 'ELITE'] as const;
export type Quality = (typeof QUALITIES)[number];
export const DEFAULT_FLEET_POINTS = 150;
export const DEFAULT_SEED = 1;
export const EXAMPLE_COUNT = 3;
const MAX_SEED = 99999;

export interface SampleWeapon {
  id: string;
  name: string;
  range: number;
  group: string;
  pointDefense: boolean;
}

export interface SampleWing {
  id: string;
  name: string;
}

export interface SampleNode {
  id: string;
  name: string;
  tier: string;
  charged: boolean;
  tag: string | null;
}

export interface SampleSkill {
  id: string;
  name: string;
  elite: boolean;
}

export interface SampleShip {
  name: string;
  hullId: string;
  hullName: string;
  hullSize: string;
  dp: number;
  role: string | null;
  job: string | null;
  safetyOverrides: boolean;
  convertedHangar: boolean;
  weapons: SampleWeapon[];
  wings: SampleWing[];
  nodes: SampleNode[];
  officerSkills: SampleSkill[];
  mainGroup: string | null;
  dedication: number | null;
  withComplement: number | null;
  statAmplification: number | null;
  tagAmplification: number | null;
  statSpill: number | null;
  tagSpill: number | null;
  rangeCoherence: number | null;
  officerFit: number | null;
  slot: string | null;
  slotScore: number;
  matchesSlot: boolean;
  picture?: ShipPicture | null;
}

export interface SampleFleet {
  realised: number | null;
  concentration: number | null;
  concentratedGroup: string | null;
  dpByGroup: Record<string, number>;
  ships: SampleShip[];
}

export interface SampleFleetResult {
  themeId: string | null;
  ours: SampleFleet;
  twin: SampleFleet;
  millis: number;
}

export interface SlotExamplesResult {
  fittingHulls: number;
  ships: SampleShip[];
  millis: number;
}

export interface SampleSettings {
  faction: string;
  fleetType: string;
  quality: Quality;
  level: number | null;
  seed: number;
}

export type SampleAnswer<TResult> = { result: TResult } | { note: string; pending: boolean };

export function fleetTypeName(fleetType: string): string {
  return fleetType
    .replace(/([a-z])([A-Z])/g, '$1 $2')
    .replace(/_/g, ' ')
    .toLowerCase();
}

export function rerolledSeed(currentSeed: number, random: () => number = Math.random): number {
  const seed = 1 + Math.floor(random() * MAX_SEED);
  return seed === currentSeed ? (seed % MAX_SEED) + 1 : seed;
}

function requestOf(planId: string, settings: SampleSettings) {
  return {
    plan: planId,
    faction: settings.faction,
    fleetType: settings.fleetType,
    quality: settings.quality,
    level: settings.level,
    seed: settings.seed,
  };
}

async function describeRequest<TResult>(body: unknown, isResult: (answer: Record<string, unknown>) => boolean): Promise<SampleAnswer<TResult>> {
  try {
    const response = await fetch('/api/describe', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Skill-Tree-Editor': '1' },
      body: JSON.stringify(body),
    });
    const answer = (await response.json()) as Record<string, unknown> & { pending?: boolean; message?: string; error?: string };
    if (isResult(answer)) {
      return { result: answer as unknown as TResult };
    }
    return { note: answer.message || answer.error || 'Preparing the fleet builder...', pending: Boolean(answer.pending) };
  } catch {
    return { note: `Building fleets needs the editor server - ${SERVER_HINT}.`, pending: false };
  }
}

export function fetchSampleFleet(planId: string, settings: SampleSettings, fleetPoints: number): Promise<SampleAnswer<SampleFleetResult>> {
  return describeRequest({ sampleFleet: { ...requestOf(planId, settings), fleetPoints } }, (answer) => 'ours' in answer && 'twin' in answer);
}

export function fetchSlotExamples(planId: string, slotId: string, settings: SampleSettings): Promise<SampleAnswer<SlotExamplesResult>> {
  return describeRequest({ slotExamples: { ...requestOf(planId, settings), slot: slotId, count: EXAMPLE_COUNT } }, (answer) => 'ships' in answer);
}

const BIG_TIERS = ['KEYSTONE', 'NOTABLE'];
const UNTAGGED = 'other';
const PERCENT = 100;

export interface GearLine {
  name: string;
  count: number;
  range: number | null;
}

function countedGear(entries: readonly { name: string; range: number | null }[]): GearLine[] {
  const lines = new Map<string, GearLine>();
  for (const entry of entries) {
    const key = `${entry.name}|${entry.range ?? ''}`;
    const line = lines.get(key);
    if (line) {
      line.count += 1;
    } else {
      lines.set(key, { name: entry.name, count: 1, range: entry.range });
    }
  }
  return [...lines.values()];
}

export function gearText(lines: readonly GearLine[]): string {
  return lines.map((line) => `${line.count > 1 ? `${line.count}× ` : ''}${line.name}${line.range === null ? '' : ` ${line.range}`}`).join(', ');
}

export function shipWeapons(ship: SampleShip): { main: GearLine[]; pointDefense: GearLine[] } {
  return {
    main: countedGear(ship.weapons.filter((weapon) => !weapon.pointDefense)),
    pointDefense: countedGear(ship.weapons.filter((weapon) => weapon.pointDefense)),
  };
}

export function shipWings(ship: SampleShip): GearLine[] {
  return countedGear(ship.wings.map((wing) => ({ name: wing.name, range: null })));
}

export function bigNodes(ship: SampleShip): SampleNode[] {
  return BIG_TIERS.flatMap((tier) => ship.nodes.filter((node) => node.tier === tier));
}

export function smallNodeCounts(ship: SampleShip): { tag: string; count: number }[] {
  const counts = new Map<string, number>();
  for (const node of ship.nodes) {
    if (!BIG_TIERS.includes(node.tier)) {
      const tag = node.tag ?? UNTAGGED;
      counts.set(tag, (counts.get(tag) ?? 0) + 1);
    }
  }
  return [...counts].map(([tag, count]) => ({ tag, count })).sort((first, second) => second.count - first.count || first.tag.localeCompare(second.tag));
}

export function measureText(value: number | null): string {
  return value === null ? '-' : `${Math.round(value * PERCENT)}%`;
}

export function fleetDp(fleet: SampleFleet): number {
  return fleet.ships.reduce((sum, ship) => sum + ship.dp, 0);
}

export interface SlotGroup {
  slotId: string;
  ships: SampleShip[];
  dp: number;
  matching: number;
}

export function shipsBySlot(fleet: SampleFleet, slotIds: readonly string[]): SlotGroup[] {
  return slotIds.map((slotId) => {
    const ships = fleet.ships.filter((ship) => ship.slot === slotId);
    return { slotId, ships, dp: ships.reduce((sum, ship) => sum + ship.dp, 0), matching: ships.filter((ship) => ship.matchesSlot).length };
  });
}
