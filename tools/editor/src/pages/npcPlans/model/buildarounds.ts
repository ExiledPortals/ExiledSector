import { splitList } from '../../../shared/csv.ts';
import type { Buildaround } from './plans.ts';
import { humanise } from './planNames.ts';

const WEAPON_RULE_GROUPS = ['ballistic', 'energy', 'non_beam_energy', 'beam', 'missile', 'non_beam'];
const WEAPON_RULE_DAMAGE_TYPES = ['kinetic', 'high_explosive', 'fragmentation', 'energy_damage', 'emp'];
const WEAPON_RULE_GUIDANCE = ['torpedo', 'guided', 'good_tracking'];
const WEAPON_RULE_SCORES = ['shield_spike', 'burst', 'sustain', 'shield_pressure', 'armour_cracking', 'disable', 'point_defense', 'range', 'strike'];
const WEAPON_PROPERTY_NAMES: Record<string, string> = {
  non_beam: 'non-beam',
  non_beam_energy: 'non-beam energy',
  close: 'close range',
  mid: 'mid range',
  long: 'long range',
  emp: 'EMP',
};
const WEAPON_RULE = /^([^<>=]*)(>=|<=)(.*)$/;
const RANGE_OVER = /^over_([1-9][0-9]*)$/;
const NUMBER = /^[0-9]*\.?[0-9]+$/;
const ALL_OF = '+';
const ONE_OF = '|';
const GROUP_OPEN = '(';
const GROUP_CLOSE = ')';
const CONDITION_SEPARATOR = ',';
const IF_ELIGIBLE = 'if eligible';
const INTEGRATED = 'integrated';
const OPTIONAL = 'optional';
const WING_ENTRY = /^([^\s()]+)\s*(\(\s*every bay\s*\))?$/;
const ARC_PREFIX = 'arc ';
const CHANCE_PREFIX = 'chance ';
const IF_PREFIX = 'if ';
const FACT_ID = /^[a-z][a-z0-9_]*$/;
const ARC_DEGREES = /^[0-9]+$/;
const FULL_CIRCLE = 360;
const PERCENT = 100;
export const PERSONALITY_IDS = ['aggressive', 'cautious', 'reckless', 'steady', 'timid'];
export const AFFINITY_TAGS = ['high_tech', 'midline', 'low_tech'];
export const WING_ROLES = ['assault', 'bomber', 'fighter', 'interceptor', 'support'];
export const MAX_D_MODS = 5;
export const D_MOD_COUNTS = Array.from({ length: MAX_D_MODS + 1 }, (_, count) => String(count));

export interface WeaponRule {
  property: string;
  comparison: '>=' | '<=';
  shareText: string;
}

export interface BuildaroundNode {
  typeId: string;
  alternativeTypeIds: string[];
  hullSizes: string[];
  ifEligible: boolean;
  integrated: boolean;
  arcTarget: number | null;
  chance: number | null;
  optional: boolean;
  shipFact: string | null;
}

export function parseWeaponRule(text: string): WeaponRule | null {
  const match = WEAPON_RULE.exec(text.trim());
  if (!match) {
    return null;
  }
  return { property: match[1].trim(), comparison: match[2] === '>=' ? '>=' : '<=', shareText: match[3].trim() };
}

export function weaponRuleShare(rule: WeaponRule): number | null {
  if (!NUMBER.test(rule.shareText)) {
    return null;
  }
  const share = Number(rule.shareText);
  return share <= 1 ? share : null;
}

export function weaponRuleProperties(ranges: readonly string[]): string[] {
  return [...WEAPON_RULE_GROUPS, ...ranges, ...WEAPON_RULE_DAMAGE_TYPES, ...WEAPON_RULE_GUIDANCE, ...WEAPON_RULE_SCORES];
}

export function isWeaponRuleProperty(propertyId: string, properties: readonly string[]): boolean {
  return properties.includes(propertyId) || RANGE_OVER.test(propertyId);
}

export function weaponPropertyParts(property: string): string[][] | null {
  const compact = property.replace(/ /g, '');
  if (compact === '') {
    return null;
  }
  const parts = compact
    .split(ALL_OF)
    .map((part) => (part.length > 1 && part.startsWith(GROUP_OPEN) && part.endsWith(GROUP_CLOSE) ? part.slice(1, -1).split(ONE_OF) : [part]));
  return parts.some((alternatives) => alternatives.includes('')) ? null : parts;
}

function weaponPropertyName(propertyId: string): string {
  const rangeOver = RANGE_OVER.exec(propertyId);
  if (rangeOver) {
    return `range over ${rangeOver[1]}`;
  }
  return WEAPON_PROPERTY_NAMES[propertyId] ?? humanise(propertyId).toLowerCase();
}

interface ReadableRule {
  expression: string;
  comparison: WeaponRule['comparison'];
  share: number;
}

function readableRule(ruleText: string): ReadableRule | null {
  const rule = parseWeaponRule(ruleText);
  const parts = rule && weaponPropertyParts(rule.property);
  const share = rule && weaponRuleShare(rule);
  if (!rule || !parts || share === null) {
    return null;
  }
  const expression = parts
    .map((alternatives) => (alternatives.length > 1 ? `(${alternatives.map(weaponPropertyName).join(' or ')})` : weaponPropertyName(alternatives[0])))
    .join(' + ');
  return { expression, comparison: rule.comparison, share };
}

function percent(share: number): string {
  return `${Math.round(share * PERCENT)}%`;
}

