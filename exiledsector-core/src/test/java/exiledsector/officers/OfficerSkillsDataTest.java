package exiledsector.officers;

import exiledsector.ProjectFiles;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OfficerSkillsDataTest {

    private static final String SKILL_DATA = "data/characters/skills/skill_data.csv";
    private static final String BASE_SCRIPT = OfficerSkillDescription.Base.class.getName();
    private static final String ELITE_SCRIPT = OfficerSkillDescription.Elite.class.getName();

    private List<String> loadProblems;

    @BeforeEach
    void loadSkills() throws Exception {
        loadProblems = OfficerSkills.register(ProjectFiles.csvRows(OfficerSkills.DATA_PATH));
    }

    @Test
    void theSkillTableLoadsCleanly() {
        assertEquals(List.of(), loadProblems);
        assertEquals(7, OfficerSkills.all().size());
    }

    @Test
    void everySkillIsAnNpcOnlyCombatOfficerSkillThatVanillaNeverOffers() throws Exception {
        Map<String, JSONObject> rows = new HashMap<>();
        JSONArray skillData = ProjectFiles.csvRows(SKILL_DATA);
        for (int index = 0; index < skillData.length(); index++) {
            JSONObject row = skillData.getJSONObject(index);
            rows.put(row.optString("id").trim(), row);
        }
        List<String> violations = new ArrayList<>();
        for (OfficerSkill skill : OfficerSkills.all()) {
            JSONObject row = rows.get(skill.id());
            if (row == null) {
                violations.add(skill.id() + " has no skill_data.csv row");
                continue;
            }
            if (!"TRUE".equals(row.optString("combat officer").trim())) {
                violations.add(skill.id() + " is not a combat officer skill");
            }
            if (!List.of(row.optString("tags").split(",")).stream().map(String::trim).toList().contains("npc_only")) {
                violations.add(skill.id() + " is not tagged npc_only");
            }
            if (row.optString("icon").isBlank()) {
                violations.add(skill.id() + " has no icon");
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everySkillFileIsGovernedByCombatAndDescribedByOurScripts() throws Exception {
        List<String> violations = new ArrayList<>();
        for (OfficerSkill skill : OfficerSkills.all()) {
            Path skillFile = ProjectFiles.gameFile("data/characters/skills/" + skill.id() + ".skill");
            if (!Files.exists(skillFile)) {
                violations.add(skill.id() + " has no .skill file");
                continue;
            }
            JSONObject spec = ProjectFiles.readJson(skillFile);
            if (!skill.id().equals(spec.optString("id"))) {
                violations.add(skill.id() + " .skill id is " + spec.optString("id"));
            }
            if (!"combat".equals(spec.optString("governingAptitude"))) {
                violations.add(skill.id() + " is not governed by combat");
            }
            JSONArray groups = spec.getJSONArray("effectGroups");
            if (groups.length() != 2 || !scriptOf(groups.getJSONObject(0)).equals(BASE_SCRIPT)
                    || !scriptOf(groups.getJSONObject(1)).equals(ELITE_SCRIPT) || groups.getJSONObject(1).getInt("requiredSkillLevel") != 2) {
                violations.add(skill.id() + " does not have a base group and an elite group with our scripts");
            }
        }
        assertEquals(List.of(), violations);
    }

    private static String scriptOf(JSONObject group) throws Exception {
        return group.getJSONArray("effects").getJSONObject(0).getString("script");
    }

    @Test
    void theAgreedMagnitudesAreInTheTable() {
        assertEquals(List.of(effect("SOCKETED_HULL_ITEM_EFFECT_PERCENT", 20f)), OfficerSkills.skill("exiledSector_component_tuning").effectsAt(1f));
        assertEquals(List.of(effect("SOCKETED_HULL_ITEM_EFFECT_PERCENT", 33f)), OfficerSkills.skill("exiledSector_component_tuning").effectsAt(2f));
        assertEquals(List.of(effect("LOW_TECH_AFFINITY_FLAT", 50f), effect("LOW_TECH_AFFINITY_PERCENT", 10f)),
                OfficerSkills.skill("exiledSector_low_tech_expertise").effectsAt(2f));
        assertEquals(List.of(effect("FIGHTER_CRITICAL_STRIKE_CHANCE_FLAT", 8f), effect("STRIKECRAFT_GAIN_CRITICAL_STRIKE_BONUSES", 1f)),
                OfficerSkills.skill("exiledSector_wing_marksmanship").effectsAt(2f));
    }

    private static SkillTypeEffect effect(String name, float magnitude) {
        return new SkillTypeEffect(SkillEffect.byName(name), magnitude);
    }
}
