import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import { splitList } from '../../../shared/csv.ts';
import type { BuildPlanFacts } from './facts.ts';
import { defaultPlanFaction, factionNames, groupNoun, joinWords, planName, slotName, tagName } from './planNames.ts';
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

export function mountedGroups(slot: PlanSlot): string[] {
  return [slot.main, ...splitList(slot.complement)];
}

function groupsOfFocusTag(tag: string, groups: readonly string[]): string[] {
  if (tag === ENERGY_FOCUS_TAG) {
    return ENERGY_GROUPS;
  }
  return groups.includes(tag) ? [tag] : [];
}

function unknownGroups(label: string, ids: readonly string[], groups: readonly string[]): string[] {
  return ids.filter((id) => !groups.includes(id)).map((id) => `${label} "${id}" is not a weapon group`);
}

function weightProblems(label: string, text: string, isKnown: (id: string) => boolean, unknownWhat: string): string[] {
  const problems: string[] = [];
  for (const entry of parseWeights(text)) {
    if (entry.id === '' || (entry.weight !== '' && !NUMBER.test(entry.weight))) {
      problems.push(`${label} entry "${entry.id}:${entry.weight}" needs a weight of 0 or more`);
    } else if (!isKnown(entry.id)) {
      problems.push(`${label} "${entry.id}" is not ${unknownWhat}`);
    }
  }
  return problems;
}

function chanceProblem(label: string, text: string): string[] {
  if (text === '' || (NUMBER.test(text) && Number(text) <= 1)) {
    return [];
  }
  return [`${label} chance ${text} is not from 0 to 1`];
}

function hullTokenProblems(slot: PlanSlot, npcPlans: NpcPlanVocabulary): string[] {
  return splitList(slot.hulls)
    .filter((token) => {
      const fact = token.startsWith(npcPlans.notFactPrefix) ? token.slice(npcPlans.notFactPrefix.length) : token;
      return !npcPlans.hullSizes.includes(token) && !npcPlans.hullFacts.includes(fact);
    })
    .map((token) => `Hulls "${token}" is not a hull size or hull fact`);
}

function unmountedGroupProblems(slot: PlanSlot, groups: readonly string[]): string[] {
  const mounted = mountedGroups(slot);
  const problems: string[] = [];
  for (const [label, text] of [
    ['Pressure', slot.pressure],
    ['Spike', slot.spike],
    ['Armour cracking', slot.finisher],
  ] as const) {
    for (const group of splitList(text)) {
      if (groups.includes(group) && !mounted.includes(group)) {
        problems.push(`${label} uses ${groupNoun(group)}, which the slot doesn't mount`);
      }
    }
  }
  for (const entry of parseWeights(slot.treeFocus)) {
    const focusGroups = groupsOfFocusTag(entry.id, groups);
    if (focusGroups.length > 0 && !focusGroups.some((group) => mounted.includes(group))) {
      problems.push(`Tree focus leans to ${tagName(entry.id).toLowerCase()}, which the slot doesn't mount`);
    }
  }
  return problems;
}

function factProblems(plan: BuildPlan, slot: PlanSlot, facts: BuildPlanFacts | null, factionIds: readonly string[]): string[] {
  const slotFacts = facts?.plans[plan.id]?.slots[slot.slot];
  if (!facts || !slotFacts || factionIds.length === 0) {
    return [];
  }
  const problems: string[] = [];
  const names = factionNames(facts, factionIds);
  const knowVerb = factionIds.length === 1 ? 'knows' : 'know';
  if (slotFacts.hulls.length === 0) {
    problems.push(`No ${joinWords(names, 'or')} hull fits`);
  }
  const mainIds = slotFacts.groups[slot.main];
  if (mainIds && mainIds.length === 0) {
    problems.push(`${joinWords(names)} ${knowVerb} no ${slot.main === STRIKECRAFT_GROUP ? 'fighter wings' : groupNoun(slot.main)}`);
  }
  return problems;
}

function idProblems(plan: BuildPlan, slotIndex: number): string[] {
  const slot = plan.slots[slotIndex];
  if (slot.slot === '') {
    return ['No slot id, so the game skips the slot'];
  }
  return plan.slots.slice(0, slotIndex).some((earlier) => earlier.slot === slot.slot) ? [`A slot above is also ${slot.slot}, so the game skips this one`] : [];
}

function pickProblems(label: string, picked: string, known: boolean, sourceFile: string): string[] {
  if (picked === '') {
    return [`No ${label.toLowerCase()}`];
  }
  return known ? [] : [`${label} "${picked}" is not in ${sourceFile}`];
}

