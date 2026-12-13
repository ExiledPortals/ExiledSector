package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcWeaponShare;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class NpcWeaponProfiles {

    private static Map<String, NpcWeaponProfile> cachedProfilesByWeaponId;

    private NpcWeaponProfiles() {
    }

    public static NpcWeaponProfile of(String weaponId) {
        return weaponId == null ? null : profilesByWeaponId().get(weaponId);
    }

    public static NpcWeaponFamily familyOf(String weaponId) {
        NpcWeaponProfile profile = of(weaponId);
        return profile == null ? null : profile.family();
    }

    public static Collection<NpcWeaponProfile> all() {
        return profilesByWeaponId().values();
    }

    public static NpcLoadoutProfile loadoutOf(ShipVariantAPI variant) {
        return loadoutOf(variant, profile -> true);
    }

    public static NpcLoadoutProfile loadoutOf(ShipVariantAPI variant, Predicate<NpcWeaponProfile> counted) {
        List<String> hullWeaponIds = new ArrayList<>();
        addFittedWeaponIds(hullWeaponIds, variant);
        return loadoutOf(hullWeaponIds, counted);
    }

    public static List<String> fittedWeaponIds(ShipVariantAPI variant) {
        List<String> weaponIds = new ArrayList<>();
        addFittedWeaponIds(weaponIds, variant);
        if (variant != null && variant.getModuleSlots() != null) {
            for (String moduleSlotId : variant.getModuleSlots()) {
                addFittedWeaponIds(weaponIds, variant.getModuleVariant(moduleSlotId));
            }
        }
        return weaponIds;
    }

    private static void addFittedWeaponIds(List<String> weaponIds, ShipVariantAPI variant) {
        if (variant == null || variant.getFittedWeaponSlots() == null) {
            return;
        }
        for (String slotId : variant.getFittedWeaponSlots()) {
            WeaponSpecAPI spec = variant.getWeaponSpec(slotId);
            if (spec != null) {
                weaponIds.add(spec.getWeaponId());
            }
        }
    }

    public static NpcLoadoutProfile loadoutOf(Collection<String> fittedWeaponIds, Predicate<NpcWeaponProfile> counted) {
        if (fittedWeaponIds.isEmpty()) {
            return NpcLoadoutProfile.NONE;
        }
        NpcRoleProfile mountWeightedScores = NpcRoleProfile.NONE;
        float countedMountWeight = 0f;
        float totalMountWeight = 0f;
        for (String weaponId : fittedWeaponIds) {
            NpcWeaponProfile profile = of(weaponId);
            if (profile == null) {
                continue;
            }
            float mountWeight = NpcWeaponShare.mountWeight(profile.size());
            totalMountWeight += mountWeight;
            if (counted.test(profile)) {
                countedMountWeight += mountWeight;
                mountWeightedScores = mountWeightedScores.plus(profile.scores().scaled(mountWeight));
            }
        }
        return new NpcLoadoutProfile(mountWeightedScores, countedMountWeight, totalMountWeight);
    }

    public static void clearCache() {
        cachedProfilesByWeaponId = null;
    }

    private static Map<String, NpcWeaponProfile> profilesByWeaponId() {
        if (cachedProfilesByWeaponId == null) {
            SettingsAPI settings = Global.getSettings();
            cachedProfilesByWeaponId = NpcWeaponProfiler.profile(settings.getAllWeaponSpecs(), NpcWeaponOverrides::overrideFor,
                    NpcFighterOnlyWeapons.of(settings));
        }
        return cachedProfilesByWeaponId;
    }
}
