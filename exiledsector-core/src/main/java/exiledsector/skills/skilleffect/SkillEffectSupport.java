package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.HullModSpecAPI;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

public final class SkillEffectSupport {

    public static final int MAX_COUNTED_DMODS = 5;
    static final String COMBAT_DMOD_EFFECT_MULT = "exiledSector_nonLogisticsDModEffectMult";
    static final String LOGISTICS_DMOD_EFFECT_MULT = "exiledSector_logisticsDModEffectMult";
    static final String LOGISTICS_COPY_PREFIX = "exiledSector_logisticsDModCopy_";
    private static final String COPY_SCALE_ID = "exiledSector_logisticsDModCopyScale";
    private static final float MIN_EFFECT_MULT = 0.0001f;
    static final float MIN_INVERTED_MULT = 0.01f;

    private SkillEffectSupport() {
    }

    public static void applyMult(MutableStat stat, String modId, float magnitude) {
        stat.modifyMult(modId, multFrom(magnitude));
    }

    public static void applyMult(StatBonus stat, String modId, float magnitude) {
        stat.modifyMult(modId, multFrom(magnitude));
    }

    public static float multFrom(float magnitude) {
        return 1f + magnitude / 100f;
    }

    public static float magnitudeFrom(float mult) {
        return (mult - 1f) * 100f;
    }

    public static float reductionMult(float percent) {
        return Math.max(0f, 1f - percent / 100f);
    }

    public static float inverseMultFrom(float magnitude) {
        return 1f / Math.max(multFrom(magnitude), MIN_INVERTED_MULT);
    }

    public static <T> T ensureListener(ShipAPI ship, Class<T> listenerType, Function<ShipAPI, ? extends T> listenerFactory) {
        List<T> existing = ship.getListeners(listenerType);
        if (existing != null && !existing.isEmpty()) {
            return existing.get(0);
        }
        T created = listenerFactory.apply(ship);
        ship.addListener(created);
        return created;
    }

    public static <T> T existingEngineListener(Class<T> listenerType) {
        CombatEngineAPI engine = Global.getCombatEngine();
        CombatListenerManagerAPI manager = engine == null ? null : engine.getListenerManager();
        List<T> existing = manager == null ? List.of() : manager.getListeners(listenerType);
        return existing.isEmpty() ? null : existing.get(0);
    }

    public static <T> T ensureEngineListener(Class<T> listenerType, Supplier<? extends T> listenerFactory) {
        T existing = existingEngineListener(listenerType);
        if (existing != null) {
            return existing;
        }
        T created = listenerFactory.get();
        Global.getCombatEngine().getListenerManager().addListener(created);
        return created;
    }

    public static float compoundMultPerDMod(MutableShipStatsAPI stats, float magnitudePerDMod) {
        return (float) Math.pow(multFrom(magnitudePerDMod), countedDMods(stats.getVariant()));
    }

    public static int countedDMods(ShipVariantAPI variant) {
        return Math.min(dModSpecs(variant).size(), MAX_COUNTED_DMODS);
    }

    public static boolean hasDMods(ShipVariantAPI variant) {
        return !dModSpecs(variant).isEmpty();
    }

    public static void applyDModEffectMult(MutableShipStatsAPI stats, String modId, float magnitude) {
        applyMult(stats.getDynamic().getStat(Stats.DMOD_EFFECT_MULT), modId, magnitude);
        reapplyDMods(stats);
        refreshLogisticsDModCopies(stats);
    }

    public static void applyNonLogisticsDModEffectMult(MutableShipStatsAPI stats, String modId, float magnitude) {
        applyMult(stats.getDynamic().getStat(Stats.DMOD_EFFECT_MULT), modId, magnitude);
        applyMult(stats.getDynamic().getStat(COMBAT_DMOD_EFFECT_MULT), modId, magnitude);
        reapplyDMods(stats);
        refreshLogisticsDModCopies(stats);
    }

    public static void applyLogisticsDModEffectMult(MutableShipStatsAPI stats, String modId, float magnitude) {
        applyMult(stats.getDynamic().getStat(LOGISTICS_DMOD_EFFECT_MULT), modId, magnitude);
        refreshLogisticsDModCopies(stats);
    }

    private static void reapplyDMods(MutableShipStatsAPI stats) {
        ShipVariantAPI variant = stats.getVariant();
        for (HullModSpecAPI spec : dModSpecs(variant)) {
            if (spec.getEffect() != null) {
                spec.getEffect().applyEffectsBeforeShipCreation(variant.getHullSize(), stats, spec.getId());
            }
        }
    }

    private static void refreshLogisticsDModCopies(MutableShipStatsAPI stats) {
        float nonLogisticsMult = stats.getDynamic().getValue(COMBAT_DMOD_EFFECT_MULT);
        float logisticsMult = stats.getDynamic().getValue(LOGISTICS_DMOD_EFFECT_MULT);
        MutableStat sharedEffect = stats.getDynamic().getStat(Stats.DMOD_EFFECT_MULT);
        float sharedValue = sharedEffect.getModifiedValue();
        boolean copiesNeeded = nonLogisticsMult > MIN_EFFECT_MULT && sharedValue > MIN_EFFECT_MULT
                && Math.abs(logisticsMult - nonLogisticsMult) >= MIN_EFFECT_MULT;
        float copyScale = copiesNeeded ? (logisticsMult - nonLogisticsMult) / nonLogisticsMult : 0f;
        ShipVariantAPI variant = stats.getVariant();
        for (HullModSpecAPI spec : dModSpecs(variant)) {
            if (spec.getEffect() == null || !CsvIdList.LOGISTICS_DMODS.contains(spec.getId())) {
                continue;
            }
            String copyId = LOGISTICS_COPY_PREFIX + spec.getId();
            sharedEffect.modifyMult(COPY_SCALE_ID, copyScale);
            spec.getEffect().applyEffectsBeforeShipCreation(variant.getHullSize(), stats, copyId);
            sharedEffect.unmodifyMult(COPY_SCALE_ID);
            stats.getSuppliesToRecover().unmodifyMult(copyId);
            stats.getSuppliesPerMonth().unmodifyMult(copyId);
            stats.getMaxBurnLevel().unmodifyFlat(copyId);
        }
    }

    private static List<HullModSpecAPI> dModSpecs(ShipVariantAPI variant) {
        List<HullModSpecAPI> specs = new ArrayList<>();
        if (variant == null) {
            return specs;
        }
        for (String hullModId : variant.getHullMods()) {
            HullModSpecAPI spec = Global.getSettings().getHullModSpec(hullModId);
            if (spec != null && spec.hasTag(Tags.HULLMOD_DMOD)) {
                specs.add(spec);
            }
        }
        return specs;
    }
}
