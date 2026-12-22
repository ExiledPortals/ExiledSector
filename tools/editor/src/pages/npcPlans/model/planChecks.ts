import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import { splitList } from '../../../shared/csv.ts';
import type { BuildPlanFacts } from './facts.ts';
import { factionNames, groupNoun, joinWords, tagName } from './planNames.ts';
import { namedFactionIds, parseWeights, type BuildPlan, type ElitePlan, type PlanSlot } from './plans.ts';

const NUMBER = /^[0-9]*\.?[0-9]+$/;
const WHOLE_NUMBER = /^[0-9]+(\.0+)?$/;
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
  elitePlans: ReadonlyMap<string, ElitePlan>;
}

export interface Problem {
  short: string;
  message: string;
}

export interface PlanIssue extends Problem {
  slotIndex: number | null;
}

export interface SlotShare {
  min: number;
  max: number;
  rest: boolean;
}

function problem(short: string, message: string): Problem {
  return { short, message };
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

function unknownGroups(label: string, ids: readonly string[], groups: readonly string[]): Problem[] {
  return ids.filter((id) => !groups.includes(id)).map((id) => problem(`bad ${label.toLowerCase()}`, `${label} "${id}" is not a weapon group`));
}

function weightProblems(label: string, text: string, isKnown: (id: string) => boolean, unknownWhat: string): Problem[] {
  const problems: Problem[] = [];
  for (const entry of parseWeights(text)) {
    if (entry.id === '' || (entry.weight !== '' && !NUMBER.test(entry.weight))) {
      problems.push(problem(`bad ${label.toLowerCase()}`, `${label} entry "${entry.id}:${entry.weight}" needs a weight of 0 or more`));
    } else if (!isKnown(entry.id)) {
      problems.push(problem(`unknown ${label.toLowerCase()}`, `${label} "${entry.id}" is not ${unknownWhat}`));
    }
  }
  return problems;
}

function chanceProblem(label: string, short: string, text: string): Problem[] {
  if (text === '' || (NUMBER.test(text) && Number(text) <= 1)) {
    return [];
  }
  return [problem(`bad ${short} chance`, `${label} chance ${text} is not from 0 to 1`)];
}

function hullTokenProblems(slot: PlanSlot, npcPlans: NpcPlanVocabulary): Problem[] {
  return splitList(slot.hulls)
    .filter((token) => {
      const fact = token.startsWith(npcPlans.notFactPrefix) ? token.slice(npcPlans.notFactPrefix.length) : token;
      return !npcPlans.hullSizes.includes(token) && !npcPlans.hullFacts.includes(fact);
    })
    .map((token) => problem('bad hull need', `Hulls "${token}" is not a hull size or hull fact`));
}

function unmountedGroupProblems(slot: PlanSlot, groups: readonly string[]): Problem[] {
  const mounted = mountedGroups(slot);
  const problems: Problem[] = [];
  for (const [label, text] of [
    ['Pressure', slot.pressure],
    ['Spike', slot.spike],
    ['Armour cracking', slot.finisher],
  ] as const) {
    for (const group of splitList(text)) {
      if (groups.includes(group) && !mounted.includes(group)) {
        problems.push(problem(`${label.toLowerCase()} not mounted`, `${label} uses ${groupNoun(group)}, which the slot doesn't mount`));
      }
    }
  }
  for (const entry of parseWeights(slot.treeFocus)) {
    const focusGroups = groupsOfFocusTag(entry.id, groups);
    if (focusGroups.length > 0 && !focusGroups.some((group) => mounted.includes(group))) {
      problems.push(problem('tree focus not mounted', `Tree focus leans to ${tagName(entry.id).toLowerCase()}, which the slot doesn't mount`));
    }
  }
  return problems;
}

function factProblems(plan: BuildPlan, slot: PlanSlot, facts: BuildPlanFacts | null, factionIds: readonly string[]): Problem[] {
  const slotFacts = facts?.plans[plan.id]?.slots[slot.slot];
  if (!facts || !slotFacts || factionIds.length === 0) {
    return [];
  }
  const problems: Problem[] = [];
  const names = factionNames(facts, factionIds);
  const knowVerb = factionIds.length === 1 ? 'knows' : 'know';
  if (slotFacts.hulls.length === 0) {
    problems.push(problem('no hull fits', `No ${joinWords(names, 'or')} hull fits`));
  }
  const mainIds = slotFacts.groups[slot.main];
  if (mainIds && mainIds.length === 0) {
    const gear = slot.main === STRIKECRAFT_GROUP ? 'fighter wings' : groupNoun(slot.main);
    problems.push(problem(`no known ${gear}`, `${joinWords(names)} ${knowVerb} no ${gear}`));
  }
  return problems;
}

function idProblems(plan: BuildPlan, slotIndex: number): Problem[] {
  const slot = plan.slots[slotIndex];
  if (slot.slot === '') {
    return [problem('no slot id', 'No slot id, so the game skips the slot')];
  }
  return plan.slots.slice(0, slotIndex).some((earlier) => earlier.slot === slot.slot)
    ? [problem('duplicate slot', `A slot above is also ${slot.slot}, so the game skips this one`)]
    : [];
}

function pickProblems(label: string, picked: string, known: boolean, sourceFile: string): Problem[] {
  if (picked === '') {
    return [problem(`no ${label.toLowerCase()}`, `No ${label.toLowerCase()}`)];
  }
  return known ? [] : [problem(`unknown ${label.toLowerCase()}`, `${label} "${picked}" is not in ${sourceFile}`)];
}

function mainGroupProblems(slot: PlanSlot, npcPlans: NpcPlanVocabulary): Problem[] {
  if (npcPlans.groups.includes(slot.main)) {
    return [];
  }
  return slot.main === ''
    ? [problem('no main group', 'No main group, so the game skips the slot')]
    : [problem('bad main group', `Main group "${slot.main}" is not a weapon group, so the game skips the slot`)];
}

function rangeProblems(slot: PlanSlot, npcPlans: NpcPlanVocabulary): Problem[] {
  if (npcPlans.ranges.includes(slot.range)) {
    return [];
  }
  return slot.range === '' ? [problem('no range', 'No range')] : [problem('bad range', `Range "${slot.range}" is not ${joinWords(npcPlans.ranges, 'or')}`)];
}

export function slotIssues(plan: BuildPlan, slotIndex: number, context: PlanCheckContext, facts: BuildPlanFacts | null): Problem[] {
  const slot = plan.slots[slotIndex];
  const { npcPlans } = context;
  return [
    ...idProblems(plan, slotIndex),
    ...hullTokenProblems(slot, npcPlans),
    ...(parseShare(slot.share, npcPlans.restShare) ? [] : [problem('bad share', `Share "${slot.share}" is not min-max, one number or ${npcPlans.restShare}`)]),
    ...mainGroupProblems(slot, npcPlans),
    ...unknownGroups('Complement', splitList(slot.complement), npcPlans.groups),
    ...unknownGroups('Pressure', splitList(slot.pressure), npcPlans.groups),
    ...unknownGroups('Spike', splitList(slot.spike), npcPlans.groups),
    ...unknownGroups('Armour cracking', splitList(slot.finisher), npcPlans.groups),
    ...unmountedGroupProblems(slot, npcPlans.groups),
    ...rangeProblems(slot, npcPlans),
    ...pickProblems('Role', slot.role, context.roleIds.has(slot.role), 'npc_roles.csv'),
    ...pickProblems('Job', slot.job, context.jobIds.has(slot.job), 'npc_jobs.csv'),
    ...weightProblems('Tree focus', slot.treeFocus, (tag) => context.shipThemeTags.has(tag) || npcPlans.npcTags.includes(tag), 'a theme or NPC tag'),
    ...weightProblems('Officer skill', slot.officerSkills, (skillId) => npcPlans.officerSkills.includes(skillId), 'one the NPC builder manages'),
    ...chanceProblem('Safety Overrides', 'SO', slot.safetyOverrides),
    ...chanceProblem('Converted Hangar', 'hangar', slot.convertedHangar),
    ...factProblems(plan, slot, facts, planFactionsOf(plan, context)),
  ];
}

function planFactionsOf(plan: BuildPlan, context: PlanCheckContext): string[] {
  const elitePlan = context.elitePlans.get(plan.id);
  return elitePlan ? namedFactionIds(elitePlan) : [];
}

function weaponWeightProblems(elitePlan: ElitePlan, facts: BuildPlanFacts | null): Problem[] {
  const problems: Problem[] = [];
  for (const entry of elitePlan.weaponWeights) {
    if (!WHOLE_NUMBER.test(entry.weight)) {
      problems.push(problem('bad weapon weight', `Weapon weight "${entry.id}:${entry.weight}" is not a whole number, so the game skips it`));
    } else if (facts && Object.keys(facts.weapons).length > 0 && !facts.weapons[entry.id]) {
      problems.push(problem('unknown weapon', `Weapon weight names ${entry.id}, which is not a vanilla weapon`));
    }
  }
  return problems;
}

function planIdProblems(plan: BuildPlan, plans: readonly BuildPlan[], context: PlanCheckContext, facts: BuildPlanFacts | null): Problem[] {
  const problems: Problem[] = [];
  const elitePlan = context.elitePlans.get(plan.id);
  if (plan.id === '') {
    problems.push(problem('no plan id', 'The plan has no id'));
  } else if (!elitePlan) {
    problems.push(problem('unused plan', `${plan.id} is not an elite plan in npc_elite_plans.csv, so no fleet uses it`));
  } else {
    problems.push(...weaponWeightProblems(elitePlan, facts));
  }
  if (plans.filter((other) => other.id === plan.id).length > 1) {
    problems.push(problem('duplicate plan', `Another plan is also ${plan.id}; the game merges their slots`));
  }
  return problems;
}

function shareProblems(plan: BuildPlan, npcPlans: NpcPlanVocabulary): Problem[] {
  const shares = plan.slots.map((slot) => parseShare(slot.share, npcPlans.restShare)).filter((share): share is SlotShare => share !== null);
  const problems: Problem[] = [];
  const restSlots = shares.filter((share) => share.rest).length;
  if (restSlots > 1) {
    problems.push(problem('two rest slots', `${restSlots} slots take the ${npcPlans.restShare}; the game keeps only the first`));
  }
  const minSum = shares.reduce((sum, share) => sum + share.min, 0);
  const maxSum = shares.reduce((sum, share) => sum + share.max, 0);
  if (minSum > 1 + SHARE_TOLERANCE) {
    problems.push(problem('minimums over 100%', `The smallest shares already add up to ${percent(minSum)}`));
  }
  if (maxSum < 1 - SHARE_TOLERANCE) {
    problems.push(problem('maximums under 100%', `The largest shares add up to only ${percent(maxSum)} and no slot takes the ${npcPlans.restShare}`));
  }
  return problems;
}

function planLevelIssues(plan: BuildPlan, plans: readonly BuildPlan[], context: PlanCheckContext, facts: BuildPlanFacts | null): Problem[] {
  const problems = planIdProblems(plan, plans, context, facts);
  if (plan.slots.length === 0) {
    return [...problems, problem('no slots', 'The plan has no slots')];
  }
  return [...problems, ...shareProblems(plan, context.npcPlans)];
}

export function planIssues(plan: BuildPlan, plans: readonly BuildPlan[], context: PlanCheckContext, facts: BuildPlanFacts | null): PlanIssue[] {
  return [
    ...planLevelIssues(plan, plans, context, facts).map((found) => ({ ...found, slotIndex: null })),
    ...plan.slots.flatMap((_, slotIndex) => slotIssues(plan, slotIndex, context, facts).map((found) => ({ ...found, slotIndex }))),
  ];
}

export function issuesOf(issues: readonly PlanIssue[], slotIndex: number | null): PlanIssue[] {
  return issues.filter((issue) => issue.slotIndex === slotIndex);
}
