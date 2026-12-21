package exiledsector.skills.npc.combat;

import exiledsector.skills.npc.inflate.VanillaShipData;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.officer.NpcOfficerSkills;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public final class VanillaNames {

    private static final String SKILL_DATA_PATH = "characters/skills/skill_data.csv";

    private final VanillaCombatData combatData;
    private final Map<String, String> hullNames;
    private final Map<String, String> weaponNames;
    private final Map<String, String> factionNames;
    private final Map<String, String> officerSkillNames;

    private VanillaNames(VanillaCombatData combatData, Map<String, String> hullNames, Map<String, String> weaponNames,
                         Map<String, String> factionNames, Map<String, String> officerSkillNames) {
        this.combatData = combatData;
        this.hullNames = hullNames;
        this.weaponNames = weaponNames;
        this.factionNames = factionNames;
        this.officerSkillNames = officerSkillNames;
    }

    public static VanillaNames load(VanillaCombatData combatData) throws IOException, JSONException {
        GameContent content = GameContent.current();
        Map<String, String> hullNames = new HashMap<>();
        for (Map<String, String> row : content.csvRows(VanillaShipData.SHIP_DATA_PATH)) {
            String hullId = row.getOrDefault("id", "").trim();
            hullNames.put(hullId, row.getOrDefault("name", hullId).trim());
        }
        for (Path skinFile : content.files(VanillaShipData.SKINS_PATH, ".skin", true)) {
            JSONObject skin = content.json(skinFile);
            if (skin != null) {
                String skinHullId = skin.optString("skinHullId");
                hullNames.putIfAbsent(skinHullId, skin.optString("hullName", hullNames.getOrDefault(skin.optString("baseHullId"), skinHullId)));
            }
        }
        Map<String, String> weaponNames = new HashMap<>();
        for (Map<String, String> row : content.csvRows(VanillaWeaponData.WEAPON_DATA_PATH)) {
            weaponNames.put(row.getOrDefault("id", "").trim(), row.getOrDefault("name", "").trim());
        }
        Map<String, String> factionNames = new TreeMap<>();
        for (JSONObject faction : content.factions()) {
            String factionId = faction.optString("id");
            factionNames.put(factionId, faction.optString("displayName", factionId));
        }
        Map<String, String> officerSkillNames = new TreeMap<>();
        for (Map<String, String> row : content.csvRows(SKILL_DATA_PATH)) {
            String skillId = row.getOrDefault("id", "").trim();
            if (NpcOfficerSkills.MANAGED_SKILL_IDS.contains(skillId)) {
                officerSkillNames.put(skillId, row.getOrDefault("name", skillId).trim());
            }
        }
        return new VanillaNames(combatData, hullNames, weaponNames, factionNames, officerSkillNames);
    }

    public String hullName(String hullId) {
        return hullNames.getOrDefault(hullId, hullId);
    }

    public String weaponName(String weaponId) {
        String name = weaponNames.get(weaponId);
        return name == null || name.isEmpty() ? weaponId : name;
    }

    public String wingName(String wingId) {
        VanillaCombatData.WingRow wing = combatData.wing(wingId);
        return wing == null ? wingId : hullNames.getOrDefault(combatData.variantHull(wing.variantId()), wingId);
    }

    public Map<String, String> factionNames() {
        return factionNames;
    }

    public Map<String, String> officerSkillNames() {
        return officerSkillNames;
    }

    public String officerSkillName(String skillId) {
        return officerSkillNames.getOrDefault(skillId, skillId);
    }
}
