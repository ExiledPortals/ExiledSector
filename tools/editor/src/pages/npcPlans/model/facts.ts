import { SERVER_HINT } from '../../../api/client.ts';
import type { BuildPlan } from './plans.ts';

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

export interface SlotFacts {
  hulls: string[];
  groups: Record<string, string[]>;
}

export interface PlanFacts {
  knownHulls: string[];
  unknownWeapons?: string[];
  slots: Record<string, SlotFacts>;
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

export interface PlanFactsRequest {
  id: string;
  factions: string[];
  weapons: string[];
  slots: { id: string; hulls: string; main: string; complement: string }[];
}

export function planFactsRequests(
  plans: readonly BuildPlan[],
  factionsOf: (planId: string) => string[],
  weightedWeaponsOf: (planId: string) => string[],
): PlanFactsRequest[] {
  return plans.map((plan) => ({
    id: plan.id,
    factions: factionsOf(plan.id),
    weapons: weightedWeaponsOf(plan.id),
    slots: plan.slots.map((slot) => ({ id: slot.slot, hulls: slot.hulls, main: slot.main, complement: slot.complement })),
  }));
}

export function slotFacts(facts: BuildPlanFacts | null, planId: string, slotId: string): SlotFacts | null {
  return facts?.plans[planId]?.slots[slotId] ?? null;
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
