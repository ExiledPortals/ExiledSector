package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.effectsource.SkillTreeHullMod;

public final class NpcOpCostStats {

    private NpcOpCostStats() {
    }

    public static void refresh(ShipVariantAPI variant) {
        if (variant != null && variant.hasHullMod(SkillTreeHullMod.ID) && !variant.getPermaMods().contains(SkillTreeHullMod.ID)) {
            variant.removeMod(SkillTreeHullMod.ID);
            variant.addMod(SkillTreeHullMod.ID);
        }
    }
}
