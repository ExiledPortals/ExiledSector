package exiledsector.tools;

import exiledsector.ProjectFiles;
import exiledsector.charts.tree.AtlasTreeData;
import exiledsector.charts.tree.AtlasTreeType;
import exiledsector.i18n.HeadlessGameText;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.RealCatalogue;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.lpc.UnlockedLpcs;
import exiledsector.items.weapon.UnlockedWeapons;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.ui.atlas.tree.AtlasTreeNodeText;
import exiledsector.items.modifier.Luck;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorDescriberTest {

    private static HeadlessGameText headlessGameText;
    private static JSONObject savedTypes;

    @BeforeAll
    static void setUp() throws Exception {
        headlessGameText = HeadlessGameText.install(() -> true);
        RealSkillData.load();
        savedTypes = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TYPES_FILE));
    }

    @AfterAll
    static void tearDown() {
        headlessGameText.close();
    }

    private static JSONObject savedType(String typeId) throws Exception {
        JSONArray types = savedTypes.getJSONArray("skillTypes");
        for (int i = 0; i < types.length(); i++) {
            if (typeId.equals(types.getJSONObject(i).getString("id"))) {
                return types.getJSONObject(i);
            }
        }
        throw new AssertionError("no saved type " + typeId);
    }

    private static JSONObject request(JSONObject types, String typeId, String hullSize) throws Exception {
        return new JSONObject().put("types", types).put("typeId", typeId).put("hullSize", hullSize == null ? JSONObject.NULL : hullSize);
    }

    @Test
    void modifierLinesAreDescribedAsTheirRollRangeOrHullSizeValues() throws Exception {
        JSONArray lines = new JSONArray()
                .put(new JSONObject().put("effect", "MAX_COMBAT_READINESS_PERCENT").put("min", 3).put("max", 5))
                .put(new JSONObject().put("effect", "ELECTRONIC_WARFARE").put("hullValues", new JSONArray().put(1).put(1).put(2).put(2)))
                .put(new JSONObject().put("effect", "NOT_AN_EFFECT").put("min", 1).put("max", 2));

        JSONArray described = new JSONObject(new EditorDescriber().respond(new JSONObject().put("modifierLines", lines).toString()))
                .getJSONArray("lines");

        assertEquals(3, described.length());
        assertTrue(described.getString(0).contains("3") && described.getString(0).contains("5"), described.getString(0));
        assertTrue(described.getString(1).contains("1/1/2/2"), described.getString(1));
        assertTrue(described.isNull(2));
    }

    @Test
    void starChartLinesAreDescribedWithTheirInGameWordingAndTierGroups() throws Exception {
        JSONArray groups = new JSONArray()
                .put(new JSONObject().put("group", "mid").put("min", 15).put("max", 20))
                .put(new JSONObject().put("group", "high").put("min", 50).put("max", 70));
        JSONArray lines = new JSONArray()
                .put(new JSONObject().put("effect", "CHART_FLEET_SIZE_PERCENT").put("itemType", "star_chart").put("tierGroups", groups))
                .put(new JSONObject().put("effect", "CHART_POI_BUDGET_PERCENT").put("itemType", "star_chart").put("min", 10).put("max", 20))
                .put(new JSONObject().put("effect", "CHART_FLEET_SIZE_PERCENT").put("min", 10).put("max", 20));

        JSONArray described = new JSONObject(new EditorDescriber().respond(new JSONObject().put("modifierLines", lines).toString()))
                .getJSONArray("lines");

        String fleetSize = described.getString(0);
        assertTrue(fleetSize.contains("increased enemy fleet size") && fleetSize.contains("15") && fleetSize.contains("70"), fleetSize);
        assertTrue(described.getString(1).contains("increased number of points of interest in the system"), described.getString(1));
        assertTrue(described.isNull(2), "without the star chart item type a chart effect is not a hull item effect");
    }

    @Test
    void unlockedWeaponAndLpcLinesAreDescribedWithTheirOwnEffectsAndWeaponSizes() throws Exception {
        UnlockedWeapons.EFFECTS.register();
        UnlockedLpcs.EFFECTS.register();
        JSONArray sizes = new JSONArray()
                .put(new JSONObject().put("min", 40).put("max", 60))
                .put(new JSONObject().put("min", 80).put("max", 120))
                .put(new JSONObject().put("min", 120).put("max", 180));
        JSONArray lines = new JSONArray()
                .put(new JSONObject().put("effect", "UNLOCKED_WEAPON_DAMAGE_PERCENT").put("itemType", "unlocked_weapon").put("min", 5).put("max", 10))
                .put(new JSONObject().put("effect", "UNLOCKED_WEAPON_RANGE_FLAT").put("itemType", "unlocked_weapon").put("weaponSizes", sizes))
                .put(new JSONObject().put("effect", "UNLOCKED_LPC_HULL_PERCENT").put("itemType", "unlocked_lpc").put("min", 5).put("max", 10))
                .put(new JSONObject().put("effect", "UNLOCKED_LPC_HULL_PERCENT").put("itemType", "unlocked_weapon").put("min", 5).put("max", 10));

        JSONArray described = new JSONObject(new EditorDescriber().respond(new JSONObject().put("modifierLines", lines).toString()))
                .getJSONArray("lines");

        assertTrue(described.getString(0).contains("increased damage"), described.getString(0));
        assertTrue(described.getString(1).contains("40-60/80-120/120-180"), described.getString(1));
        assertTrue(described.getString(2).contains("increased strikecraft hull"), described.getString(2));
        assertTrue(described.isNull(3), "an LPC effect is not a weapon effect");
    }

    @Test
    void aLineThatCannotBeDescribedLeavesTheRestOfTheBatchDescribed() throws Exception {
        JSONArray lines = new JSONArray()
                .put(new JSONObject().put("effect", "MAX_COMBAT_READINESS_PERCENT"))
                .put(new JSONObject().put("effect", "CHART_FLEET_SIZE_PERCENT").put("itemType", "star_chart").put("tierGroups", new JSONArray()))
                .put("not a line")
                .put(new JSONObject().put("effect", "MAX_COMBAT_READINESS_PERCENT").put("min", 3).put("max", 5));

        JSONArray described = new JSONObject(new EditorDescriber().respond(new JSONObject().put("modifierLines", lines).toString()))
                .getJSONArray("lines");

        assertEquals(4, described.length());
        assertTrue(described.isNull(0));
        assertTrue(described.isNull(1));
        assertTrue(described.isNull(2));
        assertTrue(described.getString(3).contains("3") && described.getString(3).contains("5"), described.getString(3));
    }

    @Test
    void aSavedTypeIsDescribedWithItsTitleAndHighlightedEffects() throws Exception {
        JSONObject response = new JSONObject(new EditorDescriber().respond(request(savedTypes, "flux_capacity", null).toString()));

        assertEquals("Flux Capacity", response.getString("title"));
        String firstLine = response.getJSONArray("effects").getString(0);
        assertTrue(firstLine.contains("<good>"), firstLine);
    }

    @Test
    void anAuraTypeShowsItsFluxReservation() throws Exception {
        JSONObject response = new JSONObject(new EditorDescriber().respond(request(savedTypes, "auxiliary_screen", "CRUISER").toString()));

        String effects = response.getJSONArray("effects").toString();
        assertTrue(effects.contains("Flux Reservation"), effects);
    }

    @Test
    void anIntegrableTypeShowsWhatIntegratingItWouldChange() throws Exception {
        JSONObject response = new JSONObject(new EditorDescriber().respond(request(savedTypes, "heavy_ballistics_integration", "CRUISER").toString()));

        JSONArray integration = response.getJSONArray("integration");
        JSONArray integratedEffects = savedType("heavy_ballistics_integration").getJSONObject("integrated").getJSONArray("effects");
        int addedMagnitude = integratedEffects.getJSONObject(integratedEffects.length() - 1).getInt("magnitude");
        assertTrue(integration.length() > 1, integration.toString());
        assertTrue(integration.toString().contains(String.valueOf(addedMagnitude)), integration.toString());
        assertEquals(0, new JSONObject(new EditorDescriber().respond(request(savedTypes, "flux_capacity", "CRUISER").toString()))
                .getJSONArray("integration").length());
    }

    @Test
    void aTypeShowsItsFlavourAndThemeTags() throws Exception {
        JSONObject response = new JSONObject(new EditorDescriber().respond(request(savedTypes, "heavy_ballistics_integration", null).toString()));

        assertEquals(savedType("heavy_ballistics_integration").getString("flavour"), response.getString("flavour"));
        String details = response.getJSONArray("details").toString();
        assertTrue(details.toLowerCase().contains("ballistic"), details);
    }

    @Test
    void anUnsavedEditIsDescribedStraightAway() throws Exception {
        JSONObject edited = new JSONObject(savedTypes.toString());
        JSONArray typeArray = edited.getJSONArray("skillTypes");
        for (int i = 0; i < typeArray.length(); i++) {
            JSONObject type = typeArray.getJSONObject(i);
            if ("flux_capacity".equals(type.getString("id"))) {
                type.getJSONArray("effects").getJSONObject(0).put("magnitude", 37);
                type.put("name", "Edited Capacity");
            }
        }
        JSONObject response = new JSONObject(new EditorDescriber().respond(request(edited, "flux_capacity", "FRIGATE").toString()));

        assertEquals("Edited Capacity", response.getString("title"));
        assertTrue(response.getJSONArray("effects").getString(0).contains("37"), response.toString());
    }

    @Test
    void unsavedStringsAreUsedAndTheKeysBehindTheTooltipAreReported() throws Exception {
        JSONObject strings = new JSONObject(RealCatalogue.entries(LocaleChain.ENGLISH));
        strings.put("stat.fluxCapacity", "reworded capacity");
        JSONObject response = new JSONObject(new EditorDescriber().respond(request(savedTypes, "flux_capacity", "FRIGATE").put("strings", strings).toString()));

        assertTrue(response.getJSONArray("effects").getString(0).contains("reworded capacity"), response.toString());
        String keys = response.getJSONArray("keys").toString();
        assertTrue(keys.contains("\"stat.fluxCapacity\""), keys);
        assertEquals("flux capacity", Translation.text("stat.fluxCapacity"));
    }

    @Test
    void everyTypeIsDescribedForEachRequestedHullSizeInOneResponse() throws Exception {
        JSONObject request = new JSONObject().put("types", savedTypes).put("hullSizes", new JSONArray().put("FRIGATE").put("CAPITAL_SHIP"));
        JSONObject descriptions = new JSONObject(new EditorDescriber().respond(request.toString())).getJSONObject("descriptions");

        assertTrue(descriptions.length() >= savedTypes.getJSONArray("skillTypes").length(), descriptions.length() + " described");
        JSONObject fluxCapacity = descriptions.getJSONObject("flux_capacity");
        assertEquals("Flux Capacity", fluxCapacity.getJSONObject("FRIGATE").getString("title"));
        assertTrue(fluxCapacity.getJSONObject("CAPITAL_SHIP").getJSONArray("effects").getString(0).contains("<good>"), fluxCapacity.toString());
        assertEquals(2, fluxCapacity.length());
    }

    @Test
    void everyAtlasTypeIsDescribedWithTheInGameAtlasTooltipLines() throws Exception {
        JSONObject atlasTypes = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve("data/skilltrees/atlas_tree_types.json"));
        JSONObject descriptions = new JSONObject(new EditorDescriber().respond(new JSONObject().put("atlasTypes", atlasTypes).toString()))
                .getJSONObject("descriptions");

        assertEquals(atlasTypes.getJSONArray("skillTypes").length(), descriptions.length());
        for (AtlasTreeType type : AtlasTreeData.parseTypes(atlasTypes).values()) {
            JSONObject described = descriptions.getJSONObject(type.id());
            assertEquals(type.displayName(), described.getString("title"));
            assertEquals(AtlasTreeNodeText.tooltipBody(type, Luck.BASE_ROLLS).stream().map(StyledText::toMarkup).toList(),
                    strings(described.getJSONArray("effects")), type.id());
        }
        String rootLines = descriptions.getJSONObject("atlas_root").getJSONArray("effects").toString();
        assertTrue(rootLines.contains("Atlas Skill Point"), rootLines);
    }

    private static List<String> strings(JSONArray array) throws Exception {
        List<String> values = new ArrayList<>();
        for (int index = 0; index < array.length(); index++) {
            values.add(array.getString(index));
        }
        return values;
    }

    @Test
    void unknownTypesAndBrokenRequestsReturnAnError() throws Exception {
        EditorDescriber describer = new EditorDescriber();

        assertTrue(new JSONObject(describer.respond(request(savedTypes, "no_such_type", null).toString())).has("error"));
        assertTrue(new JSONObject(describer.respond("not json")).has("error"));
    }

    @Test
    void aRequestTheHelperDoesNotKnowAsksForARefreshInsteadOfFailingOnTypes() throws Exception {
        JSONObject response = new JSONObject(new EditorDescriber().respond(new JSONObject().put("someNewRequest", new JSONObject()).toString()));

        assertEquals(EditorDescriber.UNKNOWN_REQUEST, response.getString("error"));
    }
}
