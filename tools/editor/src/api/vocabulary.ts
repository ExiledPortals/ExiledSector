import { useQuery } from '@tanstack/react-query';
import { compareText } from '../shared/arrays.ts';
import { getJson } from './client.ts';

export interface EffectInfo {
  name: string;
  statMode: string | null;
  lowerIsBetter: boolean;
}

export interface ChartTierGroup {
  id: string;
  minTier: number;
  maxTier: number;
}

const DEFAULT_CHART_TIER_GROUPS: ChartTierGroup[] = [
  { id: 'low', minTier: 1, maxTier: 5 },
  { id: 'mid', minTier: 6, maxTier: 10 },
  { id: 'high', minTier: 11, maxTier: 16 },
];

export interface NpcPlanVocabulary {
  groups: string[];
  ranges: string[];
  hullSizes: string[];
  hullFacts: string[];
  notFactPrefix: string;
  shipFacts: string[];
  restShare: string;
  optionalShare: string;
  npcTags: string[];
  officerSkills: string[];
  weaponRuleProperties: string[];
  weaponBiasTags: string[];
  personalities: string[];
  techTags: string[];
  wingRoles: string[];
  maxAuras: number;
  maxDMods: number;
  elitePlanNames: Record<string, string>;
}

const DEFAULT_NPC_PLAN_VOCABULARY: NpcPlanVocabulary = {
  groups: [],
  ranges: [],
  hullSizes: [],
  hullFacts: [],
  notFactPrefix: 'no_',
  shipFacts: [],
  restShare: 'rest',
  optionalShare: 'optional',
  npcTags: [],
  officerSkills: [],
  weaponRuleProperties: [],
  weaponBiasTags: [],
  personalities: [],
  techTags: [],
  wingRoles: [],
  maxAuras: 3,
  maxDMods: 5,
  elitePlanNames: {},
};

export type ThemeTagScope = 'ship' | 'star_chart';

export interface ThemeTagInfo {
  id: string;
  parent: string | null;
  scopes: ThemeTagScope[];
}

export interface VocabularyFile {
  effects: EffectInfo[];
  tags: { theme: string[]; volume: string[]; requirement: string[]; gate?: string[]; rule?: string[] };
  themeTags?: ThemeTagInfo[];
  tiers: string[];
  unlockConditionTypes: string[];
  parameterlessUnlockConditionTypes?: string[];
  blueprintCategories: string[];
  itemTypes: string[];
  hullItemTypes: { id: string; section: boolean }[];
  subroutineKinds?: string[];
  modifierScopes?: string[];
  doctrineBehaviours?: string[];
  radiusSizes?: string[];
  doctrineInfestations?: string[];
  uniqueSourceKinds?: string[];
  hullItemMechanics?: string[];
  hullItemCrew?: string[];
  itemVolumes?: string[];
  itemUnlocks: string[];
  clearedChartTierPrefix?: string;
  chartTierRange?: [number, number];
  chartTierGroups?: ChartTierGroup[];
  chartEffects?: string[];
  atlasEffects?: string[];
  unlockedItemEffects?: Record<string, string[]>;
  chartAnomalies?: string[];
  chartSystemTypes?: string[];
  npcPlans?: Partial<NpcPlanVocabulary>;
}

export interface Vocabulary {
  effectNames: string[];
  effectInfo: Map<string, EffectInfo>;
  themeTags: string[];
  themeTagInfo: Map<string, ThemeTagInfo>;
  volumeTags: string[];
  requirementTags: string[];
  gateTags: string[];
  ruleTags: string[];
  anomalyTags: string[];
  allTags: string[];
  tiers: string[];
  unlockConditionTypes: string[];
  parameterlessUnlockConditionTypes: string[];
  blueprintCategories: string[];
  itemTypes: string[];
  hullItemTypes: string[];
  sectionItemTypes: string[];
  subroutineKinds: string[];
  modifierScopes: string[];
  doctrineBehaviours: string[];
  radiusSizes: string[];
  doctrineInfestations: string[];
  uniqueSourceKinds: string[];
  hullItemMechanics: string[];
  hullItemCrew: string[];
  itemVolumes: string[];
  itemUnlocks: string[];
  clearedChartTierPrefix: string;
  lowestChartTier: number;
  highestChartTier: number;
  chartTierGroups: ChartTierGroup[];
  chartEffectNames: string[];
  atlasEffectNames: string[];
  unlockedItemEffectNames: Map<string, string[]>;
  chartAnomalyIds: string[];
  chartSystemTypes: string[];
  npcPlans: NpcPlanVocabulary;
}

