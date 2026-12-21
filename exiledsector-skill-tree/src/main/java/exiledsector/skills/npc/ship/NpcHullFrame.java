package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.util.ListMap;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.tags.ShipProfile;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record NpcHullFrame(boolean carrierHint, boolean combatHint, int fighterBays, boolean stockSafetyOverrides,
                           Map<WeaponType, Float> slotWeightByType, int convertedHangarBays) {

    private static final Map<String, Boolean> STOCK_SAFETY_OVERRIDES_BY_HULL = new HashMap<>();
    private static final Set<WeaponType> NOT_MOUNTS = EnumSet.of(WeaponType.DECORATIVE, WeaponType.SYSTEM, WeaponType.STATION_MODULE,
            WeaponType.LAUNCH_BAY);

    public NpcHullFrame {
        slotWeightByType = slotWeightByType == null || slotWeightByType.isEmpty() ? Map.of() : Map.copyOf(slotWeightByType);
    }

    public NpcHullFrame(boolean carrierHint, boolean combatHint, int fighterBays, boolean stockSafetyOverrides) {
        this(carrierHint, combatHint, fighterBays, stockSafetyOverrides, Map.of());
    }

    public NpcHullFrame(boolean carrierHint, boolean combatHint, int fighterBays, boolean stockSafetyOverrides,
                        Map<WeaponType, Float> slotWeightByType) {
        this(carrierHint, combatHint, fighterBays, stockSafetyOverrides, slotWeightByType, 0);
    }

    public int carrierBays() {
        return Math.max(0, fighterBays - convertedHangarBays);
    }

    public static NpcHullFrame of(ShipProfile profile) {
        return new NpcHullFrame(false, false, profile == null ? 0 : profile.fighterBays(), false);
    }

    public float hullMountWeight() {
        float weight = 0f;
        for (float slotWeight : slotWeightByType.values()) {
            weight += slotWeight;
        }
        return weight;
    }

    public float slotWeight(WeaponType slotType) {
        return slotWeightByType.getOrDefault(slotType, 0f);
    }

    public static NpcHullFrame of(FleetMemberAPI member, ShipProfile profile) {
        ShipHullSpecAPI hullSpec = member.getHullSpec();
        Set<ShipTypeHints> hints = hullSpec == null ? null : hullSpec.getHints();
        boolean carrierHint = hints != null && hints.contains(ShipTypeHints.CARRIER);
        boolean combatHint = hints != null && hints.contains(ShipTypeHints.COMBAT);
        int fighterBays = profile.station() ? profile.fighterBays() : profile.fighterBays() + moduleFighterBays(member.getVariant());
        Map<WeaponType, Float> slotWeightByType = slotWeightsOf(hullSpec);
        if (!profile.station()) {
            addModuleSlotWeights(slotWeightByType, member.getVariant());
        }
        int convertedHangarBays = NpcConvertedHangar.carries(member.getVariant()) && hullSpec != null
                ? Math.max(0, profile.fighterBays() - hullSpec.getFighterBays()) : 0;
        return new NpcHullFrame(carrierHint, combatHint, fighterBays, stockVariantsMostlyCarrySafetyOverrides(hullSpec), slotWeightByType,
                convertedHangarBays);
    }

    private static void addModuleSlotWeights(Map<WeaponType, Float> slotWeightByType, ShipVariantAPI variant) {
        if (variant == null || variant.getModuleSlots() == null) {
            return;
        }
        for (String moduleSlotId : variant.getModuleSlots()) {
            ShipVariantAPI moduleVariant = variant.getModuleVariant(moduleSlotId);
            if (moduleVariant != null) {
                addSlotWeights(slotWeightByType, moduleVariant.getHullSpec());
            }
        }
    }

    public static Map<WeaponType, Float> slotWeightsOf(ShipHullSpecAPI hullSpec) {
        Map<WeaponType, Float> slotWeightByType = new EnumMap<>(WeaponType.class);
        addSlotWeights(slotWeightByType, hullSpec);
        return slotWeightByType;
    }

    private static void addSlotWeights(Map<WeaponType, Float> slotWeightByType, ShipHullSpecAPI hullSpec) {
        List<WeaponSlotAPI> slots = hullSpec == null ? null : hullSpec.getAllWeaponSlotsCopy();
        if (slots == null) {
            return;
        }
        for (WeaponSlotAPI slot : slots) {
            WeaponType slotType = slot.getWeaponType();
            if (slotType != null && !NOT_MOUNTS.contains(slotType) && !slot.isDecorative() && !slot.isSystemSlot() && !slot.isStationModule()) {
                slotWeightByType.merge(slotType, NpcWeaponShare.mountWeight(slot.getSlotSize()), Float::sum);
            }
        }
    }

    private static int moduleFighterBays(ShipVariantAPI variant) {
        if (variant == null || variant.getModuleSlots() == null) {
            return 0;
        }
        int moduleBays = 0;
        for (String moduleSlotId : variant.getModuleSlots()) {
            ShipVariantAPI moduleVariant = variant.getModuleVariant(moduleSlotId);
            if (moduleVariant != null && moduleVariant.getHullSpec() != null) {
                moduleBays += moduleVariant.getHullSpec().getFighterBays();
            }
        }
        return moduleBays;
    }

    public static boolean stockVariantsMostlyCarrySafetyOverrides(ShipHullSpecAPI hullSpec) {
        SettingsAPI settings = Global.getSettings();
        if (hullSpec == null || settings == null) {
            return false;
        }
        return STOCK_SAFETY_OVERRIDES_BY_HULL.computeIfAbsent(hullSpec.getHullId(), hullId -> mostCarrySafetyOverrides(settings, hullSpec));
    }

    private static boolean mostCarrySafetyOverrides(SettingsAPI settings, ShipHullSpecAPI hullSpec) {
        List<String> variantIds = stockVariantIds(settings, hullSpec);
        if (variantIds == null || variantIds.isEmpty()) {
            return false;
        }
        int carrying = 0;
        int counted = 0;
        for (String variantId : variantIds) {
            ShipVariantAPI stockVariant = settings.doesVariantExist(variantId) ? settings.getVariant(variantId) : null;
            if (stockVariant != null) {
                counted++;
                if (stockVariant.hasHullMod(HullMods.SAFETYOVERRIDES)) {
                    carrying++;
                }
            }
        }
        return counted > 0 && carrying * 2 > counted;
    }

    private static List<String> stockVariantIds(SettingsAPI settings, ShipHullSpecAPI hullSpec) {
        ListMap<String> variantIdsByHull = settings.getHullIdToVariantListMap();
        if (variantIdsByHull == null) {
            return List.of();
        }
        List<String> variantIds = variantIdsByHull.get(hullSpec.getHullId());
        if ((variantIds == null || variantIds.isEmpty()) && hullSpec.getBaseHullId() != null) {
            variantIds = variantIdsByHull.get(hullSpec.getBaseHullId());
        }
        return variantIds;
    }
}
