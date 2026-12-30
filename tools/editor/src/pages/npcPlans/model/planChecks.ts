import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import { splitList } from '../../../shared/csv.ts';
import { parseTechPosition } from '../../../shared/techLine.ts';
import {
  AFFINITY_TAGS,
  D_MOD_COUNTS,
  MAX_D_MODS,
  WING_ROLES,
  buildaroundNodeEntries,
  buildaroundNodeTypeIds,
  buildaroundOfficerSkillIds,
  buildaroundWeaponRules,
  buildaroundWingEntries,
  parseBuildaroundNode,
  parseBuildaroundWing,
  parseWeaponRule,
  PERSONALITY_IDS,
  isWeaponRuleProperty,
  weaponPropertyParts,
  weaponRuleProperties,
  weaponRuleShare,
} from './buildarounds.ts';
import { buildFacts, slotBuilds, slotHullIds, type BuildPlanFacts } from './facts.ts';
import { factionNames, groupNoun, joinWords, tagName } from './planNames.ts';
import { MAX_AURAS } from './auras.ts';
import {
  parseWeights,
  slotBuildarounds,
  slotBuildIds,
  slotPrefersSpeed,
  splashChancePercent,

  WEAPON_BIAS_TAGS,
  type Buildaround,
  type BuildPlan,
  type ElitePlan,
  type PlanSlot,
  type ShipBuild,
} from './plans.ts';

const NUMBER = /^[0-9]*\.?[0-9]+$/;
const WHOLE_NUMBER = /^[0-9]+(\.0+)?$/;

const ENERGY_FOCUS_TAG = 'energy';
const ENERGY_GROUPS = ['non_beam_energy', 'beam'];
const STRIKECRAFT_GROUP = 'strikecraft';
const PERCENT = 100;
const SHARE_TOLERANCE = 0.0001;
const MAX_CRITICAL_STRIKE_CHANCE = 100;
const SAFETY_OVERRIDES_NODE = 'safety_overrides';

export interface PlanCheckContext {
  npcPlans: NpcPlanVocabulary;
  shipThemeTags: ReadonlySet<string>;
  roleIds: ReadonlySet<string>;
  jobIds: ReadonlySet<string>;
  elitePlans: ReadonlyMap<string, ElitePlan>;
  factionsByPlan: ReadonlyMap<string, readonly string[]>;
  shipBuilds: ReadonlyMap<string, ShipBuild>;
  buildarounds: ReadonlyMap<string, Buildaround>;
  skillTypeNames: ReadonlyMap<string, string>;
}

export interface Problem {
  short: string;
  message: string;
}

export interface PlanIssue extends Problem {
  slotIndex: number | null;
}

export interface SlotShare {
  target: number;
  optional: boolean;
  rest: boolean;
}

export type ShareWords = Pick<NpcPlanVocabulary, 'restShare' | 'optionalShare'>;

function problem(short: string, message: string): Problem {
  return { short, message };
}

function shipBuildProblem(build: ShipBuild, found: Problem): Problem {
  return { short: found.short, message: `Ship Build ${build.id}: ${found.message}` };
}

function buildaroundProblem(buildaround: Buildaround, found: Problem): Problem {
  return { short: found.short, message: `Buildaround ${buildaround.id}: ${found.message}` };
}

