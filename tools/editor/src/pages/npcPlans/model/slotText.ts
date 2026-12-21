import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import { splitList } from '../../../shared/csv.ts';
import type { BuildPlanFacts, SlotFacts } from './facts.ts';
import { parseShare } from './planChecks.ts';
import { capitalise, groupNoun, hullNeeds, hullsPhrase, humanise, joinWords, rangeName, skillName, tagNoun } from './planNames.ts';
import { parseWeights, type PlanSlot } from './plans.ts';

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

function weaponsPhrase(slot: PlanSlot): string {
  const complement = splitList(slot.complement).map(groupNoun);
  const main = slot.main === '' ? 'no main group' : groupNoun(slot.main);
  return complement.length === 0 ? main : `${main} with ${joinWords(complement)}`;
}

export function slotOverview(slot: PlanSlot, npcPlans: NpcPlanVocabulary): string {
  const parts = [hullsPhrase(hullNeeds(splitList(slot.hulls), npcPlans), 'many')];
  if (npcPlans.ranges.includes(slot.range)) {
    parts.push(rangeName(slot.range));
  }
  parts.push(weaponsPhrase(slot));
  return `${parts.join(', ')}.`;
}

export interface FittingHull {
  id: string;
  name: string;
}

export function fittingHulls(slotFacts: SlotFacts | null, facts: BuildPlanFacts | null): FittingHull[] {
  if (!slotFacts || !facts) {
    return [];
  }
  return slotFacts.hulls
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

function damageText(slot: PlanSlot): string {
  const jobsByGroups = new Map<string, string[]>();
  for (const { field, word } of DAMAGE_JOBS) {
    const groups = joinWords(splitList(slot[field]).map(groupNoun));
    if (groups !== '') {
      jobsByGroups.set(groups, [...(jobsByGroups.get(groups) ?? []), word]);
    }
  }
  const clauses = [...jobsByGroups].map(([groups, jobs]) => `${groups} for ${joinWords(jobs)}`);
  if (slot.finisher === '') {
    clauses.push('no armour cracking');
  }
  return `${capitalise(clauses.join('; '))}.`;
}

function treeText(slot: PlanSlot): string {
  const tags = byWeight(slot.treeFocus).map(tagNoun);
  const role = slot.role === '' ? '' : `${humanise(slot.role)} role`;
  const leans = tags.length === 0 ? '' : `leans to ${joinWords(tags)}`;
  return capitalise([role, leans].filter((part) => part !== '').join(', '));
}

function chanceText(chanceText: string, name: string): string {
  if (!NUMBER.test(chanceText) || Number(chanceText) <= 0) {
    return '';
  }
  return Number(chanceText) >= 1 ? `always ${name}` : `${name} ${wholePercent(Number(chanceText))}%`;
}

export function slotDetails(slot: PlanSlot, facts: BuildPlanFacts | null): SlotDetail[] {
  const skills = byWeight(slot.officerSkills).map((skillId) => skillName(facts, skillId));
  const extras = [chanceText(slot.safetyOverrides, 'Safety Overrides'), chanceText(slot.convertedHangar, 'Converted Hangar')].filter((text) => text !== '');
  const details: SlotDetail[] = [
    { label: 'Damage', text: damageText(slot) },
    { label: 'Tree', text: treeText(slot) },
    { label: 'Officer', text: skills.join(', ') },
    { label: 'Extras', text: capitalise(extras.join(', ')) },
  ];
  return details.filter((detail) => detail.text !== '');
}
