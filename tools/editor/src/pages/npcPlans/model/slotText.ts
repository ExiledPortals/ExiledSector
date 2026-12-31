import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import { splitList } from '../../../shared/csv.ts';
import { isUnsignedNumberText } from '../../../shared/decimalText.ts';
import type { BuildPlanFacts } from './facts.ts';
import { capitalise, groupNoun, hullNeeds, hullsPhrase, humanise, joinWords, rangeName, skillName, tagNoun } from './planNames.ts';
import { parseWeights, type PlanSlot, type ShipBuild } from './plans.ts';

const PERCENT = 100;
const DEFAULT_WEIGHT = 1;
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

export function sharePercentText(fraction: number): string {
  return `${wholePercent(fraction)}%`;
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

export function byWeight(text: string): string[] {
  return parseWeights(text)
    .map((entry, order) => ({ id: entry.id, order, weight: isUnsignedNumberText(entry.weight) ? Number(entry.weight) : DEFAULT_WEIGHT }))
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

export function slotExtraDetails(slot: PlanSlot, facts: BuildPlanFacts | null): SlotDetail[] {
  const details: SlotDetail[] = [
    { label: 'Slot adds tree focus', text: weightedTagsText(slot.treeFocus) },
    { label: 'Slot adds officer skills', text: officerText(slot.officerSkills, facts) },
  ];
  return details.filter((detail) => detail.text !== '');
}