export function parseShare(shareText: string, words: ShareWords): SlotShare | null {
  const trimmed = shareText.trim();
  if (trimmed === words.restShare) {
    return { target: 0, optional: false, rest: true };
  }
  const optional = trimmed.endsWith(words.optionalShare);
  const targetText = optional ? trimmed.slice(0, trimmed.length - words.optionalShare.length).trim() : trimmed;
  if (!NUMBER.test(targetText)) {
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

function treeFocusProblems(treeFocus: string, context: PlanCheckContext): Problem[] {
  return weightProblems('Tree focus', treeFocus, (tag) => context.shipThemeTags.has(tag) || context.npcPlans.npcTags.includes(tag), 'a theme or NPC tag');
}

function focusAndSkillProblems(treeFocus: string, officerSkills: string, context: PlanCheckContext): Problem[] {
  return [
    ...treeFocusProblems(treeFocus, context),
    ...weightProblems('Officer skill', officerSkills, (skillId) => context.npcPlans.officerSkills.includes(skillId), 'one the NPC builder manages'),
  ];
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
    ...focusAndSkillProblems(build.treeFocus, build.officerSkills, context),
  ];
}

function weaponRuleProblems(ruleText: string, properties: readonly string[]): Problem[] {
  const rule = parseWeaponRule(ruleText);
  const parts = rule && weaponPropertyParts(rule.property);
  if (!rule || !parts) {
    return [
      problem(
        'bad weapon rule',
        `Weapon rule "${ruleText}" is not property>=share or property<=share, with properties joined by + or grouped as (a|b)`,
      ),
    ];
  }
  const problems = [...new Set(parts.flat())]
    .filter((propertyId) => !isWeaponRuleProperty(propertyId, properties))
    .map((propertyId) =>
      problem('unknown weapon rule property', `Weapon rule "${ruleText}" names "${propertyId}", which is not a weapon group, range band, range threshold such as over_700, damage type or weapon axis`),
    );
  if (weaponRuleShare(rule) === null) {
    problems.push(problem('bad weapon rule share', `Weapon rule "${ruleText}" has share ${rule.shareText}, which is not from 0 to 1`));
  }
  return problems;
}

function buildaroundNodeProblems(buildaround: Buildaround, context: PlanCheckContext): Problem[] {
  const entries = buildaroundNodeEntries(buildaround);
  if (entries.length === 0) {
    return [problem('no buildaround nodes', 'Names no node type, so the game skips it')];
  }
  return entries.flatMap((entry) => {
    const node = parseBuildaroundNode(entry, context.npcPlans.hullSizes);
    if (!node) {
      return [
        problem(
          'bad buildaround node',
          `Node "${entry}" is not a node type, or node types joined by |, optionally followed in brackets by hull sizes, if eligible, integrated, optional, arc followed by up to 360 degrees, chance followed by a share from 0 to 1 or if followed by a ship fact`,
        ),
      ];
    }
    const factProblems =
      node.shipFact === null || context.npcPlans.shipFacts.includes(node.shipFact)
        ? []
        : [problem('unknown ship fact', `Node "${entry}" names ship fact "${node.shipFact}", which is neither a fact id of npc_node_tags.csv nor shield_hull, armour_hull or phase_hull`)];
    return buildaroundNodeTypeIds(node)
      .filter((typeId) => !context.skillTypeNames.has(typeId))
      .map((typeId) => problem('unknown buildaround node', `Node "${typeId}" is not a skill tree node type in skill_types.json`))
      .concat(factProblems);
  });
}

function buildaroundOfficerSkillProblems(buildaround: Buildaround, context: PlanCheckContext): Problem[] {
  return buildaroundOfficerSkillIds(buildaround)
    .filter((skillId) => !context.npcPlans.officerSkills.includes(skillId))
    .map((skillId) => problem('unknown officer skill', `Officer skill "${skillId}" is not one the NPC builder manages`));
}

function affinityProblems(affinity: string): Problem[] {
  return affinity === '' || AFFINITY_TAGS.includes(affinity)
    ? []
    : [problem('unknown affinity', `Affinity "${affinity}" is not ${joinWords(AFFINITY_TAGS, 'or')}`)];
}

function wingProblems(buildaround: Buildaround): Problem[] {
  const problems: Problem[] = [];
  let everyBayWingId: string | null = null;
  for (const entry of buildaroundWingEntries(buildaround)) {
    const wing = parseBuildaroundWing(entry);
    if (!wing || (wing.everyBay && everyBayWingId !== null)) {
      problems.push(problem('bad buildaround wing', `Wing "${entry}" is not a wing id, which one wing may follow with (every bay)`));
    } else if (wing.everyBay) {
      everyBayWingId = wing.wingId;
    }
  }
  if (everyBayWingId !== null && buildaround.wingRole !== '') {
    problems.push(problem('unused wing role', `Wing role "${buildaround.wingRole}" does nothing, as ${everyBayWingId} already fills every bay`));
  }
  return problems;
}

function wingRoleProblems(wingRole: string): Problem[] {
  return wingRole === '' || WING_ROLES.includes(wingRole)
    ? []
    : [problem('unknown wing role', `Wing role "${wingRole}" is not ${joinWords(WING_ROLES, 'or')}`)];
}

function dModProblems(dMods: string): Problem[] {
  return dMods === '' || D_MOD_COUNTS.includes(dMods)
    ? []
    : [problem('bad d-mod count', `D-mods "${dMods}" is not a whole number from 0 to ${MAX_D_MODS}`)];
}

function buildaroundTypeIds(buildaround: Buildaround, context: PlanCheckContext): string[] {
  return buildaroundNodeEntries(buildaround).flatMap((entry) => {
    const node = parseBuildaroundNode(entry, context.npcPlans.hullSizes);
    return node ? buildaroundNodeTypeIds(node) : [];
  });
}

function grantProblems(buildaround: Buildaround, context: PlanCheckContext): Problem[] {
  const problems: Problem[] = [];
  const { criticalStrikeChance, auraCount, auraShips } = buildaround;
  if (criticalStrikeChance !== '' && !(Number(criticalStrikeChance) >= 0 && Number(criticalStrikeChance) <= MAX_CRITICAL_STRIKE_CHANCE)) {
    problems.push(problem('bad base crit', `Base crit "${criticalStrikeChance}" is not a percentage from 0 to ${MAX_CRITICAL_STRIKE_CHANCE}`));
  }
  if (auraCount !== '' && !(WHOLE_NUMBER.test(auraCount) && Number(auraCount) <= MAX_AURAS)) {
    problems.push(problem('bad aura count', `Auras "${auraCount}" is not a whole number from 0 to ${MAX_AURAS}`));
  }
  if (auraShips !== '' && !(WHOLE_NUMBER.test(auraShips) && Number(auraShips) >= 1)) {
    problems.push(problem('bad aura ships', `Aura ships "${auraShips}" is not a whole number of 1 or more`));
  }
  if (Number(auraCount) > 0 && buildaroundTypeIds(buildaround, context).includes(SAFETY_OVERRIDES_NODE)) {
    problems.push(problem('auras with safety overrides', 'A ship with Safety Overrides carries no auras'));
  }
  return [...problems, ...auraWeightProblems(buildaround.auras)];
}

function auraWeightProblems(auras: string): Problem[] {
  return weightProblems('Aura', auras, () => true, '');
}

function rootProblems(root: string): Problem[] {
  return root === '' || AFFINITY_TAGS.includes(root) ? [] : [problem('unknown root', `Root "${root}" is not ${joinWords(AFFINITY_TAGS, 'or')}`)];
}

function hullSizeProblems(hulls: string, context: PlanCheckContext): Problem[] {
  return splitList(hulls)
    .filter((hullSize) => !context.npcPlans.hullSizes.includes(hullSize))
    .map((hullSize) => problem('unknown hull size', `Hull size "${hullSize}" is not ${joinWords(context.npcPlans.hullSizes, 'or')}`));
}

function personalityProblems(personality: string): Problem[] {
  return personality === '' || PERSONALITY_IDS.includes(personality)
    ? []
    : [problem('unknown personality', `Personality "${personality}" is not ${joinWords(PERSONALITY_IDS, 'or')}`)];
}

export function buildaroundIssues(buildaround: Buildaround, context: PlanCheckContext): Problem[] {
  const properties = weaponRuleProperties(context.npcPlans.ranges);
  const problems = [
    ...buildaroundNodeProblems(buildaround, context),
    ...personalityProblems(buildaround.personality),
    ...buildaroundWeaponRules(buildaround).flatMap((ruleText) => weaponRuleProblems(ruleText, properties)),
    ...weightProblems('Lean', buildaround.lean, (tag) => WEAPON_BIAS_TAGS.includes(tag), 'a weapon bias tag'),
    ...treeFocusProblems(buildaround.treeFocus, context),
    ...buildaroundOfficerSkillProblems(buildaround, context),
    ...affinityProblems(buildaround.affinity),
    ...hullSizeProblems(buildaround.hulls, context),
    ...rootProblems(buildaround.root),
    ...wingProblems(buildaround),
    ...wingRoleProblems(buildaround.wingRole),
    ...dModProblems(buildaround.dMods),
    ...grantProblems(buildaround, context),
  ];
  return problems.map((found) => buildaroundProblem(buildaround, found));
}

function factProblems(plan: BuildPlan, builds: readonly ShipBuild[], facts: BuildPlanFacts | null, factionIds: readonly string[]): Problem[] {
  const hullIds = slotHullIds(facts, plan.id, builds);
  if (!facts || !hullIds || factionIds.length === 0) {
    return [];
  }
  const problems: Problem[] = [];
  const names = factionNames(facts, factionIds);
  const knowVerb = factionIds.length === 1 ? 'knows' : 'know';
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
    if (entry.id === '' || (entry.weight !== '' && !NUMBER.test(entry.weight))) {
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
    ...focusAndSkillProblems(slot.treeFocus, slot.officerSkills, context),
    ...(builds.length > 0 ? unmountedFocusProblems(slot.treeFocus, mounted, npcPlans.groups, "the slot's Ship Builds don't mount") : []),
    ...builds.flatMap((build) => shipBuildIssues(build, context).map((found) => shipBuildProblem(build, found))),
    ...factProblems(plan, builds, facts, context.factionsByPlan.get(plan.id) ?? []),
  ];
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
    problems.push(...weaponWeightProblems(elitePlan, facts), ...auraWeightProblems(elitePlan.auras));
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
