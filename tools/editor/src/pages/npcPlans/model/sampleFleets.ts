import { SERVER_HINT } from '../../../api/client.ts';
import { weaponRuleText } from './buildarounds.ts';
import { humanise, joinWords } from './planNames.ts';
import type { ShipBuild } from './plans.ts';
import type { ShipPicture } from './shipPicture.ts';

export const SAMPLE_CONTENTS = ['vanilla', 'modded'] as const;
export type SampleContent = (typeof SAMPLE_CONTENTS)[number];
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

export interface SampleBuildaroundNode {
  id: string;
  name: string;
}

export interface SampleWeaponRule {
  rule: string;
  share: number;
  met: boolean;
}

export interface SampleBuildaround {
  id: string;
  met: boolean;
  missingNodes: SampleBuildaroundNode[];
  missingWings: string[];
  weaponRules: SampleWeaponRule[];
}

export interface SampleShip {
  name: string;
  hullId: string;
  hullName: string;
  hullSize: string;
  dp: number;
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
  picture?: ShipPicture | null;
  mod?: string;
  scriptedWeapons?: boolean;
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
  elite: SampleFleet;
  plain: SampleFleet;
  millis: number;
  content: SampleContent;
}

export interface SlotExamplesResult {
  fittingHulls: number;
  turnedAwayHulls: number;
  ships: SampleShip[];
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
    content: settings.content,
    plan: planId,
    faction: settings.faction,
    fleetType: settings.fleetType,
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

function withContent<TResult>(answer: SampleAnswer<TResult>, content: SampleContent): SampleAnswer<TResult & { content: SampleContent }> {
  return 'result' in answer ? { result: { ...answer.result, content } } : answer;
}

export async function fetchSampleFleet(planId: string, settings: SampleSettings, fleetPoints: number): Promise<SampleAnswer<SampleFleetResult>> {
  const answer = await describeRequest<Omit<SampleFleetResult, 'content'>>(
    { sampleFleet: { ...requestOf(planId, settings), fleetPoints } },
    (response) => 'elite' in response && 'plain' in response,
  );
  return withContent(answer, settings.content);
}

export async function fetchSlotExamples(planId: string, slotId: string, settings: SampleSettings): Promise<SampleAnswer<SlotExamplesResult>> {
  const answer = await describeRequest<Omit<SlotExamplesResult, 'content'>>(
    { slotExamples: { ...requestOf(planId, settings), slot: slotId, count: EXAMPLE_COUNT } },
    (response) => 'ships' in response,
  );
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

export function buildaroundShortfall(buildaround: SampleBuildaround): string {
  const missing = [...buildaround.missingNodes.map((node) => node.name), ...buildaround.missingWings.map(humanise)];
  const broken = buildaround.weaponRules.filter((rule) => !rule.met).map((rule) => `${weaponRuleText(rule.rule)} (has ${measureText(rule.share)})`);
  return [missing.length > 0 ? `missing ${joinWords(missing)}` : '', ...broken].filter((part) => part !== '').join('; ');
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
