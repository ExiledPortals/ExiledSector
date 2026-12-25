package exiledsector.skills.template;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.NodeEntry;
import exiledsector.skills.shiptree.NodeReplacements;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TemplateCodec {

    static final int VERSION = 1;

    private TemplateCodec() {
    }

    public static JSONObject toJson(SkillTreeTemplate template) {
        JSONArray encodedSteps = new JSONArray();
        for (TemplateStep step : template.steps()) {
            encodedSteps.put(new NodeEntry(step.nodeId(), step.optionTypeId()).format());
        }
        try {
            JSONObject templateJson = new JSONObject();
            templateJson.put("v", VERSION);
            templateJson.put("id", template.id());
            templateJson.put("name", template.name());
            templateJson.put("root", template.rootNodeId());
            if (template.hullSize() != null) {
                templateJson.put("hull", template.hullSize().name());
            }
            templateJson.put("steps", encodedSteps);
            if (!template.anchorsBySocket().isEmpty()) {
                templateJson.put("anchors", new JSONObject(template.anchorsBySocket()));
            }
            if (!template.integrationMarks().isEmpty()) {
                templateJson.put("integrate", new JSONArray(template.integrationMarks()));
            }
            return templateJson;
        } catch (JSONException e) {
            throw new IllegalArgumentException("Template " + template.id() + " could not be encoded", e);
        }
    }

    public static SkillTreeTemplate decode(String encodedTemplate) {
        if (encodedTemplate == null) {
            return null;
        }
        try {
            return fromJson(new JSONObject(encodedTemplate));
        } catch (JSONException e) {
            return null;
        }
    }

    public static SkillTreeTemplate fromJson(JSONObject templateJson) {
        if (templateJson == null) {
            return null;
        }
        String templateId = templateJson.optString("id", null);
        String templateName = templateJson.optString("name", null);
        String rootNodeId = templateJson.optString("root", null);
        if (isBlank(templateId) || isBlank(templateName) || isBlank(rootNodeId)) {
            return null;
        }
        return new SkillTreeTemplate(templateId, templateName, NodeReplacements.current(rootNodeId), parseHullSize(templateJson.optString("hull", null)), parseSteps(templateJson.optJSONArray("steps")),
                parseAnchors(templateJson.optJSONObject("anchors")), parseIntegrationMarks(templateJson.optJSONArray("integrate")));
    }

    private static Set<String> parseIntegrationMarks(JSONArray marksArray) {
        Set<String> integrationMarks = new LinkedHashSet<>();
        if (marksArray == null) {
            return integrationMarks;
        }
        for (int i = 0; i < marksArray.length(); i++) {
            String nodeId = marksArray.optString(i, "").trim();
            if (!nodeId.isEmpty()) {
                integrationMarks.add(NodeReplacements.current(nodeId));
            }
        }
        return integrationMarks;
    }

    private static Map<String, String> parseAnchors(JSONObject anchorsJson) {
        Map<String, String> anchorsBySocket = new HashMap<>();
        if (anchorsJson == null) {
            return anchorsBySocket;
        }
        Iterator<?> socketIds = anchorsJson.keys();
        while (socketIds.hasNext()) {
            String socketId = String.valueOf(socketIds.next());
            String anchorDefinitionId = anchorsJson.optString(socketId, "").trim();
            String currentSocketId = NodeReplacements.current(socketId);
            if (!socketId.isBlank() && !anchorDefinitionId.isEmpty() && holdsAnchors(currentSocketId)) {
                anchorsBySocket.put(currentSocketId, anchorDefinitionId);
            }
        }
        return anchorsBySocket;
    }

    private static boolean holdsAnchors(String socketId) {
        SkillNode socket = SkillTree.get(socketId);
        return socket == null || socket.getType().getTier() == SkillTier.STABLE_LOCATION;
    }

    private static HullSize parseHullSize(String hullSizeName) {
        if (hullSizeName == null) {
            return null;
        }
        try {
            return HullSize.valueOf(hullSizeName);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static List<TemplateStep> parseSteps(JSONArray stepsArray) {
        List<TemplateStep> steps = new ArrayList<>();
        if (stepsArray == null) {
            return steps;
        }
        for (int i = 0; i < stepsArray.length(); i++) {
            String entry = stepsArray.optString(i, "").trim();
            if (entry.isEmpty()) {
                continue;
            }
            NodeEntry nodeEntry = NodeEntry.parse(entry);
            if (nodeEntry != null) {
                steps.add(new TemplateStep(nodeEntry.nodeId(), nodeEntry.optionId()));
            }
        }
        return steps;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
