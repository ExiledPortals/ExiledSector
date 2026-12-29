import { SERVER_HINT } from '../../../api/client.ts';
import { weaponRuleCheckText } from './buildarounds.ts';
import type { ShipBuild } from './plans.ts';
import type { ShipPicture } from './shipPicture.ts';

export const SAMPLE_CONTENTS = ['vanilla', 'modded'] as const;
export type SampleContent = (typeof SAMPLE_CONTENTS)[number];
export type GateSetting = 'met' | 'unmet';
export const DEFAULT_CONTENT: SampleContent = 'modded';
export const DEFAULT_FLEET_POINTS = 200;
export const DEFAULT_LEVEL = 50;
export const DEFAULT_SEED = 1;
const MAX_SEED = 99999;

export interface SampleWeapon {
  id: string;
  name: string;
  range: number;
  group: string;
  pointDefense: boolean;
  mod?: string;
  scripted?: boolean;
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

export interface SampleChecklistNode {
  id: string;
  name: string;
  applies: boolean;
  taken: boolean;
  ifEligible: boolean;
  integrated: boolean;
  integratedOnShip: boolean;
  needed: number;
  takenCount: number;
  arcTarget: number | null;
  chance: number | null;
  optional: boolean;
}

export interface SampleChecklistWing {
  id: string;
  name: string;
  present: boolean;
  everyBay: boolean;
  needed: number;
  carried: number;
}

export interface SampleChecklistSkill {
  id: string;
  name: string;
  present: boolean;
}

export interface SampleWeaponRule {
  rule: string;
  share: number;
  met: boolean;
}

export interface SampleBuildaround {
  id: string;
  met: boolean;
  nodes: SampleChecklistNode[];
  wings: SampleChecklistWing[];
  weaponRules: SampleWeaponRule[];
  officerSkills: SampleChecklistSkill[];
  affinity: string | null;
  root: string | null;
  wingRole: string | null;
}

export interface UnslottedReason {
  slot: string;
  reason: string;
}

export interface SampleShip {
  name: string;
  hullId: string;
  hullName: string;
  hullSize: string;
  dp: number;
  officerLevel: number;
  personality: string | null;
  role: string | null;
  job: string | null;
  build: string | null;
  buildaround: SampleBuildaround | null;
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
  unslottedReasons?: UnslottedReason[];
  picture?: ShipPicture | null;
  mod?: string;
  scriptedWeapons?: boolean;
  unrunHullMods?: string[];
}

export interface SampleFleet {
  realised: number | null;
  concentration: number | null;
  concentratedGroup: string | null;
  dpByGroup: Record<string, number>;
  ships: SampleShip[];
}

export interface SampleFleetResult {
  elitePlanId: string | null;
  fleet: SampleFleet;
  millis: number;
  content: SampleContent;
}

export interface GeneratedFleet {
  seed: number;
  result: SampleFleetResult;
}

export interface SlotHull {
  id: string;
  name: string;
  reason?: string;
  buildarounds?: string[];
}

export interface SlotBuildaroundNode {
  id: string;
  name: string;
  volume: string | null;
  anchor: string | null;
  gate: string | null;
  problem: string | null;
}

export interface SlotBuildaroundFacts {
  id: string;
  weight: number;
  usable: boolean;
  unusableReason: string | null;
  nodes: SlotBuildaroundNode[];
}

export interface SlotHullFacts {
  slot: string;
  admitted: number;
  qualifying: SlotHull[];
  failing: SlotHull[];
  buildarounds: SlotBuildaroundFacts[];
}

export interface SlotHullsResult {
  slots: SlotHullFacts[];
  millis: number;
  content: SampleContent;
}

export interface ModdedFaction {
  id: string;
  name: string;
}

export interface ModdedContent {
  mods: { id: string; name: string }[];
  addedDependencies: string[];
  missing: string[];
  skipped: { id: string; reason: string }[];
  factions: ModdedFaction[];
}

export interface SampleSettings {
  content: SampleContent;
  faction: string;
  fleetType: string;
  fleetPoints: number;
  level: number | null;
  seed: number;
  gates: GateSetting;
}

export type SampleAnswer<TResult> = { result: TResult } | { note: string; pending: boolean };

export function fleetTypeName(fleetType: string): string {
  return fleetType
    .replace(/([a-z])([A-Z])/g, '$1 $2')
    .replace(/_/g, ' ')
    .toLowerCase();
}

export function nextSeed(seed: number): number {
  return (seed % MAX_SEED) + 1;
}

export function randomSeed(): number {
  return Math.floor(Math.random() * MAX_SEED) + 1;
}

function requestOf(planId: string, settings: SampleSettings) {
  return {
    content: settings.content,
    plan: planId,
    faction: settings.faction,
    gates: settings.gates,
  };
}

export async function describeRequest<TResult>(body: unknown, isResult: (answer: Record<string, unknown>) => boolean): Promise<SampleAnswer<TResult>> {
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

function withContent<TResult>(answer: SampleAnswer<TResult>, content: SampleContent): SampleAnswer<TResult & { content: SampleContent }> {
  return 'result' in answer ? { result: { ...answer.result, content } } : answer;
}

export async function fetchSampleFleet(planId: string, settings: SampleSettings): Promise<SampleAnswer<SampleFleetResult>> {
  const request = { ...requestOf(planId, settings), fleetType: settings.fleetType, level: settings.level, seed: settings.seed, fleetPoints: settings.fleetPoints };
  const answer = await describeRequest<Omit<SampleFleetResult, 'content'>>({ sampleFleet: request }, (response) => 'fleet' in response);
  return withContent(answer, settings.content);
}

export async function fetchSlotHulls(planId: string, settings: SampleSettings): Promise<SampleAnswer<SlotHullsResult>> {
  const answer = await describeRequest<Omit<SlotHullsResult, 'content'>>({ slotHulls: requestOf(planId, settings) }, (response) => 'slots' in response);
  return withContent(answer, settings.content);
}

export function fetchModdedContent(): Promise<SampleAnswer<ModdedContent>> {
  return describeRequest({ sampleContent: { content: 'modded' } }, (answer) => 'factions' in answer);
}

const NO_CONTENT_REASON = 'no weapons, hulls, hull mods or factions';

export function moddedSummary(modded: ModdedContent): string[] {
  const libraries = modded.skipped.filter((skip) => skip.reason === NO_CONTENT_REASON).length;
  const otherSkips = modded.skipped.filter((skip) => skip.reason !== NO_CONTENT_REASON);
  return [
    `${modded.mods.length} mods with ships, weapons or factions loaded from the Starsector install${modded.addedDependencies.length > 0 ? `, ${modded.addedDependencies.length} of them as dependencies` : ''}.`,
    libraries > 0 ? `${libraries} enabled mods add none, so they are left out.` : '',
    ...otherSkips.map((skip) => `Left out ${skip.id}: ${skip.reason}.`),
    modded.missing.length > 0 ? `Enabled but not found: ${modded.missing.join(', ')}.` : '',
  ].filter((line) => line !== '');
}

const BIG_TIERS = ['KEYSTONE', 'NOTABLE'];
const UNTAGGED = 'other';
const PERCENT = 100;

export interface GearLine {
  name: string;
  count: number;
  range: number | null;
  mod: string | null;
}

function countedGear(entries: readonly { name: string; range: number | null; mod?: string }[]): GearLine[] {
  const lines = new Map<string, GearLine>();
  for (const entry of entries) {
    const key = `${entry.name}|${entry.range ?? ''}|${entry.mod ?? ''}`;
    const line = lines.get(key);
    if (line) {
      line.count += 1;
    } else {
      lines.set(key, { name: entry.name, count: 1, range: entry.range, mod: entry.mod ?? null });
    }
  }
  return [...lines.values()];
}

export function gearEntryText(line: GearLine): string {
  return `${line.count > 1 ? `${line.count}× ` : ''}${line.name}${line.range === null ? '' : ` ${line.range}`}`;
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

export function wantedMainGroup(ship: SampleShip, slotBuilds: readonly ShipBuild[]): string | null {
  return (slotBuilds.find((build) => build.id === ship.build) ?? slotBuilds[0])?.main ?? null;
}

export function shipWeaponRuleText(rule: SampleWeaponRule): string {
  return weaponRuleCheckText(rule.rule, rule.share);
}

export function fleetDp(fleet: SampleFleet): number {
  return fleet.ships.reduce((sum, ship) => sum + ship.dp, 0);
}

export interface ShownShip {
  key: string;
  ship: SampleShip;
  seed: number;
  content: SampleContent;
}

export interface ShipColumns {
  bySlot: Map<string, ShownShip[]>;
  unslotted: ShownShip[];
  totalDp: number;
}

export function shipColumns(fleets: readonly GeneratedFleet[], slotIds: readonly string[]): ShipColumns {
  const bySlot = new Map<string, ShownShip[]>(slotIds.map((slotId) => [slotId, []]));
  const unslotted: ShownShip[] = [];
  let totalDp = 0;
  fleets.forEach((generated, fleetIndex) => {
    for (const ship of generated.result.fleet.ships) {
      const shown = { key: `${fleetIndex}-${ship.name}`, ship, seed: generated.seed, content: generated.result.content };
      totalDp += ship.dp;
      const column = ship.slot === null ? undefined : bySlot.get(ship.slot);
      if (column) {
        column.push(shown);
      } else {
        unslotted.push(shown);
      }
    }
  });
  return { bySlot, unslotted, totalDp };
}

export function columnShare(ships: readonly ShownShip[], totalDp: number): number {
  return totalDp > 0 ? ships.reduce((sum, shown) => sum + shown.ship.dp, 0) / totalDp : 0;
}
