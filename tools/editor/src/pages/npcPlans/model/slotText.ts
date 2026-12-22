import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import { splitList } from '../../../shared/csv.ts';
import { buildaroundNodeEntries, buildaroundNodeText, buildaroundWeaponRules, buildaroundWingIds, parseBuildaroundNode, weaponRuleText } from './buildarounds.ts';
import type { BuildPlanFacts } from './facts.ts';
import { parseShare } from './planChecks.ts';
import { capitalise, groupNoun, hullNeeds, hullsPhrase, humanise, joinWords, rangeName, skillName, tagNoun } from './planNames.ts';
import { parseWeights, type Buildaround, type PlanSlot, type ShipBuild } from './plans.ts';

const PERCENT = 100;
const NUMBER = /^[0-9]*\.?[0-9]+$/;
const DEFAULT_WEIGHT = 1;
const LISTED_HULLS = 3;
const DAMAGE_JOBS = [
  { field: 'pressure', word: 'pressure' },
  { field: 'spike', word: 'spike' },
  { field: 'finisher', word: 'armour cracking' },
] as const;

export interface SlotDetail {
  label: string;
  text: string;
}

function wholePercent(fraction: number): number {
  return Math.round(fraction * PERCENT);
}

export function shareRangeText(min: number, max: number): string {
  return wholePercent(min) === wholePercent(max) ? `${wholePercent(min)}%` : `${wholePercent(min)}-${wholePercent(max)}%`;
}

export function shareText(shareText: string, restShare: string): string {
  const share = parseShare(shareText, restShare);
  if (!share) {
    return shareText === '' ? 'no share' : `share "${shareText}"`;
  }
  return share.rest ? 'the rest' : shareRangeText(share.min, share.max);
}

function weaponsPhrase(build: ShipBuild): string {
  const complement = splitList(build.complement).map(groupNoun);
  const main = build.main === '' ? 'no main group' : groupNoun(build.main);
  return complement.length === 0 ? main : `${main} with ${joinWords(complement)}`;
}

export function buildOverview(build: ShipBuild, npcPlans: NpcPlanVocabulary): string {
  const parts = [hullsPhrase(hullNeeds(splitList(build.hulls), npcPlans), 'many')];
  if (npcPlans.ranges.includes(build.range)) {
    parts.push(rangeName(build.range));
  }
  parts.push(weaponsPhrase(build));
  return parts.join(', ');
}

export function slotOverview(builds: readonly ShipBuild[], npcPlans: NpcPlanVocabulary): string {
  return builds.length === 0 ? 'No Ship Build.' : `${builds.map((build) => buildOverview(build, npcPlans)).join('; or ')}.`;
}

export function slotMainGroup(builds: readonly ShipBuild[]): string {
  return builds[0]?.main ?? '';
}

export interface FittingHull {
  id: string;
  name: string;
}

export function fittingHulls(hullIds: readonly string[] | null, facts: BuildPlanFacts | null): FittingHull[] {
  if (!hullIds || !facts) {
    return [];
  }
  return hullIds
    .map((hullId) => ({ id: hullId, name: facts.hulls[hullId]?.name ?? hullId }))
    .sort((first, second) => first.name.localeCompare(second.name));
}

export function fitsText(hulls: readonly FittingHull[]): string {
  if (hulls.length === 0) {
    return '';
  }
  const listed = hulls.slice(0, LISTED_HULLS).map((hull) => hull.name);
  const more = hulls.length - listed.length;
  return `Fits ${listed.join(', ')}${more > 0 ? ` +${more}` : ''}`;
}

function byWeight(text: string): string[] {
  return parseWeights(text)
    .map((entry, order) => ({ id: entry.id, order, weight: NUMBER.test(entry.weight) ? Number(entry.weight) : DEFAULT_WEIGHT }))
    .filter((entry) => entry.id !== '' && entry.weight > 0)
    .sort((first, second) => second.weight - first.weight || first.order - second.order)
    .map((entry) => entry.id);
}

function damageText(build: ShipBuild): string {
  const jobsByGroups = new Map<string, string[]>();
  for (const { field, word } of DAMAGE_JOBS) {
    const groups = joinWords(splitList(build[field]).map(groupNoun));
    if (groups !== '') {
      jobsByGroups.set(groups, [...(jobsByGroups.get(groups) ?? []), word]);
    }
  }
  const clauses = [...jobsByGroups].map(([groups, jobs]) => `${groups} for ${joinWords(jobs)}`);
  if (build.finisher === '') {
    clauses.push('no armour cracking');
  }
  return `${capitalise(clauses.join('; '))}.`;
}

function treeText(build: ShipBuild): string {
  const tags = byWeight(build.treeFocus).map(tagNoun);
  const role = build.role === '' ? '' : `${humanise(build.role)} role`;
  const job = build.job === '' ? '' : `${humanise(build.job).toLowerCase()} job`;
  const leans = tags.length === 0 ? '' : `leans to ${joinWords(tags)}`;
  return capitalise([role, job, leans].filter((part) => part !== '').join(', '));
}

function officerText(officerSkills: string, facts: BuildPlanFacts | null): string {
  return byWeight(officerSkills)
    .map((skillId) => skillName(facts, skillId))
    .join(', ');
}

export function shipBuildDetails(build: ShipBuild, facts: BuildPlanFacts | null): SlotDetail[] {
  const details: SlotDetail[] = [
    { label: 'Damage', text: damageText(build) },
    { label: 'Tree', text: treeText(build) },
    { label: 'Officer', text: officerText(build.officerSkills, facts) },
  ];
  return details.filter((detail) => detail.text !== '');
}

function weightedTagsText(text: string): string {
  return capitalise(joinWords(byWeight(text).map(tagNoun)));
}

function buildaroundNodesText(buildaround: Buildaround, skillTypeNames: ReadonlyMap<string, string>, hullSizes: readonly string[]): string {
  return buildaroundNodeEntries(buildaround)
    .map((entry) => {
      const node = parseBuildaroundNode(entry, hullSizes);
      return node ? buildaroundNodeText(skillTypeNames, node) : entry;
    })
    .join(', ');
}

export function buildaroundDetails(
  buildaround: Buildaround,
  skillTypeNames: ReadonlyMap<string, string>,
  hullSizes: readonly string[],
  facts: BuildPlanFacts | null,
): SlotDetail[] {
  const details: SlotDetail[] = [
    { label: 'Required nodes', text: buildaroundNodesText(buildaround, skillTypeNames, hullSizes) },
    { label: 'Wings', text: buildaroundWingIds(buildaround).map((wingId) => facts?.wings[wingId]?.name ?? humanise(wingId)).join(', ') },
    { label: 'Personality', text: capitalise(buildaround.personality) },
    { label: 'Weapon rules', text: buildaroundWeaponRules(buildaround).map(weaponRuleText).join('; ') },
    { label: 'Weapon lean', text: weightedTagsText(buildaround.lean) },
    { label: 'Tree focus', text: weightedTagsText(buildaround.treeFocus) },
  ];
  return details.filter((detail) => detail.text !== '');
}

export function slotExtraDetails(slot: PlanSlot, facts: BuildPlanFacts | null): SlotDetail[] {
  const details: SlotDetail[] = [
    { label: 'Slot adds tree focus', text: weightedTagsText(slot.treeFocus) },
    { label: 'Slot adds officer skills', text: officerText(slot.officerSkills, facts) },
  ];
  return details.filter((detail) => detail.text !== '');
}
