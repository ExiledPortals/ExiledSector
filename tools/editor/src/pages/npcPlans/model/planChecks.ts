import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import { splitList } from '../../../shared/csv.ts';
import { isUnsignedNumberText } from '../../../shared/decimalText.ts';
import { parseTechPosition } from '../../../shared/techLine.ts';
import { buildaroundIssues } from './buildaroundChecks.ts';
import {
  auraWeightProblems,
  officerSkillWeightProblems,
  problem,
  treeFocusProblems,
  weaponBiasProblems,
  weightProblems,
  type PlanCheckContext,
  type PlanFaction,
  type Problem,
} from './checkProblems.ts';
import { buildFacts, slotBuilds, slotHullIds, type BuildPlanFacts } from './facts.ts';
import { groupNoun, joinWords, tagName } from './planNames.ts';
import {
  parseWeights,
  slotBuildarounds,
  slotBuildIds,
  slotPrefersSpeed,
  splashChancePercent,
  type BuildPlan,
  type ElitePlan,
  type PlanSlot,
  type ShipBuild,
} from './plans.ts';

const WHOLE_WEIGHT = /^[0-9]+(\.0+)?$/;
const ENERGY_FOCUS_TAG = 'energy';
const ENERGY_GROUPS = ['non_beam_energy', 'beam'];
const STRIKECRAFT_GROUP = 'strikecraft';
const PERCENT = 100;
const SHARE_TOLERANCE = 0.0001;

export interface PlanIssue extends Problem {
  slotIndex: number | null;
}

export interface SlotShare {
  target: number;
  optional: boolean;
  rest: boolean;
}

export type ShareWords = Pick<NpcPlanVocabulary, 'restShare' | 'optionalShare'>;

function shipBuildProblem(build: ShipBuild, found: Problem): Problem {
  return { short: found.short, message: `Ship Build ${build.id}: ${found.message}` };
}

export function parseShare(shareText: string, words: ShareWords): SlotShare | null {
  const trimmed = shareText.trim();
  if (trimmed === words.restShare) {
    return { target: 0, optional: false, rest: true };
  }
  const optional = trimmed.endsWith(words.optionalShare);
  const targetText = optional ? trimmed.slice(0, trimmed.length - words.optionalShare.length).trim() : trimmed;
  if (!isUnsignedNumberText(targetText)) {
    return null;
  }
  const target = Number(targetText);
  return target > 1 ? null : { target, optional, rest: false };
}

export function badShareMessage(shareText: string, words: ShareWords): string {
  return `share "${shareText}", which is not a number from 0 to 1, that number followed by ${words.optionalShare}, or ${words.restShare}`;
}

export function percent(fraction: number): string {
  return `${Math.round(fraction * PERCENT)}%`;
}

