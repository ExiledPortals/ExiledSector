package exiledsector.tools;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ProjectFiles;
import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.charts.effect.ChartEffects;
import exiledsector.charts.tree.AtlasTreeData;
import exiledsector.charts.tree.AtlasTreeType;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.RolledLine;
import exiledsector.modifiers.ModifierEffects;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.TierGroup;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.HullModConflicts;
import exiledsector.skills.IntegratedNodes;
import exiledsector.skills.IntegrationLines;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.NodeDescription;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.loader.SkillTypeLoader;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import exiledsector.skills.tags.ModCredit;
import exiledsector.skills.tags.ThemeTagLine;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.ui.atlas.AtlasTreeNodeText;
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

    private String registeredTypesText;
    private final Map<String, String> registeredTableTexts = new HashMap<>();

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
        I18n.install(requestCatalogue);
        try {
            JSONObject response = describe(request);
            return response.put("keys", new JSONArray(requestCatalogue.requestedKeys()));
        } finally {
            I18n.install(previousCatalogue);
        }
    }

    private JSONObject describe(JSONObject request) throws JSONException {
        registerTables();
        JSONArray modifierLines = request.optJSONArray("modifierLines");
        if (modifierLines != null) {
            return describeModifierLines(modifierLines);
        }
        JSONObject atlasTypes = request.optJSONObject("atlasTypes");
        if (atlasTypes != null) {
            return describeEveryAtlasType(atlasTypes);
        }
        registerTypes(request.getJSONObject("types"));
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
        StyledText itemCostLine = SkillNode.describeItemCost(type.getItemCost(), null);
        List<DescriptionLine> effects = new ArrayList<>(description.effects().size() + 1);
        if (itemCostLine != null) {
            effects.add(new DescriptionLine(itemCostLine, false));
        }
        effects.addAll(description.effects());
        List<DescriptionLine> details = new ArrayList<>(description.details());
        addLine(details, ThemeTagLine.of(type.getTags()));
        ModCredit credit = SkillTree.modCredit(type.getId());
        addLine(details, credit == null ? null : credit.line());
        List<DescriptionLine> integration = choiceHint ? List.of() : IntegrationLines.preview(type, hullSize, unintegratedState());
        return new JSONObject()
                .put("title", type.getDisplayName())
                .put("flavour", type.getFlavourText() == null ? JSONObject.NULL : type.getFlavourText())
                .put("effects", markup(effects))
                .put("details", markup(details))
                .put("integration", markup(integration))
                .put("expandHint", Translation.text("ui.tooltip.expandHint"));
    }

    private static IntegrationLines.State unintegratedState() {
        return new IntegrationLines.State(false, IntegratedNodes.nextCost(new ShipSkillData()), false, IntegrationLines.TemplateMark.NONE);
    }

    private static void addLine(List<DescriptionLine> lines, StyledText text) {
        if (text != null) {
            lines.add(new DescriptionLine(text, false));
        }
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
            for (StyledText line : AtlasTreeNodeText.tooltipBody(type)) {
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
            ThemeTags.register(ProjectFiles.csvRowsOf(themeTagsCsv));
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