function themeTagInfoOf(file: VocabularyFile): ThemeTagInfo[] {
  const shipOnly = file.tags.theme.map((id): ThemeTagInfo => ({ id, parent: null, scopes: ['ship'] }));
  return (file.themeTags ?? shipOnly).map((tag) => ({ ...tag, scopes: tag.scopes.slice() }));
}

function npcPlanVocabularyOf(fileNpcPlans: Partial<NpcPlanVocabulary> = {}): NpcPlanVocabulary {
  const npcPlans = { ...DEFAULT_NPC_PLAN_VOCABULARY, ...fileNpcPlans };
  return {
    ...npcPlans,
    groups: npcPlans.groups.slice(),
    ranges: npcPlans.ranges.slice(),
    hullSizes: npcPlans.hullSizes.slice(),
    hullFacts: npcPlans.hullFacts.slice(),
    shipFacts: npcPlans.shipFacts.slice(),
    npcTags: npcPlans.npcTags.slice(),
    officerSkills: npcPlans.officerSkills.slice(),
    weaponRuleProperties: npcPlans.weaponRuleProperties.slice(),
    weaponBiasTags: npcPlans.weaponBiasTags.slice(),
    personalities: npcPlans.personalities.slice(),
    techTags: npcPlans.techTags.slice(),
    wingRoles: npcPlans.wingRoles.slice(),
    elitePlanNames: { ...npcPlans.elitePlanNames },
  };
}

export function buildVocabulary(file: VocabularyFile): Vocabulary {
  return {
    effectNames: file.effects.map((effect) => effect.name).sort(compareText),
    effectInfo: new Map(file.effects.map((effect) => [effect.name, effect])),
    themeTags: file.tags.theme.slice(),
    themeTagInfo: new Map(themeTagInfoOf(file).map((tag) => [tag.id, tag])),
    volumeTags: file.tags.volume.slice(),
    requirementTags: file.tags.requirement.slice(),
    gateTags: (file.tags.gate ?? []).slice(),
    ruleTags: (file.tags.rule ?? []).slice(),
    anomalyTags: [],
    allTags: [...file.tags.theme, ...file.tags.volume, ...file.tags.requirement, ...(file.tags.gate ?? []), ...(file.tags.rule ?? [])],
    tiers: file.tiers.slice(),
    unlockConditionTypes: file.unlockConditionTypes.slice(),
    parameterlessUnlockConditionTypes: (file.parameterlessUnlockConditionTypes ?? []).slice(),
    blueprintCategories: file.blueprintCategories.slice(),
    itemTypes: file.itemTypes.slice(),
    hullItemTypes: file.hullItemTypes.map((hullItemType) => hullItemType.id),
    sectionItemTypes: file.hullItemTypes.filter((hullItemType) => hullItemType.section).map((hullItemType) => hullItemType.id),
    subroutineKinds: (file.subroutineKinds ?? []).slice(),
    modifierScopes: (file.modifierScopes ?? file.itemTypes).slice(),
    doctrineBehaviours: (file.doctrineBehaviours ?? ['REWRITE', 'AUGMENT']).slice(),
    radiusSizes: (file.radiusSizes ?? ['large', 'extra_large']).slice(),
    doctrineInfestations: (file.doctrineInfestations ?? ['threat', 'shroud']).slice(),
    uniqueSourceKinds: (file.uniqueSourceKinds ?? ['faction', 'site']).slice(),
    hullItemMechanics: (file.hullItemMechanics ?? ['one_of']).slice(),
    hullItemCrew: (file.hullItemCrew ?? ['crewed', 'automated']).slice(),
    itemVolumes: (file.itemVolumes ?? []).slice(),
    itemUnlocks: file.itemUnlocks.slice(),
    clearedChartTierPrefix: file.clearedChartTierPrefix ?? 'cleared_chart_tier_',
    lowestChartTier: file.chartTierRange?.[0] ?? 1,
    highestChartTier: file.chartTierRange?.[1] ?? 15,
    chartTierGroups: (file.chartTierGroups ?? DEFAULT_CHART_TIER_GROUPS).map((group) => ({ ...group })),
    chartEffectNames: (file.chartEffects ?? []).slice(),
    atlasEffectNames: (file.atlasEffects ?? []).slice(),
    unlockedItemEffectNames: new Map(Object.entries(file.unlockedItemEffects ?? {}).map(([itemType, names]) => [itemType, names.slice()])),
    chartAnomalyIds: (file.chartAnomalies ?? []).slice(),
    chartSystemTypes: (file.chartSystemTypes ?? []).slice(),
    npcPlans: npcPlanVocabularyOf(file.npcPlans),
  };
}

export function useVocabulary() {
  return useQuery({
    queryKey: ['vocabulary'],
    queryFn: async () => buildVocabulary(await getJson<VocabularyFile>('/api/vocabulary')),
  });
}
