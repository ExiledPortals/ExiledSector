import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import { splitList } from '../../../shared/csv.ts';
import type { BuildPlanFacts } from './facts.ts';
import { parseWeights, planFactionIds, type BuildPlan, type PlanSlot } from './plans.ts';

const NUMBER = /^[0-9]*\.?[0-9]+$/;
const SHARE_SEPARATOR = '-';
const ENERGY_FOCUS_TAG = 'energy';
const ENERGY_GROUPS = ['non_beam_energy', 'beam'];
const STRIKECRAFT_GROUP = 'strikecraft';
const PERCENT = 100;
const SHARE_TOLERANCE = 0.0001;

export interface PlanCheckContext {
  npcPlans: NpcPlanVocabulary;
  shipThemeTags: ReadonlySet<string>;
  roleIds: ReadonlySet<string>;
  jobIds: ReadonlySet<string>;
  factionsByTheme: ReadonlyMap<string, readonly string[]>;
}

export interface PlanIssue {
  slotIndex: number | null;
  message: string;
}

export interface SlotShare {
  min: number;
  max: number;
  rest: boolean;
}

export function parseShare(shareText: string, restShare: string): SlotShare | null {
  const trimmed = shareText.trim();
  if (trimmed === restShare) {
    return { min: 0, max: 1, rest: true };
  }
  const separator = trimmed.indexOf(SHARE_SEPARATOR);
  const minText = (separator < 0 ? trimmed : trimmed.slice(0, separator)).trim();
  const maxText = (separator < 0 ? trimmed : trimmed.slice(separator + 1)).trim();
  if (!NUMBER.test(minText) || !NUMBER.test(maxText)) {
    return null;
  }
  const min = Number(minText);
  const max = Number(maxText);
  return max > 1 || min > max ? null : { min, max, rest: false };
}

export function percent(fraction: number): string {
  return `${Math.round(fraction * PERCENT)}%`;
}

export function slotLabel(slot: PlanSlot, slotIndex: number): string {
  return slot.slot === '' ? `slot ${slotIndex + 1}` : slot.slot;
}

export function mountedGroups(slot: PlanSlot): string[] {
  return [slot.main, ...splitList(slot.complement)];
}

function groupsOfFocusTag(tag: string, groups: readonly string[]): string[] {
  if (tag === ENERGY_FOCUS_TAG) {
    return ENERGY_GROUPS;
  }
  return groups.includes(tag) ? [tag] : [];
}

function knownList(label: string, ids: readonly string[], knownIds: readonly string[]): string[] {
  return ids.filter((id) => !knownIds.includes(id)).map((id) => `${label} names ${id}, which is not one of ${knownIds.join(', ')}`);
}

function weightProblems(label: string, text: string, isKnown: (id: string) => boolean, unknownWhat: string): string[] {
  const problems: string[] = [];
  for (const entry of parseWeights(text)) {
    if (entry.id === '' || (entry.weight !== '' && !NUMBER.test(entry.weight))) {
      problems.push(`${label} entry "${entry.id}:${entry.weight}" needs id:weight with a weight of 0 or more`);
    } else if (!isKnown(entry.id)) {
      problems.push(`${label} names ${entry.id}, which is not ${unknownWhat}`);
    }
  }
  return problems;
}

function chanceProblem(label: string, text: string): string[] {
  if (text === '' || (NUMBER.test(text) && Number(text) <= 1)) {
    return [];
  }
  return [`${label} is ${text}, which is not a chance from 0 to 1`];
}

function hullTokenProblems(slot: PlanSlot, npcPlans: NpcPlanVocabulary): string[] {
  return splitList(slot.hulls)
    .filter((token) => {
      const fact = token.startsWith(npcPlans.notFactPrefix) ? token.slice(npcPlans.notFactPrefix.length) : token;
      return !npcPlans.hullSizes.includes(token) && !npcPlans.hullFacts.includes(fact);
    })
    .map((token) => `Hulls names ${token}, which is not a hull size or a hull fact`);
}

