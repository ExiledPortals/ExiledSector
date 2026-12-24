package exiledsector.officers;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.i18n.I18n;
import exiledsector.i18n.SpecLocalisation;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class OfficerSkills {

    public static final String DATA_PATH = ExiledSector.configPath("officer_skills.csv");
    private static final String EFFECT_SEPARATOR = ":";
    private static final Logger LOG = Logger.getLogger(OfficerSkills.class);
    private static final CsvTable<Map<String, OfficerSkill>> SKILLS = new CsvTable<>(DATA_PATH, "id", LOG, Map.of(), OfficerSkills::parse);

    private OfficerSkills() {
    }

    public static void load() {
        SKILLS.load();
        I18n.forGameText(() -> SKILLS.get().keySet().forEach(SpecLocalisation::skill));
    }

    static List<String> register(JSONArray rows) throws JSONException {
        return SKILLS.register(rows);
    }

    public static Collection<OfficerSkill> all() {
        return SKILLS.get().values();
    }

    public static OfficerSkill skill(String skillId) {
        return skillId == null ? null : SKILLS.get().get(skillId);
    }

    public static boolean isOfficerSkill(String skillId) {
        return skill(skillId) != null;
    }

    private static Map<String, OfficerSkill> parse(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, OfficerSkill> skills = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, "id", (skillId, row) -> {
            List<SkillTypeEffect> baseEffects = effects(csv, skillId, row, "effects");
            List<SkillTypeEffect> eliteEffects = effects(csv, skillId, row, "elite_effects");
            if (baseEffects.isEmpty() && eliteEffects.isEmpty()) {
                csv.skipRow(skillId, "no effects");
                return;
            }
            skills.put(skillId, new OfficerSkill(skillId, baseEffects, eliteEffects));
        });
        return Collections.unmodifiableMap(skills);
    }

    private static List<SkillTypeEffect> effects(CsvRows csv, String skillId, JSONObject row, String column) {
        List<SkillTypeEffect> effects = new ArrayList<>();
        for (String entry : CsvRows.entries(ModCsv.text(row, column))) {
            SkillTypeEffect effect = effect(entry);
            if (effect == null) {
                csv.problem(skillId, column, entry);
            } else {
                effects.add(effect);
            }
        }
        return List.copyOf(effects);
    }

    static SkillTypeEffect effect(String entry) {
        String[] fields = entry.split(EFFECT_SEPARATOR);
        if (fields.length != 2) {
            return null;
        }
        float magnitude = CsvRows.numberOrNaN(fields[1].trim());
        if (Float.isNaN(magnitude) || Float.isInfinite(magnitude)) {
            return null;
        }
        try {
            return new SkillTypeEffect(SkillEffect.byName(fields[0].trim()), magnitude);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
