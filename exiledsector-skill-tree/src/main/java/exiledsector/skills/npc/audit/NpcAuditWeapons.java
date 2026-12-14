package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class NpcAuditWeapons {

    static final float POINT_DEFENSE_PERCENTILE = 0.5f;
    static final String MODULE_SLOT_SEPARATOR = "/";
    private static Collection<NpcWeaponProfile> thresholdSource;
    private static float pointDefenseThreshold;

    private NpcAuditWeapons() {
    }

    static boolean isPointDefenseRole(WeaponSpecAPI weapon) {
        Set<AIHints> hints = weapon == null ? null : weapon.getAIHints();
        return hints != null && (hints.contains(AIHints.PD) || hints.contains(AIHints.PD_ONLY));
    }

    static boolean countsAsPointDefense(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = weapon == null ? null : NpcWeaponProfiles.of(weapon.getWeaponId());
        float score = profile == null ? 0f : profile.score(NpcWeaponAxis.POINT_DEFENSE);
        return score > 0f && score >= pointDefenseThreshold();
    }

    static boolean isFlak(WeaponSpecAPI weapon) {
        Set<AIHints> hints = weapon == null ? null : weapon.getAIHints();
        return hints != null && hints.contains(AIHints.ANTI_FTR) && !countsAsPointDefense(weapon);
    }

    static float pointDefenseThreshold() {
        Collection<NpcWeaponProfile> profiles = NpcWeaponProfiles.all();
        if (profiles != thresholdSource) {
            List<Float> scores = new ArrayList<>();
            for (NpcWeaponProfile profile : profiles) {
                float score = profile.score(NpcWeaponAxis.POINT_DEFENSE);
                if (score > 0f) {
                    scores.add(score);
                }
            }
            scores.sort(null);
            pointDefenseThreshold = scores.isEmpty() ? 0f : scores.get(Math.min(scores.size() - 1, (int) (scores.size() * POINT_DEFENSE_PERCENTILE)));
            thresholdSource = profiles;
        }
        return pointDefenseThreshold;
    }

    static Map<String, WeaponSpecAPI> mainWeaponsBySlot(ShipVariantAPI variant) {
        Map<String, WeaponSpecAPI> weaponsBySlot = new LinkedHashMap<>();
        if (variant == null || variant.getFittedWeaponSlots() == null) {
            return weaponsBySlot;
        }
        for (String slotId : variant.getFittedWeaponSlots().stream().sorted().toList()) {
            WeaponSpecAPI weapon = variant.getWeaponSpec(slotId);
            if (weapon != null) {
                weaponsBySlot.put(slotId, weapon);
            }
        }
        return weaponsBySlot;
    }

    static int filledMountsOutside(ShipVariantAPI variant, Collection<String> mainSlotIds) {
        return filledSlotIdsOutside(variant, mainSlotIds).size();
    }

    static List<String> filledSlotIdsOutside(ShipVariantAPI variant, Collection<String> mainSlotIds) {
        List<String> filledSlotIds = new ArrayList<>();
        for (String slotId : mainWeaponsBySlot(variant).keySet()) {
            if (!mainSlotIds.contains(slotId)) {
                filledSlotIds.add(slotId);
            }
        }
        if (variant != null && variant.getModuleSlots() != null) {
            for (String moduleSlotId : variant.getModuleSlots().stream().sorted().toList()) {
                for (String slotId : mainWeaponsBySlot(variant.getModuleVariant(moduleSlotId)).keySet()) {
                    filledSlotIds.add(moduleSlotId + MODULE_SLOT_SEPARATOR + slotId);
                }
            }
        }
        return filledSlotIds;
    }

    static List<WeaponSpecAPI> moduleWeapons(ShipVariantAPI variant) {
        List<WeaponSpecAPI> weapons = new ArrayList<>();
        if (variant == null || variant.getModuleSlots() == null) {
            return weapons;
        }
        for (String moduleSlotId : variant.getModuleSlots()) {
            weapons.addAll(mainWeaponsBySlot(variant.getModuleVariant(moduleSlotId)).values());
        }
        return weapons;
    }

    static int interceptorWings(ShipVariantAPI variant) {
        int wingSlots = variant == null || variant.getWings() == null ? 0 : variant.getWings().size();
        int interceptors = 0;
        for (int wingIndex = 0; wingIndex < wingSlots; wingIndex++) {
            FighterWingSpecAPI wing = variant.getWing(wingIndex);
            if (wing != null && wing.getRole() == WingRole.INTERCEPTOR) {
                interceptors++;
            }
        }
        return interceptors;
    }
}