export function slotIssues(plan: BuildPlan, slotIndex: number, context: PlanCheckContext, facts: BuildPlanFacts | null): string[] {
  const slot = plan.slots[slotIndex];
  const { npcPlans } = context;
  const problems: string[] = [...idProblems(plan, slotIndex)];
  problems.push(...hullTokenProblems(slot, npcPlans));
  if (!parseShare(slot.share, npcPlans.restShare)) {
    problems.push(`Share "${slot.share}" is not min-max, one number or ${npcPlans.restShare}`);
  }
  if (!npcPlans.groups.includes(slot.main)) {
    problems.push(slot.main === '' ? 'No main group, so the game skips the slot' : `Main group "${slot.main}" is not a weapon group, so the game skips the slot`);
  }
  problems.push(...unknownGroups('Complement', splitList(slot.complement), npcPlans.groups));
  problems.push(...unknownGroups('Pressure', splitList(slot.pressure), npcPlans.groups));
  problems.push(...unknownGroups('Spike', splitList(slot.spike), npcPlans.groups));
  problems.push(...unknownGroups('Armour cracking', splitList(slot.finisher), npcPlans.groups));
  problems.push(...unmountedGroupProblems(slot, npcPlans.groups));
  if (!npcPlans.ranges.includes(slot.range)) {
    problems.push(slot.range === '' ? 'No range' : `Range "${slot.range}" is not ${joinWords(npcPlans.ranges, 'or')}`);
  }
  problems.push(...pickProblems('Role', slot.role, context.roleIds.has(slot.role), 'npc_roles.csv'));
  problems.push(...pickProblems('Job', slot.job, context.jobIds.has(slot.job), 'npc_jobs.csv'));
  problems.push(
    ...weightProblems('Tree focus', slot.treeFocus, (tag) => context.shipThemeTags.has(tag) || npcPlans.npcTags.includes(tag), 'a theme or NPC tag'),
  );
  problems.push(...weightProblems('Officer skill', slot.officerSkills, (skillId) => npcPlans.officerSkills.includes(skillId), 'one the NPC builder manages'));
  problems.push(...chanceProblem('Safety Overrides', slot.safetyOverrides));
  problems.push(...chanceProblem('Converted Hangar', slot.convertedHangar));
  problems.push(...factProblems(plan, slot, facts, planFactionIds(plan.id, context.factionsByTheme, npcPlans.defaultPlanSuffix)));
  return problems;
}

function planIdProblems(plan: BuildPlan, plans: readonly BuildPlan[], context: PlanCheckContext, facts: BuildPlanFacts | null): string[] {
  const { npcPlans } = context;
  const problems: string[] = [];
  const isTheme = context.factionsByTheme.has(plan.id);
  const defaultFaction = defaultPlanFaction(plan.id, npcPlans);
  if (plan.id === '') {
    problems.push('The plan has no id');
  } else if (!isTheme && defaultFaction === null) {
    problems.push(`${plan.id} is not a fleet theme or <faction>${npcPlans.defaultPlanSuffix}, so no fleet uses it`);
  } else if (!isTheme && defaultFaction !== null && facts && facts.factions.length > 0 && !facts.factions.includes(defaultFaction)) {
    problems.push(`No vanilla faction has the id ${defaultFaction}`);
  }
  if (plans.filter((other) => other.id === plan.id).length > 1) {
    problems.push(`Another plan is also ${plan.id}; the game merges their slots`);
  }
  return problems;
}

function shareProblems(plan: BuildPlan, npcPlans: NpcPlanVocabulary): string[] {
  const shares = plan.slots.map((slot) => parseShare(slot.share, npcPlans.restShare)).filter((share): share is SlotShare => share !== null);
  const problems: string[] = [];
  const restSlots = shares.filter((share) => share.rest).length;
  if (restSlots > 1) {
    problems.push(`${restSlots} slots take the ${npcPlans.restShare}; the game keeps only the first`);
  }
  const minSum = shares.reduce((sum, share) => sum + share.min, 0);
  const maxSum = shares.reduce((sum, share) => sum + share.max, 0);
  if (minSum > 1 + SHARE_TOLERANCE) {
    problems.push(`The smallest shares already add up to ${percent(minSum)}`);
  }
  if (maxSum < 1 - SHARE_TOLERANCE) {
    problems.push(`The largest shares add up to only ${percent(maxSum)} and no slot takes the ${npcPlans.restShare}`);
  }
  return problems;
}

function planLevelIssues(plan: BuildPlan, plans: readonly BuildPlan[], context: PlanCheckContext, facts: BuildPlanFacts | null): string[] {
  const problems = planIdProblems(plan, plans, context, facts);
  if (plan.slots.length === 0) {
    return [...problems, 'The plan has no slots'];
  }
  return [...problems, ...shareProblems(plan, context.npcPlans)];
}

export function planIssues(plan: BuildPlan, plans: readonly BuildPlan[], context: PlanCheckContext, facts: BuildPlanFacts | null): PlanIssue[] {
  return [
    ...planLevelIssues(plan, plans, context, facts).map((message) => ({ slotIndex: null, message })),
    ...plan.slots.flatMap((_, slotIndex) => slotIssues(plan, slotIndex, context, facts).map((message) => ({ slotIndex, message }))),
  ];
}

export function issueMessages(issues: readonly PlanIssue[], slotIndex: number | null): string[] {
  return issues.filter((issue) => issue.slotIndex === slotIndex).map((issue) => issue.message);
}

export function allPlanWarnings(plans: readonly BuildPlan[], context: PlanCheckContext, facts: BuildPlanFacts | null): string[] {
  return plans.flatMap((plan) => {
    const name = planName(plan.id, context.npcPlans, facts);
    return planIssues(plan, plans, context, facts).map((issue) =>
      issue.slotIndex === null ? `${name}: ${issue.message}` : `${name}, ${slotName(plan.slots[issue.slotIndex], issue.slotIndex)}: ${issue.message}`,
    );
  });
}