export function weaponRuleText(ruleText: string): string {
  const rule = readableRule(ruleText);
  return rule ? `${rule.expression} ${rule.comparison === '>=' ? 'at least' : 'at most'} ${percent(rule.share)}` : ruleText;
}

export function weaponRuleCheckText(ruleText: string, shipShare: number): string {
  const rule = readableRule(ruleText);
  return rule ? `${rule.expression} ${percent(shipShare)} ${rule.comparison === '>=' ? '≥' : '≤'} ${percent(rule.share)}` : `${ruleText} (${percent(shipShare)})`;
}

export interface BuildaroundWing {
  wingId: string;
  everyBay: boolean;
}

function nodeWithTypeIds(typeIdText: string): BuildaroundNode | null {
  const typeIds = [...new Set(typeIdText.split(ONE_OF).map((typeId) => typeId.trim()))];
  if (typeIds.includes('')) {
    return null;
  }
  return {
    typeId: typeIds[0],
    alternativeTypeIds: typeIds.slice(1),
    hullSizes: [],
    ifEligible: false,
    integrated: false,
    arcTarget: null,
    chance: null,
    optional: false,
    shipFact: null,
  };
}

export function buildaroundNodeTypeIds(node: BuildaroundNode): string[] {
  return [node.typeId, ...node.alternativeTypeIds];
}

export function parseBuildaroundNode(entry: string, hullSizes: readonly string[]): BuildaroundNode | null {
  const trimmed = entry.trim();
  const openIndex = trimmed.indexOf(GROUP_OPEN);
  if (openIndex < 0) {
    return nodeWithTypeIds(trimmed);
  }
  if (!trimmed.endsWith(GROUP_CLOSE)) {
    return null;
  }
  const node = nodeWithTypeIds(trimmed.slice(0, openIndex));
  if (!node) {
    return null;
  }
  for (const condition of trimmed.slice(openIndex + 1, trimmed.lastIndexOf(GROUP_CLOSE)).split(CONDITION_SEPARATOR)) {
    const conditionId = condition.trim().replace(/\s+/g, ' ').toLowerCase();
    if (conditionId === IF_ELIGIBLE) {
      node.ifEligible = true;
    } else if (conditionId === INTEGRATED) {
      node.integrated = true;
    } else if (conditionId === OPTIONAL) {
      node.optional = true;
    } else if (conditionId.startsWith(IF_PREFIX)) {
      node.shipFact = conditionId.slice(IF_PREFIX.length).trim();
      if (!FACT_ID.test(node.shipFact)) {
        return null;
      }
    } else if (conditionId.startsWith(CHANCE_PREFIX)) {
      node.chance = chanceOf(conditionId.slice(CHANCE_PREFIX.length));
      if (node.chance === null) {
        return null;
      }
    } else if (conditionId.startsWith(ARC_PREFIX)) {
      node.arcTarget = arcTargetOf(conditionId.slice(ARC_PREFIX.length));
      if (node.arcTarget === null) {
        return null;
      }
    } else if (hullSizes.includes(conditionId)) {
      node.hullSizes = node.hullSizes.includes(conditionId) ? node.hullSizes : [...node.hullSizes, conditionId];
    } else {
      return null;
    }
  }
  return node;
}

function chanceOf(chanceText: string): number | null {
  const trimmed = chanceText.trim();
  const chance = NUMBER.test(trimmed) ? Number(trimmed) : 0;
  return chance > 0 && chance <= 1 ? chance : null;
}

function arcTargetOf(degreesText: string): number | null {
  const trimmed = degreesText.trim();
  const degrees = ARC_DEGREES.test(trimmed) ? Number(trimmed) : 0;
  return degrees > 0 && degrees <= FULL_CIRCLE ? degrees : null;
}

export function buildaroundNodeEntries(buildaround: Buildaround): string[] {
  return splitList(buildaround.nodes);
}

export function buildaroundWeaponRules(buildaround: Buildaround): string[] {
  return splitList(buildaround.weapons);
}

export function buildaroundWingEntries(buildaround: Buildaround): string[] {
  return splitList(buildaround.wings);
}

export function parseBuildaroundWing(entry: string): BuildaroundWing | null {
  const match = WING_ENTRY.exec(entry.trim());
  return match ? { wingId: match[1], everyBay: match[2] !== undefined } : null;
}

export function buildaroundOfficerSkillIds(buildaround: Buildaround): string[] {
  return splitList(buildaround.officerSkills);
}

export function nodeTypeName(skillTypeNames: ReadonlyMap<string, string>, typeId: string): string {
  return skillTypeNames.get(typeId) ?? typeId;
}

export function buildaroundNodeName(skillTypeNames: ReadonlyMap<string, string>, node: BuildaroundNode): string {
  return buildaroundNodeTypeIds(node)
    .map((typeId) => nodeTypeName(skillTypeNames, typeId))
    .join(' or ');
}

export function buildaroundNodeConditions(node: BuildaroundNode): string[] {
  return [
    ...node.hullSizes,
    ...(node.ifEligible ? [IF_ELIGIBLE] : []),
    ...(node.integrated ? [INTEGRATED] : []),
    ...(node.arcTarget === null ? [] : [`shield arc to ${node.arcTarget}°`]),
    ...(node.chance === null ? [] : [`${percent(node.chance)} of ships`]),
    ...(node.optional ? ['once the others are held'] : []),
    ...(node.shipFact === null ? [] : [`if ${humanise(node.shipFact).toLowerCase()}`]),
  ];
}

export function buildaroundName(buildaroundId: string): string {
  return humanise(buildaroundId);
}