export function mountedGroups(build: ShipBuild): string[] {
  return [build.main, ...splitList(build.complement)];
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

function hullTokenProblems(build: ShipBuild, npcPlans: NpcPlanVocabulary): Problem[] {
  return splitList(build.hulls)
    .filter((token) => {
      const fact = token.startsWith(npcPlans.notFactPrefix) ? token.slice(npcPlans.notFactPrefix.length) : token;
      return !npcPlans.hullSizes.includes(token) && !npcPlans.hullFacts.includes(fact);
    })
    .map((token) => problem('bad hull need', `Hulls "${token}" is not a hull size or hull fact`));
}

function unmountedFocusProblems(treeFocus: string, mounted: readonly string[], groups: readonly string[], unmountedBy: string): Problem[] {
  return parseWeights(treeFocus).flatMap((entry) => {
    const focusGroups = groupsOfFocusTag(entry.id, groups);
    return focusGroups.length > 0 && !focusGroups.some((group) => mounted.includes(group))
      ? [problem('tree focus not mounted', `Tree focus leans to ${tagName(entry.id).toLowerCase()}, which ${unmountedBy}`)]
      : [];
  });
}

function unmountedGroupProblems(build: ShipBuild, groups: readonly string[]): Problem[] {
  const mounted = mountedGroups(build);
  const problems: Problem[] = [];
  for (const [label, text] of [
    ['Pressure', build.pressure],
    ['Spike', build.spike],
    ['Armour cracking', build.finisher],
  ] as const) {
    for (const group of splitList(text)) {
      if (groups.includes(group) && !mounted.includes(group)) {
        problems.push(problem(`${label.toLowerCase()} not mounted`, `${label} uses ${groupNoun(group)}, which the build doesn't mount`));
      }
    }
  }
  return [...problems, ...unmountedFocusProblems(build.treeFocus, mounted, groups, "the build doesn't mount")];
}

function pickProblems(label: string, picked: string, known: boolean, sourceFile: string): Problem[] {
  if (picked === '') {
    return [problem(`no ${label.toLowerCase()}`, `No ${label.toLowerCase()}`)];
  }
  return known ? [] : [problem(`unknown ${label.toLowerCase()}`, `${label} "${picked}" is not in ${sourceFile}`)];
}

function mainGroupProblems(build: ShipBuild, npcPlans: NpcPlanVocabulary): Problem[] {
  if (npcPlans.groups.includes(build.main)) {
    return [];
  }
  return build.main === ''
    ? [problem('no main group', 'No main group, so the game skips the build')]
    : [problem('bad main group', `Main group "${build.main}" is not a weapon group, so the game skips the build`)];
}

function rangeProblems(build: ShipBuild, npcPlans: NpcPlanVocabulary): Problem[] {
  if (npcPlans.ranges.includes(build.range)) {
    return [];
  }
  return build.range === '' ? [problem('no range', 'No range')] : [problem('bad range', `Range "${build.range}" is not ${joinWords(npcPlans.ranges, 'or')}`)];
}

export function shipBuildIssues(build: ShipBuild, context: PlanCheckContext): Problem[] {
  const { npcPlans } = context;
  return [
    ...hullTokenProblems(build, npcPlans),
    ...mainGroupProblems(build, npcPlans),
    ...unknownGroups('Complement', splitList(build.complement), npcPlans.groups),
    ...unknownGroups('Pressure', splitList(build.pressure), npcPlans.groups),
    ...unknownGroups('Spike', splitList(build.spike), npcPlans.groups),
    ...unknownGroups('Armour cracking', splitList(build.finisher), npcPlans.groups),
    ...unmountedGroupProblems(build, npcPlans.groups),
    ...rangeProblems(build, npcPlans),
    ...pickProblems('Role', build.role, context.roleIds.has(build.role), 'npc_roles.csv'),
    ...pickProblems('Job', build.job, context.jobIds.has(build.job), 'npc_jobs.csv'),
    ...treeFocusProblems(parseWeights(build.treeFocus), context),
    ...officerSkillWeightProblems(parseWeights(build.officerSkills), context),
  ];
}

function factProblems(plan: BuildPlan, builds: readonly ShipBuild[], facts: BuildPlanFacts | null, factions: readonly PlanFaction[]): Problem[] {
  const hullIds = slotHullIds(facts, plan.id, builds);
  const names = factions.filter((faction) => faction.vanilla).map((faction) => faction.name);
  if (!facts || !hullIds || names.length === 0) {
    return [];
  }
  const problems: Problem[] = [];
  const knowVerb = names.length === 1 ? 'knows' : 'know';
  if (hullIds.length === 0) {
    problems.push(problem('no hull fits', `No ${joinWords(names, 'or')} hull fits`));
  }
  for (const build of builds) {
    const found = buildFacts(facts, plan.id, build.id);
    if (found && found.hulls.length === 0 && hullIds.length > 0) {
      problems.push(shipBuildProblem(build, problem('no hull fits build', `No ${joinWords(names, 'or')} hull fits`)));
    }
    const mainIds = found?.groups[build.main];
    if (mainIds && mainIds.length === 0) {
      const gear = build.main === STRIKECRAFT_GROUP ? 'fighter wings' : groupNoun(build.main);
      problems.push(shipBuildProblem(build, problem(`no known ${gear}`, `${joinWords(names)} ${knowVerb} no ${gear}`)));
    }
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

function slotBuildProblems(buildIds: readonly string[], context: PlanCheckContext): Problem[] {
  if (buildIds.length === 0) {
    return [problem('no ship build', 'The slot names no Ship Build, so no ship joins it')];
  }
  return buildIds
    .filter((buildId) => !context.shipBuilds.has(buildId))
    .map((buildId) => problem('unknown ship build', `Ship Build "${buildId}" is not in npc_ship_builds.csv`));
}

function slotBuildaroundProblems(slot: PlanSlot, context: PlanCheckContext): Problem[] {
  return slotBuildarounds(slot).flatMap((entry) => {
    if (entry.id === '' || (entry.weight !== '' && !isUnsignedNumberText(entry.weight))) {
      return [problem('bad buildaround', `Buildaround entry "${entry.id}:${entry.weight}" needs a weight of 0 or more`)];
    }
    const buildaround = context.buildarounds.get(entry.id);
    return buildaround
      ? buildaroundIssues(buildaround, context)
      : [problem('unknown buildaround', `Buildaround "${entry.id}" is not in npc_buildarounds.csv`)];
  });
}

export function slotIssues(plan: BuildPlan, slotIndex: number, context: PlanCheckContext, facts: BuildPlanFacts | null): Problem[] {
  const slot = plan.slots[slotIndex];
  const { npcPlans } = context;
  const builds = slotBuilds(slot, context.shipBuilds);
  const mounted = builds.flatMap(mountedGroups);
  return [
    ...idProblems(plan, slotIndex),
    ...(slot.defined ? [] : [problem('unknown slot', `Slot "${slot.slot}" is not in npc_slots.csv`)]),
    ...(parseShare(slot.share, npcPlans) ? [] : [problem('bad share', `Slot has ${badShareMessage(slot.share, npcPlans)}`)]),
    ...slotBuildProblems(slotBuildIds(slot), context),
    ...slotBuildaroundProblems(slot, context),
    ...(slotPrefersSpeed(slot) === null ? [problem('bad prefers speed', `Prefers speed "${slot.prefersSpeed}" is not yes or no`)] : []),
    ...treeFocusProblems(parseWeights(slot.treeFocus), context),
    ...officerSkillWeightProblems(parseWeights(slot.officerSkills), context),
    ...(builds.length > 0 ? unmountedFocusProblems(slot.treeFocus, mounted, npcPlans.groups, "the slot's Ship Builds don't mount") : []),
    ...builds.flatMap((build) => shipBuildIssues(build, context).map((found) => shipBuildProblem(build, found))),
    ...factProblems(plan, builds, facts, context.factionsByPlan.get(plan.id) ?? []),
  ];
}

function weaponWeightProblems(elitePlan: ElitePlan, facts: BuildPlanFacts | null): Problem[] {
  const problems: Problem[] = [];
  for (const entry of elitePlan.weaponWeights) {
    if (entry.weight !== '' && !WHOLE_WEIGHT.test(entry.weight)) {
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
    problems.push(
      ...weaponWeightProblems(elitePlan, facts),
      ...weightProblems('Role', elitePlan.roles, (roleId) => context.roleIds.has(roleId), 'in npc_roles.csv'),
      ...weaponBiasProblems('Weapon bias', elitePlan.weaponBias, context),
      ...treeFocusProblems(elitePlan.treeFocus, context),
      ...officerSkillWeightProblems(elitePlan.officerSkills, context),
      ...auraWeightProblems(parseWeights(elitePlan.auras), context),
    );
    if (parseTechPosition(elitePlan.tech) === null) {
      problems.push(problem('bad tech', `Tech "${elitePlan.tech}" is not a number from 0 to 100, so the game skips the archetype`));
    }
    if (elitePlan.splashChance !== '' && splashChancePercent(elitePlan.splashChance) === null) {
      problems.push(problem('bad splash chance', `Splash chance "${elitePlan.splashChance}" is not a number from 0 to 1, so the game uses the fleet's splash rates`));
    }
  }
  if (plans.filter((other) => other.id === plan.id).length > 1) {
    problems.push(problem('duplicate plan', `Another plan is also ${plan.id}; the game merges their slots`));
  }
  return problems;
}

export function shareProblems(plan: BuildPlan, npcPlans: NpcPlanVocabulary): Problem[] {
  const shares = plan.slots.map((slot) => parseShare(slot.share, npcPlans)).filter((share): share is SlotShare => share !== null);
  const problems: Problem[] = [];
  const restSlots = shares.filter((share) => share.rest).length;
  if (restSlots > 1) {
    problems.push(problem('two rest slots', `${restSlots} slots take the ${npcPlans.restShare}; the game keeps only the first`));
  }
  const targetSum = shares.reduce((sum, share) => sum + share.target, 0);
  if (targetSum > 1 + SHARE_TOLERANCE) {
    problems.push(problem('targets over 100%', `The targets add up to ${percent(targetSum)}`));
  }
  if (restSlots === 0 && targetSum < 1 - SHARE_TOLERANCE) {
    problems.push(problem('targets under 100%', `The targets add up to only ${percent(targetSum)} and no slot takes the ${npcPlans.restShare}`));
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
