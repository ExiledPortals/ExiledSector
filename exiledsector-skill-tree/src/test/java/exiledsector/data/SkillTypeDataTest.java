package exiledsector.data;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ProjectFiles;
import exiledsector.compat.MoreHullModsCompat;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.TagVocabulary;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillTypeDataTest {

    private static final String NODE_BLUEPRINT_ICON_CATEGORY = "exiledSector_node_blueprints";
    private static final Set<String> STRUCTURAL_TYPE_IDS = Set.of("wormhole", "wormhole_exit", "exoship", "subroutine_socket", "stable_location");
    private static final List<String> ID_KEEPING_PREFIXES = List.of("nskr_", "rat_", "tania_");
    private static final Set<String> IDS_KEPT_THROUGH_A_RENAME = Set.of("subroutine_socket");
    private static final List<String> NAMELESS_ID_PREFIXES = List.of("doctrine_", "greater_", "lesser_");
    private static final List<HullSize> HULL_SIZES = List.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP);

    private static Map<String, JSONObject> typesById;
    private static List<JSONObject> treeNodes;

    @BeforeAll
    static void loadTypesAndTree() throws Exception {
        typesById = new TreeMap<>();
        JSONArray types = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TYPES_FILE)).getJSONArray("skillTypes");
        for (int index = 0; index < types.length(); index++) {
            typesById.put(types.getJSONObject(index).getString("id"), types.getJSONObject(index));
        }
        treeNodes = new ArrayList<>();
        JSONArray nodes = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TREE_FILE)).getJSONArray("nodes");
        for (int index = 0; index < nodes.length(); index++) {
            treeNodes.add(nodes.getJSONObject(index));
        }
        RealSkillData.load();
    }

    private static Set<String> tags(JSONObject entry) throws Exception {
        Set<String> tags = new LinkedHashSet<>();
        JSONArray array = entry.optJSONArray("tags");
        for (int index = 0; array != null && index < array.length(); index++) {
            tags.add(array.getString(index));
        }
        return tags;
    }

    private static Set<String> nodeBlueprintIds(List<String> violations) throws Exception {
        Set<String> blueprintIds = new HashSet<>();
        for (JSONObject type : typesById.values()) {
            JSONArray conditions = type.optJSONArray("unlockConditions");
            for (int index = 0; conditions != null && index < conditions.length(); index++) {
                JSONObject condition = conditions.getJSONObject(index);
                if ("blueprint".equals(condition.optString("type")) && "node".equals(condition.optString("category"))) {
                    blueprintIds.add(condition.getString("id"));
                    if (violations != null && !type.getString("id").equals(condition.getString("id"))) {
                        violations.add(type.getString("id") + " has a node blueprint for " + condition.getString("id"));
                    }
                }
            }
        }
        return blueprintIds;
    }

    @Test
    void everyNodeBlueprintNamesItsOwnNode() throws Exception {
        List<String> violations = new ArrayList<>();
        nodeBlueprintIds(violations);

        assertEquals(List.of(), violations, "A node blueprint shows and teaches the node its id names, so it must be the node's own id");
    }

    @Test
    void everyNodeBlueprintIconBelongsToANodeBlueprint() throws Exception {
        JSONObject icons = ProjectFiles.readJson(ProjectFiles.gameFile("data/config/settings.json")).getJSONObject("graphics")
                .getJSONObject(NODE_BLUEPRINT_ICON_CATEGORY);
        Set<String> blueprintIds = nodeBlueprintIds(null);
        List<String> violations = new ArrayList<>();
        if (icons.length() == 0) {
            violations.add(NODE_BLUEPRINT_ICON_CATEGORY + " lists no icons");
        }
        for (Iterator<?> keys = icons.keys(); keys.hasNext(); ) {
            String blueprintId = (String) keys.next();
            if (!blueprintIds.contains(blueprintId)) {
                violations.add(blueprintId + " is not a node blueprint");
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everySkillTypeAndNodeTagIsInTheTagVocabulary() throws Exception {
        List<String> vocabulary = TagVocabulary.load();
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            tags(type).stream().filter(tag -> !vocabulary.contains(tag)).forEach(tag -> violations.add("type " + type.optString("id") + ": " + tag));
        }
        for (JSONObject node : treeNodes) {
            tags(node).stream().filter(tag -> !vocabulary.contains(tag)).forEach(tag -> violations.add("node " + node.optString("id") + ": " + tag));
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void noSkillTypeCarriesAVolumeTag() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            List<String> volumes = tags(type).stream().filter(SkillTags::isVolume).toList();
            if (!volumes.isEmpty()) {
                violations.add("type " + type.getString("id") + " has volume tags " + volumes);
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everySkillTypeHasAThemeTagExceptRootsAndStructuralTypes() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            String typeId = type.getString("id");
            boolean exempt = SkillTier.ROOT.name().equals(type.optString("tier")) || STRUCTURAL_TYPE_IDS.contains(typeId);
            if (!exempt && tags(type).stream().noneMatch(ThemeTags::isThemeTag)) {
                violations.add(typeId + " has no theme tag");
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyThemeTagOnASkillTypeIsAShipTagAndNotListedBesideItsAncestor() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            Set<String> tags = tags(type);
            for (String tag : tags) {
                if (ThemeTags.isThemeTag(tag) && !ThemeTags.allows(tag, ThemeTagScope.SHIP)) {
                    violations.add(type.getString("id") + " lists " + tag + ", which is not a ship tag");
                }
                for (String ancestor : ThemeTags.ancestorsListedBeside(tag, tags)) {
                    violations.add(type.getString("id") + " lists " + tag + " beside its ancestor " + ancestor);
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    private static String slug(String displayName) {
        return displayName.toLowerCase(Locale.ROOT).replaceAll("['’]", "").replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
    }

    private static boolean keepsItsId(SkillType type) {
        return type.getTier() == SkillTier.ROOT || ID_KEEPING_PREFIXES.stream().anyMatch(type.getId()::startsWith)
                || IDS_KEPT_THROUGH_A_RENAME.contains(type.getId());
    }

    @Test
    void everySkillTypeIdIsItsEnglishDisplayNameSoTheNameInGameFindsTheCode() {
        List<String> violations = SkillTree.getAllTypes().values().stream()
                .filter(type -> !keepsItsId(type))
                .filter(type -> {
                    String expected = slug(type.getSourceName());
                    return !type.getId().equals(expected) && NAMELESS_ID_PREFIXES.stream().noneMatch(prefix -> type.getId().equals(prefix + expected));
                })
                .map(type -> type.getId() + " (" + type.getSourceName() + ")")
                .sorted()
                .toList();

        assertEquals(List.of(), violations, "Rename these skill types to match their display names, through the type and node id rename"
                + " tables if they shipped in a release.");
    }

    @Test
    void moreHullModsNodesNeverShareWithModules() {
        List<String> violations = new ArrayList<>();
        int moreHullModsNodes = 0;
        for (SkillType type : new TreeMap<>(SkillTree.getAllTypes()).values()) {
            boolean namesMoreHullMods = type.getPhantomHullModIds().stream()
                    .anyMatch(id -> MoreHullModsCompat.HULL_MOD_IDS.stream().anyMatch(id::equalsIgnoreCase));
            if (namesMoreHullMods != type.replicatesMoreHullMods()) {
                violations.add(type.getId() + " names a More HullMods hull mod " + namesMoreHullMods + " but replicates it " + type.replicatesMoreHullMods());
            }
            if (!namesMoreHullMods) {
                continue;
            }
            moreHullModsNodes++;
            for (HullSize hullSize : HULL_SIZES) {
                if (type.sharesWithModules(hullSize, false) || type.sharesWithModules(hullSize, true)) {
                    violations.add(type.getId() + " shares with modules on " + hullSize);
                }
            }
        }
        if (moreHullModsNodes == 0) {
            violations.add("no node names a More HullMods hull mod");
        }
        assertEquals(List.of(), violations);
    }

    private static float magnitude(JSONArray effects, String effectName) throws Exception {
        float total = 0f;
        for (int index = 0; effects != null && index < effects.length(); index++) {
            JSONObject effect = effects.getJSONObject(index);
            if (effectName.equals(effect.getString("effect"))) {
                total += (float) effect.getDouble("magnitude");
            }
        }
        return total;
    }

    private static float baseMagnitude(String typeId, String effectName) throws Exception {
        return magnitude(typesById.get(typeId).getJSONArray("effects"), effectName);
    }

    private static float integratedMagnitude(String typeId, String effectName) throws Exception {
        return magnitude(typesById.get(typeId).getJSONObject("integrated").getJSONArray("effects"), effectName);
    }

    @Test
    void phaseAnchorBoostsLikeVanillaPhaseAnchorsOneAndAHalfTimesMultiplier() throws Exception {
        assertEquals(50f, baseMagnitude("phase_anchor", "COMBAT_BOOST_WHILE_PHASED"));
        assertEquals(50f, integratedMagnitude("phase_anchor", "COMBAT_BOOST_WHILE_PHASED"));
    }

    @Test
    void theResistantFluxConduitsWheelAddsUpToVanillaResistantFluxConduitsVentRate() throws Exception {
        JSONObject notable = treeNodes.stream().filter(node -> "resistant_flux_conduits".equals(node.optString("type"))).findFirst().orElseThrow();
        String wheelAnchor = notable.getString("orbitAnchorId");
        float ventRate = 0f;
        int wheelNodes = 0;
        for (JSONObject node : treeNodes) {
            if (wheelAnchor.equals(node.optString("orbitAnchorId"))) {
                ventRate += baseMagnitude(node.getString("type"), "VENT_RATE_PERCENT");
                wheelNodes++;
            }
        }

        assertEquals(4, wheelNodes);
        assertEquals(25f, ventRate);
        assertEquals(10f, baseMagnitude("resistant_flux_conduits", "VENT_RATE_PERCENT"));
    }

    @Test
    void hypatiaPatternWarpfieldGrantsIncreasedEnergyDamageAndRateOfFire() throws Exception {
        assertEquals(5f, baseMagnitude("hypatia_pattern_warpfield", "ENERGY_WEAPON_DAMAGE_PERCENT"));
        assertEquals(15f, baseMagnitude("hypatia_pattern_warpfield", "ENERGY_WEAPON_RATE_OF_FIRE_PERCENT"));
        assertEquals(10f, integratedMagnitude("hypatia_pattern_warpfield", "ENERGY_WEAPON_DAMAGE_PERCENT"));
        assertEquals(20f, integratedMagnitude("hypatia_pattern_warpfield", "ENERGY_WEAPON_RATE_OF_FIRE_PERCENT"));
    }

    @Test
    void haveWeDoneThisBeforeReducesDamageByHalfAPercentForEachHit() throws Exception {
        assertEquals(0.5f, baseMagnitude("have_we_done_this_before", "DAMAGE_TAKEN_PER_HIT_FROM_SAME_ATTACKER_MULT"));
        assertEquals(0.75f, integratedMagnitude("have_we_done_this_before", "DAMAGE_TAKEN_PER_HIT_FROM_SAME_ATTACKER_MULT"));
    }
}
