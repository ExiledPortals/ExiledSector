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

function weaponsPhrase(slot: PlanSlot, joiner: string): string {
  const complement = splitList(slot.complement).map(groupNoun);
  const main = slot.main === '' ? 'no main group' : groupNoun(slot.main);
  return complement.length === 0 ? main : `${main}${joiner}${joinWords(complement)}`;
}

function rangeKnown(slot: PlanSlot, npcPlans: NpcPlanVocabulary): boolean {
  return npcPlans.ranges.includes(slot.range);
}

export function slotOverview(slot: PlanSlot, npcPlans: NpcPlanVocabulary): string {
  const parts = [hullsPhrase(hullNeeds(splitList(slot.hulls), npcPlans), 'many')];
  if (rangeKnown(slot, npcPlans)) {
    parts.push(rangeName(slot.range));
  }
  parts.push(weaponsPhrase(slot, ' with '));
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

function groupList(text: string): string {
  return joinWords(splitList(text).map(groupNoun));
}

function damageSentence(slot: PlanSlot): string {
  const clauses: string[] = [];
  if (slot.pressure !== '') {
    clauses.push(`${groupList(slot.pressure)} build flux pressure`);
  }
  if (slot.spike !== '') {
    clauses.push(`${groupList(slot.spike)} give it spike`);
  }
  clauses.push(slot.finisher === '' ? 'nothing cracks armour' : `${groupList(slot.finisher)} crack armour`);
  const joined = clauses.length === 1 ? clauses[0] : `${clauses.slice(0, -1).join(', ')}, and ${clauses[clauses.length - 1]}`;
  return clauses.length === 1 && slot.finisher === '' ? `${capitalise(joined)}.` : `Its ${joined}.`;
}

function treeSentence(slot: PlanSlot): string {
  const tags = byWeight(slot.treeFocus).map(tagNoun);
  const role = slot.role === '' ? '' : `takes the ${humanise(slot.role).toLowerCase()} role`;
  const leans = tags.length === 0 ? '' : `leans to ${joinWords(tags)}`;
  const clauses = [role, leans].filter((clause) => clause !== '');
  return clauses.length === 0 ? '' : `Its tree ${clauses.join(' and ')}.`;
}

function officerSentence(slot: PlanSlot, facts: BuildPlanFacts | null): string {
  const skills = byWeight(slot.officerSkills).map((skillId) => skillName(facts, skillId));
  return skills.length === 0 ? '' : `Its officer takes ${joinWords(skills)}.`;
}

function chanceSentence(chanceText: string, action: string): string {
  if (!NUMBER.test(chanceText) || Number(chanceText) <= 0) {
    return '';
  }
  return Number(chanceText) >= 1 ? `It always ${action}.` : `It ${action} ${wholePercent(Number(chanceText))}% of the time.`;
}

export function slotSummary(slot: PlanSlot, npcPlans: NpcPlanVocabulary, facts: BuildPlanFacts | null): string {
  const ship = capitalise(hullsPhrase(hullNeeds(splitList(slot.hulls), npcPlans), 'one'));
  const range = rangeKnown(slot, npcPlans) ? ` at ${rangeName(slot.range)}` : '';
  const sentences = [
    `${ship} that fights${range} with ${weaponsPhrase(slot, ', plus ')}.`,
    damageSentence(slot),
    treeSentence(slot),
    officerSentence(slot, facts),
    chanceSentence(slot.safetyOverrides, 'runs Safety Overrides'),
    chanceSentence(slot.convertedHangar, 'takes a Converted Hangar'),
  ];
  return sentences.filter((sentence) => sentence !== '').join(' ');
}
