import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import { isUnsignedNumberText } from '../../../shared/decimalText.ts';
import type { Buildaround, ElitePlan, ShipBuild, WeightedEntry } from './plans.ts';

export interface PlanFaction {
  id: string;
  name: string;
  vanilla: boolean;
}

export interface PlanCheckContext {
  npcPlans: NpcPlanVocabulary;
  shipThemeTags: ReadonlySet<string>;
  roleIds: ReadonlySet<string>;
  jobIds: ReadonlySet<string>;
  auraIds: ReadonlySet<string>;
  elitePlans: ReadonlyMap<string, ElitePlan>;
  factionsByPlan: ReadonlyMap<string, readonly PlanFaction[]>;
  shipBuilds: ReadonlyMap<string, ShipBuild>;
  buildarounds: ReadonlyMap<string, Buildaround>;
  skillTypeNames: ReadonlyMap<string, string>;
}

export interface Problem {
  short: string;
  message: string;
}

export function problem(short: string, message: string): Problem {
  return { short, message };
}

export function weightProblems(label: string, entries: readonly WeightedEntry[], isKnown: (id: string) => boolean, unknownWhat: string): Problem[] {
  const problems: Problem[] = [];
  for (const entry of entries) {
    if (entry.id === '' || (entry.weight !== '' && !isUnsignedNumberText(entry.weight))) {
      problems.push(problem(`bad ${label.toLowerCase()}`, `${label} entry "${entry.id}:${entry.weight}" needs a weight of 0 or more`));
    } else if (!isKnown(entry.id)) {
      problems.push(problem(`unknown ${label.toLowerCase()}`, `${label} "${entry.id}" is not ${unknownWhat}`));
    }
  }
  return problems;
}

export function treeFocusProblems(treeFocus: readonly WeightedEntry[], context: PlanCheckContext): Problem[] {
  return weightProblems('Tree focus', treeFocus, (tag) => context.shipThemeTags.has(tag) || context.npcPlans.npcTags.includes(tag), 'a theme or NPC tag');
}

export function officerSkillWeightProblems(officerSkills: readonly WeightedEntry[], context: PlanCheckContext): Problem[] {
  return weightProblems('Officer skill', officerSkills, (skillId) => context.npcPlans.officerSkills.includes(skillId), 'one the NPC builder manages');
}

export function weaponBiasProblems(label: string, weaponBias: readonly WeightedEntry[], context: PlanCheckContext): Problem[] {
  return weightProblems(label, weaponBias, (tag) => context.npcPlans.weaponBiasTags.includes(tag), 'a weapon bias tag');
}

export function auraWeightProblems(auras: readonly WeightedEntry[], context: PlanCheckContext): Problem[] {
  return weightProblems('Aura', auras, (auraId) => context.auraIds.has(auraId), 'an aura item in hull_items.csv');
}
