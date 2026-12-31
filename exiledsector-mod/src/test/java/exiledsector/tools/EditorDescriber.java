package exiledsector.tools;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.modifier.Luck;
import exiledsector.charts.effect.ChartEffects;
import exiledsector.charts.tree.AtlasTreeData;
import exiledsector.charts.tree.AtlasTreeType;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.ModifierEffects;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.TierGroup;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.hullmod.HullModConflicts;
import exiledsector.skills.integration.IntegratedNodes;
import exiledsector.skills.integration.IntegrationLines;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.NodeDescription;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.loader.SkillTypeLoader;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import exiledsector.skills.tags.ModCredit;
import exiledsector.skills.tags.ThemeTagLine;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.ui.atlas.tree.AtlasTreeNodeText;
import org.json.CDL;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class EditorDescriber {

    static final String UNKNOWN_REQUEST = "Unknown request: press Refresh tooltip code";
    static final String SAMPLES_ONLY = "The modded helper does not know this request: press Refresh tooltip code";
    private static final String MODIFIER_LINES_KEY = "modifierLines";
    private static final String ATLAS_TYPES_KEY = "atlasTypes";
    private static final String TYPES_KEY = "types";
    private String registeredTypesText;
    private final Map<String, String> registeredTableTexts = new HashMap<>();
    private final EditorBuildPlanFacts buildPlanFacts = new EditorBuildPlanFacts();
    private final EditorSampleFleets sampleFleets;

    public EditorDescriber() {
        this(new EditorSampleFleets());
    }

    EditorDescriber(EditorSampleFleets sampleFleets) {
        this.sampleFleets = sampleFleets;
    }

    public String respond(String requestLine) {
        try {
            JSONObject request = new JSONObject(requestLine);
            JSONObject strings = request.optJSONObject("strings");
            return strings == null ? describe(request).toString() : describeWithStrings(request, strings).toString();
        } catch (JSONException | RuntimeException e) {
            return error(e.getMessage());
        }
    }

    private JSONObject describeWithStrings(JSONObject request, JSONObject strings) throws JSONException {
        Catalogue previousCatalogue = I18n.catalogue();
        Catalogue requestCatalogue = new Catalogue(LocaleChain.ENGLISH, I18n.flatten(strings));
        I18n.install(requestCatalogue, requestCatalogue);
        try {
            JSONObject response = describe(request);
            return response.put("keys", new JSONArray(requestCatalogue.requestedKeys()));
        } finally {
            I18n.install(previousCatalogue, previousCatalogue);
        }
    }

    private JSONObject describe(JSONObject request) throws JSONException {
        JSONObject sampleFleetRequest = request.optJSONObject(EditorSampleFleets.FLEET_REQUEST_KEY);
        if (sampleFleetRequest != null) {
            return afterSkillDataReload(sampleFleets.fleet(sampleFleetRequest));
        }
        JSONObject slotHullsRequest = request.optJSONObject(EditorSampleFleets.SLOT_HULLS_REQUEST_KEY);
        if (slotHullsRequest != null) {
            return afterSkillDataReload(sampleFleets.slotHulls(slotHullsRequest));
        }
        JSONObject sampleContentRequest = request.optJSONObject(EditorSampleFleets.CONTENT_REQUEST_KEY);
        if (sampleContentRequest != null) {
            return afterSkillDataReload(sampleFleets.content(sampleContentRequest));
        }
        JSONObject techRequest = request.optJSONObject(EditorSampleFleets.FACTION_TECH_REQUEST_KEY);
        if (techRequest != null) {
            return afterSkillDataReload(sampleFleets.factionTech(techRequest));
        }
        if (sampleFleets.servedContent() != SampleContent.VANILLA) {
            return new JSONObject().put("error", SAMPLES_ONLY);
        }
        JSONObject buildPlanRequest = request.optJSONObject(EditorBuildPlanFacts.REQUEST_KEY);
        if (buildPlanRequest != null) {
            return buildPlanFacts.respond(buildPlanRequest);
        }
        JSONArray modifierLines = request.optJSONArray(MODIFIER_LINES_KEY);
        JSONObject atlasTypes = request.optJSONObject(ATLAS_TYPES_KEY);
        if (modifierLines == null && atlasTypes == null && !request.has(TYPES_KEY)) {
            return new JSONObject().put("error", UNKNOWN_REQUEST);
        }
        registerTables();
        if (modifierLines != null) {
            return describeModifierLines(modifierLines);
        }
        if (atlasTypes != null) {
            return describeEveryAtlasType(atlasTypes);
        }
        registerTypes(request.getJSONObject(TYPES_KEY));
        JSONArray hullSizes = request.optJSONArray("hullSizes");
        if (hullSizes != null) {
            return describeEveryType(hullSizes);
        }
        SkillType type = SkillTree.getType(request.getString("typeId"));
        if (type == null) {
            return new JSONObject().put("error", "Unknown or invalid type \"" + request.getString("typeId") + "\"");
        }
        HullSize hullSize = request.isNull("hullSize") ? null : HullSize.valueOf(request.getString("hullSize"));
        return describeType(type, hullSize);
    }

    private JSONObject afterSkillDataReload(JSONObject response) {
        registeredTypesText = null;
        registeredTableTexts.clear();
        return response;
    }

    private static JSONObject describeEveryType(JSONArray hullSizeNames) throws JSONException {
        List<HullSize> hullSizes = new ArrayList<>();
        for (int index = 0; index < hullSizeNames.length(); index++) {
            hullSizes.add(HullSize.valueOf(hullSizeNames.getString(index)));
        }
        JSONObject descriptions = new JSONObject();
        for (SkillType type : SkillTree.getAllTypes().values()) {
            JSONObject byHullSize = new JSONObject();
            for (HullSize hullSize : hullSizes) {
                byHullSize.put(hullSize.name(), describeTypeOrError(type, hullSize));
            }
            descriptions.put(type.getId(), byHullSize);
        }
        return new JSONObject().put("descriptions", descriptions);
    }

    private static JSONObject describeTypeOrError(SkillType type, HullSize hullSize) throws JSONException {
        try {
            return describeType(type, hullSize);
        } catch (JSONException | RuntimeException e) {
            return new JSONObject().put("error", e.getMessage() == null ? "Could not describe this type" : e.getMessage());
        }
    }

    private static JSONObject describeType(SkillType type, HullSize hullSize) throws JSONException {
        boolean choiceHint = type.isChoice() && type.getFlavourText() == null;
        NodeDescription description = choiceHint
                ? new NodeDescription(List.of(new DescriptionLine(Translation.styled("ui.node.choiceHint"), false)), List.of())
                : SkillNode.describeMechanics(type, hullSize);
        ModCredit credit = SkillTree.modCredit(type.getId());
        NodeDescription shown = description
                .withLeadingEffect(SkillNode.describeItemCost(type.getItemCost(), null))
                .withDetail(ThemeTagLine.of(type.getTags()))
                .withDetail(credit == null ? null : credit.line());
        List<DescriptionLine> integration = choiceHint ? List.of() : IntegrationLines.preview(type, hullSize, unintegratedState());
        return new JSONObject()
                .put("title", type.getDisplayName())
                .put("flavour", type.getFlavourText() == null ? JSONObject.NULL : type.getFlavourText())
                .put("effects", markup(shown.effects()))
                .put("details", markup(shown.details()))
                .put("integration", markup(integration))
                .put("expandHint", Translation.text("ui.tooltip.expandHint"));
    }

    private static IntegrationLines.State unintegratedState() {
        return new IntegrationLines.State(false, IntegratedNodes.nextCost(new ShipSkillData()), false, IntegrationLines.TemplateMark.NONE);
    }

    private static JSONObject describeEveryAtlasType(JSONObject typesJson) throws JSONException {
        JSONObject descriptions = new JSONObject();
        for (AtlasTreeType type : AtlasTreeData.parseTypes(typesJson).values()) {
            descriptions.put(type.id(), describeAtlasTypeOrError(type));
        }
        return new JSONObject().put("descriptions", descriptions);
    }

    private static JSONObject describeAtlasTypeOrError(AtlasTreeType type) throws JSONException {
        try {
            JSONArray body = new JSONArray();
            for (StyledText line : AtlasTreeNodeText.tooltipBody(type, Luck.BASE_ROLLS)) {
                body.put(line.toMarkup());
            }
            return new JSONObject()
                    .put("title", type.displayName())
                    .put("flavour", JSONObject.NULL)
                    .put("effects", body)
                    .put("details", new JSONArray())
                    .put("expandHint", "");
        } catch (JSONException | RuntimeException e) {
            return new JSONObject().put("error", e.getMessage() == null ? "Could not describe this type" : e.getMessage());
        }
    }

    private static JSONObject describeModifierLines(JSONArray modifierLines) throws JSONException {
        JSONArray described = new JSONArray();
        for (int index = 0; index < modifierLines.length(); index++) {
            StyledText lineText = describeModifierLineOrNull(modifierLines.optJSONObject(index));
            described.put(lineText == null ? JSONObject.NULL : lineText.toMarkup());
        }
        return new JSONObject().put("lines", described);
    }

    private static StyledText describeModifierLineOrNull(JSONObject lineJson) {
        if (lineJson == null) {
            return null;
        }
        try {
            return describeModifierLine(lineJson);
        } catch (JSONException | RuntimeException e) {
            return null;
        }
    }

    private static StyledText describeModifierLine(JSONObject lineJson) throws JSONException {
        String effectName = lineJson.getString("effect");
        JSONArray hullValuesJson = lineJson.optJSONArray("hullValues");
        JSONArray weaponSizesJson = lineJson.optJSONArray("weaponSizes");
        JSONArray tierGroupsJson = lineJson.optJSONArray("tierGroups");
        ModifierLine line;
        if (tierGroupsJson != null) {
            List<TierGroup> groups = new ArrayList<>();
            List<Float> groupLowValues = new ArrayList<>();
            List<Float> groupHighValues = new ArrayList<>();
            for (int index = 0; index < tierGroupsJson.length(); index++) {
                JSONObject groupJson = tierGroupsJson.getJSONObject(index);
                TierGroup group = TierGroup.byIdOrNull(groupJson.getString("group"));
                if (group == null) {
                    return null;
                }
                groups.add(group);
                groupLowValues.add((float) groupJson.getDouble("min"));
                groupHighValues.add((float) groupJson.getDouble("max"));
            }
            line = ModifierLine.perTierGroupRanges(effectName, groups, groupLowValues, groupHighValues);
        } else if (hullValuesJson != null) {
            List<Float> hullValues = new ArrayList<>();
            for (int index = 0; index < hullValuesJson.length(); index++) {
                hullValues.add((float) hullValuesJson.getDouble(index));
            }
            line = ModifierLine.perHullSize(effectName, hullValues);
        } else if (weaponSizesJson != null) {
            List<Float> sizeLowValues = new ArrayList<>();
            List<Float> sizeHighValues = new ArrayList<>();
            for (int index = 0; index < weaponSizesJson.length(); index++) {
                JSONObject sizeJson = weaponSizesJson.getJSONObject(index);
                sizeLowValues.add((float) sizeJson.getDouble("min"));
                sizeHighValues.add((float) sizeJson.getDouble("max"));
            }
            line = ModifierLine.perWeaponSizeRanges(effectName, sizeLowValues, sizeHighValues);
        } else {
            line = ModifierLine.range(effectName, (float) lineJson.getDouble("min"), (float) lineJson.getDouble("max"));
        }
        return new RolledLine(effectName, line.boundFarthestFromZero()).rangeDescription(effectsFor(lineJson.optString("itemType", null)), line);
    }

    private static ModifierEffects effectsFor(String itemTypeId) {
        ItemType itemType = itemTypeId == null ? null : ItemType.byIdOrNull(itemTypeId);
        if (itemType == ItemType.STAR_CHART) {
            return ChartEffects.RESOLVER;
        }
        return ItemEffects.forType(itemType);
    }

    private void registerTypes(JSONObject typesJson) throws JSONException {
        String conflictsCsv = conflictsCsv();
        String typesText = typesJson + conflictsCsv;
        if (typesText.equals(registeredTypesText)) {
            return;
        }
        Map<String, SkillType> types = SkillTypeLoader.parseSkillTypes(typesJson,
                HullModConflicts.fromRows(CDL.toJSONArray(conflictsCsv.replace("\r\n", "\n"))));
        SkillTree.clearTypes();
        types.values().forEach(SkillTree::registerType);
        registeredTypesText = typesText;
    }

    private void registerTables() throws JSONException {
        String reservationsCsv = projectFileText(AuraReservations.dataPath());
        if (!reservationsCsv.equals(registeredTableTexts.put(AuraReservations.dataPath(), reservationsCsv))) {
            AuraReservations.register(ProjectFiles.csvRowsOf(reservationsCsv));
        }
        String themeTagsCsv = projectFileText(ThemeTags.PATH);
        if (!themeTagsCsv.equals(registeredTableTexts.put(ThemeTags.PATH, themeTagsCsv))) {
            TestCsv.serve(Global.getSettings(), "tag", ThemeTags.PATH, ProjectFiles.csvRowsOf(themeTagsCsv));
            ThemeTags.load();
        }
    }

    private static String conflictsCsv() {
        return projectFileText(HullModConflicts.DATA_PATH);
    }

    private static String projectFileText(String relativePath) {
        try {
            return Files.readString(ProjectFiles.projectRoot().resolve(relativePath), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private static JSONArray markup(List<DescriptionLine> lines) {
        JSONArray markup = new JSONArray();
        for (DescriptionLine line : lines) {
            markup.put(line.display().toMarkup());
        }
        return markup;
    }

    private static String error(String message) {
        try {
            return new JSONObject().put("error", message == null ? "Could not describe this type" : message).toString();
        } catch (JSONException e) {
            return "{\"error\":\"Could not describe this type\"}";
        }
    }
}
