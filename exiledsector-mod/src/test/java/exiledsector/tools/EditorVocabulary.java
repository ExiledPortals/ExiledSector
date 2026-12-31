package exiledsector.tools;

import exiledsector.ExiledSector;
import exiledsector.ProjectFiles;
import exiledsector.i18n.LocaleChain;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectNames;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.ChartAnomaly;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.data.EnumKeys;
import exiledsector.items.doctrine.DoctrineBehaviour;
import exiledsector.items.doctrine.DoctrineInfestation;
import exiledsector.items.hull.SectionItem;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemType;
import exiledsector.items.ItemUnlock;
import exiledsector.items.lpc.UnlockedLpcModifier;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.starchart.StarChartDefinitions;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.items.drop.UniqueSource;
import exiledsector.items.weapon.UnlockedWeaponModifier;
import exiledsector.items.modifier.TierGroup;
import exiledsector.items.modifier.TierRange;
import exiledsector.skills.SkillTier;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.officer.NpcOfficerSkills;
import exiledsector.skills.npc.plan.NpcAuraRule;
import exiledsector.skills.npc.plan.NpcBuildaround;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.plan.NpcPlanHullFact;
import exiledsector.skills.npc.plan.NpcPlanHulls;
import exiledsector.skills.npc.plan.NpcPlanRange;
import exiledsector.skills.npc.plan.NpcPlanShare;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.elitefleet.NpcEliteFleets;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.weapon.NpcWeaponProperty;
import exiledsector.skills.radius.RadiusSize;
import exiledsector.skills.tags.NodeRequirements;
import exiledsector.skills.tags.VolumeToggles;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.skills.unlock.BlueprintCategory;
import exiledsector.skills.unlock.UnlockConditionType;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public final class EditorVocabulary {

    public static final Path FILE = Path.of("tools/editor_vocabulary.json");
    private static final List<String> GATE_TAGS = List.of("gate_singularity_defeated", "gate_pascal_visited", "gate_existential_threat_defeated",
            "gate_ancient_prototype_found", "gate_frozen_heart_visited", "gate_remnant_fought", "gate_omega_found",
            "gate_blood_trail_defeated", "gate_frost_fire_defeated", "gate_last_strive_completed", "gate_mothership_defeated",
            "gate_kesteven_anchor_found", "gate_tania_anchor_found", "gate_ix_battlegroup_anchor_found", "gate_melodic_anchor_found",
            "gate_dustkeeper_anchor_found");
    private static final List<String> RULE_TAGS = List.of("logistics_cap", SkillTags.AI_SUBSYSTEM_INTEGRATION, SkillTags.AI_SUBSYSTEM);

    private EditorVocabulary() {
    }

    public static String generate() {
        StringBuilder json = new StringBuilder("{\n");
        json.append("  \"effects\": [\n");
        List<String> effectLines = new ArrayList<>();
        Set<String> effectNames = new TreeSet<>(SkillEffectNames.all());
        for (String name : effectNames) {
            SkillEffect effect = SkillEffect.byName(name);
            StatMode statMode = effect.statMode();
            effectLines.add("    {\"name\": " + quote(name) + ", \"statMode\": " + (statMode == null ? "null" : quote(statMode.name()))
                    + ", \"lowerIsBetter\": " + effect.lowerIsBetter() + "}");
        }
        json.append(String.join(",\n", effectLines)).append("\n  ],\n");
        json.append("  \"tags\": {\n");
        json.append("    \"theme\": ").append(list(ThemeTags.ids().stream().filter(tag -> ThemeTags.allows(tag, ThemeTagScope.SHIP)).toList())).append(",\n");
        json.append("    \"volume\": ").append(list(SkillTags.VOLUME)).append(",\n");
        json.append("    \"requirement\": ").append(list(NodeRequirements.TAGS)).append(",\n");
        json.append("    \"gate\": ").append(list(GATE_TAGS)).append(",\n");
        json.append("    \"rule\": ").append(list(RULE_TAGS)).append("\n");
        json.append("  },\n");
        json.append("  \"themeTags\": [\n");
        json.append(ThemeTags.ids().stream().map(EditorVocabulary::themeTagLine).collect(Collectors.joining(",\n"))).append("\n  ],\n");
        json.append("  \"tiers\": ").append(list(Arrays.stream(SkillTier.values()).map(Enum::name).toList())).append(",\n");
        json.append("  \"unlockConditionTypes\": ")
                .append(list(Arrays.stream(UnlockConditionType.values()).map(type -> camelCase(type.name())).toList())).append(",\n");
        json.append("  \"parameterlessUnlockConditionTypes\": ")
                .append(list(Arrays.stream(UnlockConditionType.values()).filter(type -> type.isModGate() && !type.takesVolume())
                        .map(type -> camelCase(type.name())).toList())).append(",\n");
        json.append("  \"blueprintCategories\": ")
                .append(list(Arrays.stream(BlueprintCategory.values()).map(category -> camelCase(category.name())).toList())).append(",\n");
        json.append("  \"itemTypes\": ").append(list(Arrays.stream(ItemType.values()).map(ItemType::id).toList())).append(",\n");
        json.append("  \"hullItemTypes\": [")
                .append(Arrays.stream(HullItemType.values())
                        .map(hullItemType -> "{\"id\": " + quote(hullItemType.id()) + ", \"section\": " + hullItemType.isSection() + "}")
                        .collect(Collectors.joining(", ")))
                .append("],\n");
        json.append("  \"subroutineKinds\": ").append(list(Stream.concat(Arrays.stream(SubroutineKind.values()).map(SubroutineKind::id),
                Stream.of(SubroutineDefinitions.DOCTRINE_ARCHIVE_KIND)).toList())).append(",\n");
        json.append("  \"modifierScopes\": ").append(list(Arrays.stream(ModifierScope.values()).map(ModifierScope::id).toList())).append(",\n");
        json.append("  \"doctrineBehaviours\": ").append(list(Arrays.stream(DoctrineBehaviour.values()).map(DoctrineBehaviour::id).toList())).append(",\n");
        json.append("  \"radiusSizes\": ").append(list(Arrays.stream(RadiusSize.values()).map(RadiusSize::dataKey).toList())).append(",\n");
        json.append("  \"doctrineInfestations\": ")
                .append(list(EnumKeys.keys(DoctrineInfestation.class))).append(",\n");
        json.append("  \"uniqueSourceKinds\": ")
                .append(list(Arrays.stream(UniqueSource.Kind.values()).map(UniqueSource.Kind::prefix).toList())).append(",\n");
        json.append("  \"hullItemMechanics\": ").append(list(SectionItem.MECHANICS)).append(",\n");
        json.append("  \"hullItemCrew\": ").append(list(SectionItem.CREW_VALUES)).append(",\n");
        json.append("  \"itemVolumes\": ").append(list(VolumeToggles.ITEM_VOLUMES.volumes().stream().sorted().toList())).append(",\n");
        json.append("  \"itemUnlocks\": ")
                .append(list(Arrays.stream(ItemUnlock.values()).map(ItemUnlock::id).toList())).append(",\n");
        json.append("  \"clearedChartTierPrefix\": ").append(quote(ItemUnlock.CLEARED_CHART_TIER_PREFIX)).append(",\n");
        json.append("  \"chartTierRange\": [").append(ChartTiers.LOWEST_TIER).append(", ").append(ChartTiers.HIGHEST_DROP_TIER).append("],\n");
        json.append("  \"chartTierGroups\": [")
                .append(Arrays.stream(TierGroup.values()).map(EditorVocabulary::tierGroup).collect(Collectors.joining(", ")))
                .append("],\n");
        json.append("  \"chartEffects\": ").append(list(Arrays.stream(ChartModifier.values()).map(Enum::name).toList())).append(",\n");
        json.append("  \"atlasEffects\": ").append(list(Arrays.stream(AtlasModifier.values()).map(Enum::name).toList())).append(",\n");
        json.append("  \"unlockedItemEffects\": {")
                .append(quote(ItemType.WEAPON.id())).append(": ").append(list(Arrays.stream(UnlockedWeaponModifier.values()).map(Enum::name).toList())).append(", ")
                .append(quote(ItemType.LPC.id())).append(": ").append(list(Arrays.stream(UnlockedLpcModifier.values()).map(Enum::name).toList())).append("},\n");
        json.append("  \"chartAnomalies\": ").append(list(ChartAnomalies.all().stream().map(ChartAnomaly::id).toList())).append(",\n");
        json.append("  \"npcPlans\": {\"groups\": ").append(list(Arrays.stream(NpcWeaponFamily.values()).map(NpcWeaponFamily::tag).toList()))
                .append(", \"ranges\": ").append(list(Arrays.stream(NpcPlanRange.values()).map(NpcPlanRange::id).toList()))
                .append(", \"hullSizes\": ").append(list(List.copyOf(NpcPlanHulls.HULL_SIZES_BY_ID.keySet())))
                .append(", \"hullFacts\": ").append(list(Arrays.stream(NpcPlanHullFact.values()).map(NpcPlanHullFact::id).toList()))
                .append(", \"notFactPrefix\": ").append(quote(NpcPlanHullFact.NOT_PREFIX))
                .append(", \"shipFacts\": ").append(list(Stream.concat(Arrays.stream(NpcRoleFact.values()).map(NpcRoleFact::id),
                        Arrays.stream(NpcDefenceLayer.values()).map(NpcDefenceLayer::hullConditionId)).toList()))
                .append(", \"restShare\": ").append(quote(NpcPlanShare.REST))
                .append(", \"optionalShare\": ").append(quote(NpcPlanShare.OPTIONAL))
                .append(", \"npcTags\": ").append(list(NpcNodeTags.VOCABULARY))
                .append(", \"officerSkills\": ").append(list(NpcOfficerSkills.MANAGED_SKILL_IDS))
                .append(", \"weaponRuleProperties\": ").append(list(NpcWeaponProperty.ids()))
                .append(", \"weaponBiasTags\": ").append(list(NpcElitePlan.WEAPON_BIAS_TAGS))
                .append(", \"personalities\": ").append(list(NpcBuildarounds.PERSONALITY_IDS.stream().sorted().toList()))
                .append(", \"techTags\": ").append(list(NpcTechLevel.tags()))
                .append(", \"wingRoles\": ").append(list(NpcBuildarounds.wingRoleIds()))
                .append(", \"maxAuras\": ").append(NpcAuraRule.MAX_AURAS)
                .append(", \"maxDMods\": ").append(NpcBuildaround.MAX_D_MODS)
                .append(", \"elitePlanNames\": ").append(object(elitePlanNames())).append("},\n");
        json.append("  \"chartSystemTypes\": ").append(list(StarChartDefinitions.SYSTEM_TYPES)).append("\n");
        return json.append("}\n").toString();
    }

    private static String themeTagLine(String tag) {
        String parent = ThemeTags.parent(tag);
        List<String> scopeIds = ThemeTags.scopes(tag).stream().map(ThemeTagScope::id).toList();
        return "    {\"id\": " + quote(tag) + ", \"parent\": " + (parent == null ? "null" : quote(parent)) + ", \"scopes\": " + list(scopeIds) + "}";
    }

    static String camelCase(String enumName) {
        StringBuilder camel = new StringBuilder();
        boolean upperNext = false;
        for (char c : enumName.toCharArray()) {
            if (c == '_') {
                upperNext = true;
            } else {
                camel.append(upperNext ? c : Character.toLowerCase(c));
                upperNext = false;
            }
        }
        return camel.toString();
    }

    private static String tierGroup(TierGroup group) {
        List<Integer> tiers = IntStream.rangeClosed(TierRange.LOWEST_TIER, ChartTiers.HIGHEST_TIER).filter(group::contains).boxed().toList();
        return "{\"id\": " + quote(group.id()) + ", \"minTier\": " + tiers.get(0) + ", \"maxTier\": " + tiers.get(tiers.size() - 1) + "}";
    }

    private static Map<String, String> elitePlanNames() {
        Map<String, String> namesByPlan = new TreeMap<>();
        for (String catalogueFile : ExiledSector.stringsPaths(LocaleChain.ENGLISH + ".json")) {
            JSONObject catalogue = englishCatalogue(catalogueFile);
            for (String key : JSONObject.getNames(catalogue)) {
                String planId = key.startsWith(NpcEliteFleets.NAME_KEY_PREFIX) ? key.substring(NpcEliteFleets.NAME_KEY_PREFIX.length()) : "";
                if (!planId.isEmpty() && !planId.contains(".")) {
                    namesByPlan.put(planId, catalogue.optString(key));
                }
            }
        }
        return namesByPlan;
    }

    private static JSONObject englishCatalogue(String catalogueFile) {
        try {
            return ProjectFiles.readJson(ProjectFiles.gameFile(catalogueFile));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (JSONException e) {
            throw new IllegalStateException("Could not read " + catalogueFile + ": " + e.getMessage(), e);
        }
    }

    private static String object(Map<String, String> values) {
        return values.entrySet().stream().map(entry -> quote(entry.getKey()) + ": " + quote(entry.getValue())).collect(Collectors.joining(", ", "{", "}"));
    }

    private static String list(List<String> values) {
        return values.stream().map(EditorVocabulary::quote).collect(Collectors.joining(", ", "[", "]"));
    }

    private static String quote(String value) {
        return JSONObject.quote(value);
    }
}
