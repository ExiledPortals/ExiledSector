import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import type { BuildPlanFacts } from './facts.ts';
import type { PlanSlot } from './plans.ts';

const ID_SEPARATOR = '_';
const ACRONYMS: Record<string, string> = { pd: 'PD', so: 'SO', he: 'HE', hil: 'HIL', emp: 'EMP', dmod: 'D-mod' };
const GROUP_NAMES: Record<string, string> = {
  ballistic: 'Ballistic',
  non_beam_energy: 'Energy (non-beam)',
  beam: 'Beam',
  missile: 'Missile',
  strikecraft: 'Strikecraft',
};
const GROUP_NOUNS: Record<string, string> = {
  ballistic: 'ballistics',
  non_beam_energy: 'non-beam energy weapons',
  energy: 'energy weapons',
  beam: 'beams',
  missile: 'missiles',
  strikecraft: 'strikecraft',
};
const HULL_SIZE_NAMES: Record<string, { one: string; many: string }> = {
  frigate: { one: 'frigate', many: 'frigates' },
  destroyer: { one: 'destroyer', many: 'destroyers' },
  cruiser: { one: 'cruiser', many: 'cruisers' },
  capital: { one: 'capital', many: 'capitals' },
};
const GAME_HULL_SIZES: Record<string, string> = { FRIGATE: 'frigate', DESTROYER: 'destroyer', CRUISER: 'cruiser', CAPITAL_SHIP: 'capital' };
const HULL_FACT_LABELS: Record<string, string> = {
  bays: 'Fighter bays',
  shield: 'Shield',
  phase: 'Phase cloak',
  ballistic_slots: 'Ballistic slots',
  energy_slots: 'Energy slots',
  missile_slots: 'Missile slots',
};
const HULL_FACT_PHRASES: Record<string, string> = {
  bays: 'fighter bays',
  shield: 'a shield',
  phase: 'a phase cloak',
  ballistic_slots: 'ballistic slots',
  energy_slots: 'energy slots',
  missile_slots: 'missile slots',
};
const RANGE_NAMES: Record<string, string> = { close: 'close range', mid: 'mid range', long: 'long range' };
const ANY_HULL = 'any hull';
const ANY_FACTION_NAME = 'any faction';

export function capitalise(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}

function idWords(id: string): string[] {
  return id.split(ID_SEPARATOR).filter((word) => word !== '');
}

export function humanise(id: string): string {
  const words = idWords(id).map((word) => ACRONYMS[word] ?? word.toLowerCase());
  return capitalise(words.join(' '));
}

export function titleCase(id: string): string {
  return idWords(id)
    .map((word) => ACRONYMS[word] ?? capitalise(word.toLowerCase()))
    .join(' ');
}

export function joinWords(words: readonly string[], conjunction = 'and'): string {
  if (words.length <= 1) {
    return words.join('');
  }
  return `${words.slice(0, -1).join(', ')} ${conjunction} ${words[words.length - 1]}`;
}

export function groupName(group: string): string {
  return GROUP_NAMES[group] ?? humanise(group);
}

export function groupNoun(group: string): string {
  return GROUP_NOUNS[group] ?? humanise(group).toLowerCase();
}

export function rangeName(range: string): string {
  return RANGE_NAMES[range] ?? `${humanise(range).toLowerCase()} range`;
}

export function gameHullSizeName(gameSize: string): string {
  return GAME_HULL_SIZES[gameSize] ?? gameSize.toLowerCase();
}

export function tagName(tag: string): string {
  return humanise(tag);
}

export function tagNoun(tag: string): string {
  return GROUP_NOUNS[tag] ?? tagName(tag).toLowerCase();
}

function negatedFact(token: string, npcPlans: NpcPlanVocabulary): string | null {
  return token.startsWith(npcPlans.notFactPrefix) ? token.slice(npcPlans.notFactPrefix.length) : null;
}

export function hullTokenName(token: string, npcPlans: NpcPlanVocabulary): string {
  const size = HULL_SIZE_NAMES[token];
  if (size) {
    return capitalise(size.one);
  }
  const ruledOut = negatedFact(token, npcPlans);
  const fact = ruledOut ?? token;
  const label = HULL_FACT_LABELS[fact] ?? humanise(fact);
  return ruledOut === null ? label : `No ${label.toLowerCase()}`;
}

export interface HullNeeds {
  sizes: string[];
  facts: string[];
  ruledOutFacts: string[];
}

export function hullNeeds(tokens: readonly string[], npcPlans: NpcPlanVocabulary): HullNeeds {
  const needs: HullNeeds = { sizes: [], facts: [], ruledOutFacts: [] };
  for (const token of tokens) {
    const ruledOut = negatedFact(token, npcPlans);
    if (HULL_SIZE_NAMES[token]) {
      needs.sizes.push(token);
    } else if (ruledOut !== null) {
      needs.ruledOutFacts.push(ruledOut);
    } else {
      needs.facts.push(token);
    }
  }
  return needs;
}

function factPhrase(fact: string): string {
  return HULL_FACT_PHRASES[fact] ?? humanise(fact).toLowerCase();
}

function ruledOutPhrase(fact: string): string {
  return `no ${factPhrase(fact).replace(/^a /, '')}`;
}

export function hullsPhrase(needs: HullNeeds, count: 'one' | 'many'): string {
  const sizeNames = needs.sizes.map((size) => HULL_SIZE_NAMES[size][count]);
  const ships = sizeNames.length === 0 ? ANY_HULL : `${count === 'one' ? 'a ' : ''}${joinWords(sizeNames, count === 'one' ? 'or' : 'and')}`;
  const factPhrases = [...needs.facts.map(factPhrase), ...needs.ruledOutFacts.map(ruledOutPhrase)];
  return factPhrases.length === 0 ? ships : `${ships} with ${joinWords(factPhrases)}`;
}

export function factionName(facts: BuildPlanFacts | null, factionId: string): string {
  const gameName = facts?.factionNames[factionId];
  return gameName ? capitalise(gameName) : titleCase(factionId);
}

export function factionNames(facts: BuildPlanFacts | null, factionIds: readonly string[]): string[] {
  return factionIds.map((factionId) => factionName(facts, factionId));
}

export function planFactionsText(facts: BuildPlanFacts | null, factionIds: readonly string[], anyFaction: boolean): string {
  const names = factionNames(facts, factionIds);
  if (anyFaction) {
    names.push(ANY_FACTION_NAME);
  }
  return names.length > 0 ? names.join(', ') : 'No faction';
}

export function skillName(facts: BuildPlanFacts | null, skillId: string): string {
  return facts?.skillNames[skillId] ?? titleCase(skillId);
}

export function planName(planId: string, npcPlans: NpcPlanVocabulary): string {
  if (planId === '') {
    return 'Unnamed plan';
  }
  return npcPlans.elitePlanNames[planId] ?? humanise(planId);
}

export function weaponName(facts: BuildPlanFacts | null, weaponId: string): string {
  return facts?.weapons[weaponId]?.name ?? weaponId;
}

export function slotName(slot: PlanSlot, slotIndex: number): string {
  return slot.slot === '' ? `Slot ${slotIndex + 1}` : humanise(slot.slot);
}