function unmountedGroupProblems(slot: PlanSlot, groups: readonly string[]): string[] {
  const mounted = mountedGroups(slot);
  const problems: string[] = [];
  for (const [label, text] of [
    ['Pressure', slot.pressure],
    ['Spike', slot.spike],
    ['Finisher', slot.finisher],
  ] as const) {
    for (const group of splitList(text)) {
      if (groups.includes(group) && !mounted.includes(group)) {
        problems.push(`${label} names ${group}, which is not the slot's main or complement group`);
      }
    }
  }
  for (const entry of parseWeights(slot.treeFocus)) {
    const focusGroups = groupsOfFocusTag(entry.id, groups);
    if (focusGroups.length > 0 && !focusGroups.some((group) => mounted.includes(group))) {
      problems.push(`Tree focus weights ${entry.id}, which is not the slot's main or complement group`);
    }
  }
  return problems;
}

function factProblems(plan: BuildPlan, slot: PlanSlot, facts: BuildPlanFacts | null, factionIds: readonly string[]): string[] {
  const planFacts = facts?.plans[plan.id];
  const slotFacts = planFacts?.slots[slot.slot];
  if (!facts || !slotFacts || factionIds.length === 0) {
    return [];
  }
  const problems: string[] = [];
  const knowVerb = factionIds.length === 1 ? 'knows' : 'know';
  if (slotFacts.hulls.length === 0) {
    problems.push(`No hull ${factionIds.join(' or ')} ${knowVerb} fits this slot`);
  }
  const mainIds = slotFacts.groups[slot.main];
  if (mainIds && mainIds.length === 0) {
    problems.push(
      slot.main === STRIKECRAFT_GROUP
        ? `${factionIds.join(' and ')} ${knowVerb} no fighter wing for its main group`
        : `${factionIds.join(' and ')} ${knowVerb} no ${slot.main} weapon for its main group`,
    );
  }
  return problems;
}

export function slotIssues(plan: BuildPlan, slotIndex: number, context: PlanCheckContext, facts: BuildPlanFacts | null): string[] {
  const slot = plan.slots[slotIndex];
  const { npcPlans } = context;
  const problems: string[] = [];
  if (slot.slot === '') {
    problems.push('The slot has no id, so the game skips it');
  } else if (plan.slots.slice(0, slotIndex).some((earlier) => earlier.slot === slot.slot)) {
    problems.push(`An earlier slot of the plan is also called ${slot.slot}, so the game skips this one`);
  }
  problems.push(...hullTokenProblems(slot, npcPlans));
  if (!parseShare(slot.share, npcPlans.restShare)) {
    problems.push(`Share "${slot.share}" needs min-max from 0 to 1, one number or ${npcPlans.restShare}`);
  }
  if (!npcPlans.groups.includes(slot.main)) {
    problems.push(`Main group "${slot.main}" is not one of ${npcPlans.groups.join(', ')}, so the game skips the slot`);
  }
  problems.push(...knownList('Complement', splitList(slot.complement), npcPlans.groups));
  problems.push(...knownList('Pressure', splitList(slot.pressure), npcPlans.groups));
  problems.push(...knownList('Spike', splitList(slot.spike), npcPlans.groups));
  problems.push(...knownList('Finisher', splitList(slot.finisher), npcPlans.groups));
  problems.push(...unmountedGroupProblems(slot, npcPlans.groups));
  if (!npcPlans.ranges.includes(slot.range)) {
    problems.push(`Range "${slot.range}" is not one of ${npcPlans.ranges.join(', ')}`);
  }
  if (!context.roleIds.has(slot.role)) {
    problems.push(slot.role === '' ? 'The slot has no role' : `Role ${slot.role} is not in npc_roles.csv`);
  }
  if (!context.jobIds.has(slot.job)) {
    problems.push(slot.job === '' ? 'The slot has no job' : `Job ${slot.job} is not in npc_jobs.csv`);
  }
  problems.push(
    ...weightProblems('Tree focus', slot.treeFocus, (tag) => context.shipThemeTags.has(tag) || npcPlans.npcTags.includes(tag), 'a ship theme tag or NPC tag'),
  );
  problems.push(...weightProblems('Officer skills', slot.officerSkills, (skillId) => npcPlans.officerSkills.includes(skillId), 'a managed officer skill'));
  problems.push(...chanceProblem('Safety overrides', slot.safetyOverrides));
  problems.push(...chanceProblem('Converted hangar', slot.convertedHangar));
  problems.push(...factProblems(plan, slot, facts, planFactionIds(plan.id, context.factionsByTheme, npcPlans.defaultPlanSuffix)));
  return problems;
}

