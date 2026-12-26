import { SERVER_HINT } from '../../../api/client.ts';
import { slotBuildIds, type BuildPlan, type PlanSlot, type ShipBuild } from './plans.ts';

export interface HullSlotCount {
  type: string;
  size: string;
  count: number;
}

export interface HullFacts {
  name: string;
  size: string;
  bays: number;
  shield: string;
  phase: boolean;
  speed: number;
  slots: HullSlotCount[];
  builtInWeapons: string[];
  builtInWings: string[];
  groupShares: Record<string, number>;
}

export interface WeaponFacts {
  name: string;
  group: string | null;
  type: string;
  size: string;
  range: number;
  damageType: string;
  pointDefense: boolean;
}

export interface WingFacts {
  name: string;
  role: string;
  range: number;
}

export interface BuildFacts {
  hulls: string[];
  groups: Record<string, string[]>;
}

export interface PlanFacts {
  knownHulls: string[];
  unknownWeapons?: string[];
  builds: Record<string, BuildFacts>;
}

export interface BuildPlanFacts {
  factions: string[];
  hulls: Record<string, HullFacts>;
  weapons: Record<string, WeaponFacts>;
  wings: Record<string, WingFacts>;
  plans: Record<string, PlanFacts>;
  factionNames: Record<string, string>;
  skillNames: Record<string, string>;
}

export type BuildPlanFactsResult = { facts: BuildPlanFacts } | { note: string; pending: boolean };

export interface BuildFactsRequest {
  id: string;
  hulls: string;
  main: string;
  complement: string;
}

export interface PlanFactsRequest {
  id: string;
  factions: string[];
  weapons: string[];
  builds: BuildFactsRequest[];
}

export function slotBuilds(slot: PlanSlot, shipBuilds: ReadonlyMap<string, ShipBuild>): ShipBuild[] {
  return [...new Set(slotBuildIds(slot))].flatMap((buildId) => {
    const build = shipBuilds.get(buildId);
    return build ? [build] : [];
  });
}

export function planBuilds(plan: BuildPlan, shipBuilds: ReadonlyMap<string, ShipBuild>): ShipBuild[] {
  return [...new Set(plan.slots.flatMap((slot) => slotBuilds(slot, shipBuilds)))];
}

export function planFactsRequests(
  plans: readonly BuildPlan[],
  shipBuilds: ReadonlyMap<string, ShipBuild>,
  factionsOf: (planId: string) => string[],
  weightedWeaponsOf: (planId: string) => string[],
): PlanFactsRequest[] {
  return plans.map((plan) => ({
    id: plan.id,
    factions: factionsOf(plan.id),
    weapons: weightedWeaponsOf(plan.id),
    builds: planBuilds(plan, shipBuilds).map((build) => ({ id: build.id, hulls: build.hulls, main: build.main, complement: build.complement })),
  }));
}

export function buildFacts(facts: BuildPlanFacts | null, planId: string, buildId: string): BuildFacts | null {
  return facts?.plans[planId]?.builds[buildId] ?? null;
}

export function slotHullIds(facts: BuildPlanFacts | null, planId: string, builds: readonly ShipBuild[], minSpeed: number): string[] | null {
  const known = builds.map((build) => buildFacts(facts, planId, build.id)).filter((found): found is BuildFacts => found !== null);
  if (known.length === 0) {
    return null;
  }
  const hullIds = [...new Set(known.flatMap((found) => found.hulls))];
  return hullIds.filter((hullId) => (facts?.hulls[hullId]?.speed ?? 0) >= minSpeed);
}

export async function fetchBuildPlanFacts(plans: readonly PlanFactsRequest[]): Promise<BuildPlanFactsResult> {
  try {
    const response = await fetch('/api/describe', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Skill-Tree-Editor': '1' },
      body: JSON.stringify({ buildPlanFacts: { plans } }),
    });
    const body = (await response.json()) as Partial<BuildPlanFacts> & { pending?: boolean; message?: string; error?: string };
    if (body.hulls && body.plans) {
      return {
        facts: {
          factions: body.factions ?? [],
          hulls: body.hulls,
          weapons: body.weapons ?? {},
          wings: body.wings ?? {},
          plans: body.plans,
          factionNames: body.factionNames ?? {},
          skillNames: body.skillNames ?? {},
        },
      };
    }
    return { note: body.message || body.error || 'Preparing the hull and weapon checks...', pending: Boolean(body.pending) };
  } catch {
    return { note: `The hull and weapon checks need the editor server - ${SERVER_HINT}.`, pending: false };
  }
}
