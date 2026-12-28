package exiledsector.skills.npc.identity;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.defense.LowBaseArmorBonus;

public final class NpcCriticalPointArmor {

    public static final String TYPE_ID = "nskr_criticalArmor";
    public static final String HEAVY_ARMOR_TYPE_ID = "heavy_armor";

    private NpcCriticalPointArmor() {
    }

    public static boolean beatsHeavyArmor(ShipHullSpecAPI hullSpec) {
        return armorFrom(TYPE_ID, hullSpec) > armorFrom(HEAVY_ARMOR_TYPE_ID, hullSpec);
    }

    private static float armorFrom(String typeId, ShipHullSpecAPI hullSpec) {
        SkillType type = SkillTree.getType(typeId);
        if (type == null) {
            return 0f;
        }
        HullSize hullSize = hullSpec.getHullSize();
        float armor = 0f;
        for (SkillTypeEffect typeEffect : type.effectsFor(hullSize)) {
            if (typeEffect.effect() == DefenseSkillEffect.ARMOR_FLAT) {
                armor += typeEffect.magnitude();
            } else if (typeEffect.effect() == DefenseSkillEffect.ARMOR_FLAT_FOR_LOW_BASE_ARMOR) {
                armor += typeEffect.magnitude() * LowBaseArmorBonus.bonus(hullSize, hullSpec.getArmorRating());
            }
        }
        return armor;
    }
}
