package exiledsector.skills.skilleffect.aura;

import exiledsector.ProjectFiles;
import exiledsector.skills.skilleffect.SkillEffect;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AuraNodeRulesTest {

    private static final String SKILL_TYPES_FILE = "data/skilltrees/skill_types.json";
    private static final String EFFECT_KEY = "effect";
    private static final String INTEGRATED_KEY = "integrated";
    private static final Map<String, Aura> AURA_BY_EFFECT_NAME = auraByEffectName();

    private static Map<String, Aura> auraByEffectName() {
        Map<String, Aura> auraByName = new HashMap<>();
        for (Aura aura : Aura.values()) {
            for (SkillEffect mainEffect : aura.mainEffects()) {
                auraByName.put(mainEffect.name(), aura);
            }
        }
        return auraByName;
    }

    @Test
    void integratingANodeNeverAddsAReservingAura() throws Exception {
        List<String> offenders = new ArrayList<>();
        for (JSONObject skillType : skillTypes()) {
            JSONObject integrated = skillType.optJSONObject(INTEGRATED_KEY);
            if (integrated == null) {
                continue;
            }
            Set<Aura> added = reservingAurasIn(integrated);
            added.removeAll(reservingAurasIn(withoutIntegrated(skillType)));
            if (!added.isEmpty()) {
                offenders.add(skillType.getString("id") + " " + added);
            }
        }

        assertEquals(List.of(), offenders);
    }

    @Test
    void aNodeMatchingAHullModCarriesNoReservingAura() throws Exception {
        List<String> offenders = new ArrayList<>();
        for (JSONObject skillType : skillTypes()) {
            boolean matchesHullMod = skillType.has("vanillaHullMod") || skillType.optJSONArray("phantomHullMods") != null;
            if (matchesHullMod && !reservingAurasIn(skillType).isEmpty()) {
                offenders.add(skillType.getString("id"));
            }
        }

        assertEquals(List.of(), offenders);
    }

    private static List<JSONObject> skillTypes() throws Exception {
        JSONArray skillTypes = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(SKILL_TYPES_FILE)).getJSONArray("skillTypes");
        List<JSONObject> skillTypeList = new ArrayList<>();
        for (int index = 0; index < skillTypes.length(); index++) {
            skillTypeList.add(skillTypes.getJSONObject(index));
        }
        return skillTypeList;
    }

    private static JSONObject withoutIntegrated(JSONObject skillType) throws Exception {
        JSONObject baseSkillType = new JSONObject(skillType.toString());
        baseSkillType.remove(INTEGRATED_KEY);
        return baseSkillType;
    }

    private static Set<Aura> reservingAurasIn(Object json) throws Exception {
        Set<Aura> auras = EnumSet.noneOf(Aura.class);
        collectReservingAuras(json, auras);
        return auras;
    }

    private static void collectReservingAuras(Object json, Set<Aura> auras) throws Exception {
        if (json instanceof JSONArray array) {
            for (int index = 0; index < array.length(); index++) {
                collectReservingAuras(array.get(index), auras);
            }
        } else if (json instanceof JSONObject object) {
            Aura aura = AURA_BY_EFFECT_NAME.get(object.optString(EFFECT_KEY));
            if (aura != null && aura.reserves()) {
                auras.add(aura);
            }
            String[] keys = JSONObject.getNames(object);
            for (String key : keys == null ? new String[0] : keys) {
                collectReservingAuras(object.get(key), auras);
            }
        }
    }
}