function planLevelIssues(plan: BuildPlan, plans: readonly BuildPlan[], context: PlanCheckContext, facts: BuildPlanFacts | null): string[] {
  const { npcPlans } = context;
  const problems: string[] = [];
  const isTheme = context.factionsByTheme.has(plan.id);
  const isDefault = plan.id.endsWith(npcPlans.defaultPlanSuffix) && plan.id.length > npcPlans.defaultPlanSuffix.length;
  if (plan.id === '') {
    problems.push('The plan has no id');
  } else if (!isTheme && !isDefault) {
    problems.push(`${plan.id} is neither a theme in npc_fleet_themes.csv nor <faction>${npcPlans.defaultPlanSuffix}`);
  } else if (!isTheme && facts && facts.factions.length > 0) {
    const factionId = plan.id.slice(0, -npcPlans.defaultPlanSuffix.length);
    if (!facts.factions.includes(factionId)) {
      problems.push(`${factionId} is not a vanilla faction`);
    }
  }
  if (plans.filter((other) => other.id === plan.id).length > 1) {
    problems.push(`Another plan is also called ${plan.id}; the game merges their slots`);
  }
  if (plan.slots.length === 0) {
    problems.push('The plan has no slots');
    return problems;
  }
  const shares = plan.slots.map((slot) => parseShare(slot.share, npcPlans.restShare)).filter((share): share is SlotShare => share !== null);
  const restSlots = shares.filter((share) => share.rest).length;
  if (restSlots > 1) {
    problems.push(`${restSlots} slots take the ${npcPlans.restShare} share; the game keeps only the first`);
  }
  const minSum = shares.reduce((sum, share) => sum + share.min, 0);
  const maxSum = shares.reduce((sum, share) => sum + share.max, 0);
  if (minSum > 1 + SHARE_TOLERANCE) {
    problems.push(`The minimum shares add up to ${percent(minSum)}, over 100%`);
  }
  if (maxSum < 1 - SHARE_TOLERANCE) {
    problems.push(`The maximum shares add up to only ${percent(maxSum)}, under 100%, and no slot takes the ${npcPlans.restShare}`);
  }
  return problems;
}

export function planIssues(plan: BuildPlan, plans: readonly BuildPlan[], context: PlanCheckContext, facts: BuildPlanFacts | null): PlanIssue[] {
  return [
    ...planLevelIssues(plan, plans, context, facts).map((message) => ({ slotIndex: null, message })),
    ...plan.slots.flatMap((_, slotIndex) => slotIssues(plan, slotIndex, context, facts).map((message) => ({ slotIndex, message }))),
  ];
}

export function allPlanWarnings(plans: readonly BuildPlan[], context: PlanCheckContext, facts: BuildPlanFacts | null): string[] {
  return plans.flatMap((plan) =>
    planIssues(plan, plans, context, facts).map((issue) =>
      issue.slotIndex === null ? `${plan.id}: ${issue.message}` : `${plan.id}.${slotLabel(plan.slots[issue.slotIndex], issue.slotIndex)}: ${issue.message}`,
    ),
  );
}
