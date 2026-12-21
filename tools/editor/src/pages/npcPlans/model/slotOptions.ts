import type { NpcPlanVocabulary } from '../../../api/vocabulary.ts';
import type { BuildPlanFacts } from './facts.ts';
import { capitalise, groupName, hullTokenName, humanise, rangeName, skillName, tagName } from './planNames.ts';
import type { BuildChoice } from './rolesAndJobs.ts';

export interface NamedOption {
  value: string;
  label: string;
  description?: string;
}

export interface SlotOptions {
  npcPlans: NpcPlanVocabulary;
  groups: NamedOption[];
  ranges: NamedOption[];
  hulls: NamedOption[];
  roles: NamedOption[];
  jobs: NamedOption[];
  treeFocusTags: NamedOption[];
  officerSkills: NamedOption[];
}

interface SlotOptionSources {
  npcPlans: NpcPlanVocabulary;
  roles: readonly BuildChoice[];
  jobs: readonly BuildChoice[];
  shipThemeTags: readonly string[];
  facts: BuildPlanFacts | null;
}

function choiceOptions(choices: readonly BuildChoice[]): NamedOption[] {
  return choices.map((choice) => ({ value: choice.id, label: humanise(choice.id), description: choice.description }));
}

export function slotOptions({ npcPlans, roles, jobs, shipThemeTags, facts }: SlotOptionSources): SlotOptions {
  const hullTokens = [...npcPlans.hullSizes, ...npcPlans.hullFacts, ...npcPlans.hullFacts.map((fact) => `${npcPlans.notFactPrefix}${fact}`)];
  return {
    npcPlans,
    groups: npcPlans.groups.map((group) => ({ value: group, label: groupName(group) })),
    ranges: npcPlans.ranges.map((range) => ({ value: range, label: capitalise(rangeName(range)) })),
    hulls: hullTokens.map((token) => ({ value: token, label: hullTokenName(token, npcPlans) })),
    roles: choiceOptions(roles),
    jobs: choiceOptions(jobs),
    treeFocusTags: [
      ...shipThemeTags.map((tag) => ({ value: tag, label: tagName(tag), description: 'Theme tag' })),
      ...npcPlans.npcTags.map((tag) => ({ value: tag, label: tagName(tag), description: 'NPC tag' })),
    ],
    officerSkills: npcPlans.officerSkills.map((skillId) => ({ value: skillId, label: skillName(facts, skillId) })),
  };
}
