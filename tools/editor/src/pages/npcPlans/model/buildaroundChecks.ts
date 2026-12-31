import { isWholeNumberText } from '../../../shared/decimalText.ts';
import { splitList } from '../../../shared/csv.ts';
import {
  buildaroundNodeEntries,
  buildaroundNodeTypeIds,
  buildaroundOfficerSkillIds,
  buildaroundWeaponRules,
  buildaroundWingEntries,
  isWeaponRuleProperty,
  parseBuildaroundNode,
  parseBuildaroundWing,
  parseWeaponRule,
  weaponPropertyParts,
  weaponRuleShare,
} from './buildarounds.ts';
import { auraWeightProblems, problem, treeFocusProblems, weaponBiasProblems, type PlanCheckContext, type Problem } from './checkProblems.ts';
import { joinWords } from './planNames.ts';
import { parseWeights, type Buildaround } from './plans.ts';

const MAX_CRITICAL_STRIKE_CHANCE = 100;
const SAFETY_OVERRIDES_NODE = 'safety_overrides';
const NODE_FORMAT =
  'a node type, or node types joined by |, optionally followed in one pair of brackets by hull sizes, if eligible, integrated, optional, arc followed by up to 360 degrees, chance followed by a share from 0 to 1 or if followed by a ship fact, with at most one ship fact, one of shield_hull, armour_hull and phase_hull, and no arc beside optional';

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
      problem(
        'unknown weapon rule property',
        `Weapon rule "${ruleText}" names "${propertyId}", which is not a weapon group, range band, range threshold such as over_700, damage type, missile guidance or weapon axis`,
      ),
    );
  if (weaponRuleShare(rule) === null) {
    problems.push(problem('bad weapon rule share', `Weapon rule "${ruleText}" has share ${rule.shareText}, which is not from 0 to 1`));
  }
  return problems;
}

function nodeEntryProblems(entry: string, context: PlanCheckContext): Problem[] {
  const node = parseBuildaroundNode(entry, context.npcPlans.hullSizes);
  if (!node) {
    return [problem('bad buildaround node', `Node "${entry}" is not ${NODE_FORMAT}`)];
  }
  const problems = buildaroundNodeTypeIds(node)
    .filter((typeId) => !context.skillTypeNames.has(typeId))
    .map((typeId) => problem('unknown buildaround node', `Node "${typeId}" is not a skill tree node type in skill_types.json`));
  if (node.shipFact !== null && !context.npcPlans.shipFacts.includes(node.shipFact)) {
    problems.push(
      problem(
        'unknown ship fact',
        `Node "${entry}" names ship fact "${node.shipFact}", which is neither a fact id of npc_node_tags.csv nor shield_hull, armour_hull or phase_hull`,
      ),
    );
  }
  return problems;
}

function repeatedNodeProblems(entries: readonly string[], hullSizes: readonly string[]): Problem[] {
  const listed = new Set<string>();
  return entries.flatMap((entry) => {
    const node = parseBuildaroundNode(entry, hullSizes);
    if (!node) {
      return [];
    }
    const typeIds = buildaroundNodeTypeIds(node).join('|');
    if (listed.has(typeIds)) {
      return [problem('repeated buildaround node', `Node "${entry}" lists ${typeIds} a second time, and the game keeps only the first`)];
    }
    listed.add(typeIds);
    return [];
  });
}

function buildaroundNodeProblems(buildaround: Buildaround, context: PlanCheckContext): Problem[] {
  const entries = buildaroundNodeEntries(buildaround);
  if (entries.length === 0) {
    return [problem('no buildaround nodes', 'Names no node type, so the game skips it')];
  }
  return [...entries.flatMap((entry) => nodeEntryProblems(entry, context)), ...repeatedNodeProblems(entries, context.npcPlans.hullSizes)];
}

function buildaroundOfficerSkillProblems(buildaround: Buildaround, context: PlanCheckContext): Problem[] {
  return buildaroundOfficerSkillIds(buildaround)
    .filter((skillId) => !context.npcPlans.officerSkills.includes(skillId))
    .map((skillId) => problem('unknown officer skill', `Officer skill "${skillId}" is not one the NPC builder manages`));
}

function unlistedProblems(label: string, value: string, allowed: readonly string[]): Problem[] {
  return value === '' || allowed.includes(value)
    ? []
    : [problem(`unknown ${label.toLowerCase()}`, `${label} "${value}" is not ${joinWords(allowed, 'or')}`)];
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

function isWholeNumberUpTo(text: string, highest: number): boolean {
  return isWholeNumberText(text) && Number(text) <= highest;
}

function dModProblems(dMods: string, maxDMods: number): Problem[] {
  return dMods === '' || isWholeNumberUpTo(dMods, maxDMods) ? [] : [problem('bad d-mod count', `D-mods "${dMods}" is not a whole number from 0 to ${maxDMods}`)];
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
  const { maxAuras } = context.npcPlans;
  if (criticalStrikeChance !== '' && !(Number(criticalStrikeChance) >= 0 && Number(criticalStrikeChance) <= MAX_CRITICAL_STRIKE_CHANCE)) {
    problems.push(problem('bad base crit', `Base crit "${criticalStrikeChance}" is not a percentage from 0 to ${MAX_CRITICAL_STRIKE_CHANCE}`));
  }
  if (auraCount !== '' && !isWholeNumberUpTo(auraCount, maxAuras)) {
    problems.push(problem('bad aura count', `Auras "${auraCount}" is not a whole number from 0 to ${maxAuras}`));
  }
  if (auraShips !== '' && !(isWholeNumberText(auraShips) && Number(auraShips) >= 1)) {
    problems.push(problem('bad aura ships', `Aura ships "${auraShips}" is not a whole number of 1 or more`));
  }
  if (Number(auraCount) > 0 && buildaroundTypeIds(buildaround, context).includes(SAFETY_OVERRIDES_NODE)) {
    problems.push(problem('auras with safety overrides', 'A ship with Safety Overrides carries no auras'));
  }
  return [...problems, ...auraWeightProblems(parseWeights(buildaround.auras), context)];
}

export function buildaroundIssues(buildaround: Buildaround, context: PlanCheckContext): Problem[] {
  const { npcPlans } = context;
  const problems = [
    ...buildaroundNodeProblems(buildaround, context),
    ...unlistedProblems('Personality', buildaround.personality, npcPlans.personalities),
    ...buildaroundWeaponRules(buildaround).flatMap((ruleText) => weaponRuleProblems(ruleText, npcPlans.weaponRuleProperties)),
    ...weaponBiasProblems('Lean', parseWeights(buildaround.lean), context),
    ...treeFocusProblems(parseWeights(buildaround.treeFocus), context),
    ...buildaroundOfficerSkillProblems(buildaround, context),
    ...unlistedProblems('Affinity', buildaround.affinity, npcPlans.techTags),
    ...splitList(buildaround.hulls).flatMap((hullSize) => unlistedProblems('Hull size', hullSize, npcPlans.hullSizes)),
    ...unlistedProblems('Root', buildaround.root, npcPlans.techTags),
    ...wingProblems(buildaround),
    ...unlistedProblems('Wing role', buildaround.wingRole, npcPlans.wingRoles),
    ...dModProblems(buildaround.dMods, npcPlans.maxDMods),
    ...grantProblems(buildaround, context),
  ];
  return problems.map((found) => problem(found.short, `Buildaround ${buildaround.id}: ${found.message}`));
}
