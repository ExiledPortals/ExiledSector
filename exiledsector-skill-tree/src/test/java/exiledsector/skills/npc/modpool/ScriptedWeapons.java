package exiledsector.skills.npc.modpool;

import org.json.JSONObject;

import java.util.List;

public final class ScriptedWeapons {

    private static final List<String> EFFECT_PLUGIN_KEYS = List.of("everyFrameEffect", "onFireEffect", "onHitEffect", "beamEffect");

    private ScriptedWeapons() {
    }

    public static boolean scripted(JSONObject weaponFile, JSONObject projectileFile) {
        return hasEffectPlugin(weaponFile) || hasEffectPlugin(projectileFile);
    }

    private static boolean hasEffectPlugin(JSONObject file) {
        if (file == null) {
            return false;
        }
        for (String key : EFFECT_PLUGIN_KEYS) {
            if (!file.optString(key).isBlank()) {
                return true;
            }
        }
        return false;
    }
}
