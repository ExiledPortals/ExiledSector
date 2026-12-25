package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effectsource.ModuleParents;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.ui.refit.UiReflection;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Map;

final class ShipStatsDump {

    private static final String GETTER_PREFIX = "get";
    static final String DYNAMIC_PREFIX = "dynamic:";

    private ShipStatsDump() {
    }

    static JSONObject of(ShipAPI ship) throws Throwable {
        JSONObject modifiedStats = new JSONObject();
        MutableShipStatsAPI stats = ship.getMutableStats();
        for (String getter : UiReflection.noArgMethodNamesReturning(MutableShipStatsAPI.class, MutableStat.class)) {
            if (UiReflection.call(stats, getter) instanceof MutableStat stat && !stat.isUnmodified()) {
                modifiedStats.put(statName(getter), statJson(stat));
            }
        }
        for (String getter : UiReflection.noArgMethodNamesReturning(MutableShipStatsAPI.class, StatBonus.class)) {
            if (UiReflection.call(stats, getter) instanceof StatBonus bonus && !bonus.isUnmodified()) {
                modifiedStats.put(statName(getter), bonusJson(bonus));
            }
        }
        for (Map.Entry<String, MutableStat> dynamicStat : stats.getDynamic().getStats().entrySet()) {
            if (!dynamicStat.getValue().isUnmodified()) {
                modifiedStats.put(DYNAMIC_PREFIX + dynamicStat.getKey(), statJson(dynamicStat.getValue()));
            }
        }
        for (Map.Entry<String, StatBonus> dynamicMod : stats.getDynamic().getMods().entrySet()) {
            if (!dynamicMod.getValue().isUnmodified()) {
                modifiedStats.put(DYNAMIC_PREFIX + dynamicMod.getKey(), bonusJson(dynamicMod.getValue()));
            }
        }
        return new JSONObject()
                .put("ship", CombatShips.describe(ship))
                .put("hullSize", String.valueOf(ship.getHullSize()))
                .put("side", ship.getOwner())
                .put("hitpoints", ship.getHitpoints())
                .put("maxHitpoints", ship.getMaxHitpoints())
                .put("armorRating", ship.getArmorGrid().getArmorRating())
                .put("flux", ship.getFluxTracker().getCurrFlux())
                .put("maxFlux", ship.getFluxTracker().getMaxFlux())
                .put("combatReadiness", ship.getCurrentCR())
                .put("hullMods", new JSONArray(ship.getVariant().getHullMods()))
                .put("affinity", affinity(ship))
                .put("variantTags", new JSONArray(ship.getVariant().getTags()))
                .put("memberId", ship.getFleetMember() == null ? JSONObject.NULL : ship.getFleetMember().getId())
                .put("gameState", String.valueOf(Global.getCurrentState()))
                .put("moduleParentFound", ModuleParents.find(ship.getFleetMember(), ship.getVariant()) != null)
                .put("memberHasFleetData", ship.getFleetMember() != null && ship.getFleetMember().getFleetData() != null)
                .put("parentShip", ship.getParentStation() == null ? JSONObject.NULL : CombatShips.describe(ship.getParentStation())
                        + " member " + (ship.getParentStation().getFleetMember() == null ? null : ship.getParentStation().getFleetMember().getId()))
                .put("modifiedStatCount", modifiedStats.length())
                .put("modifiedStats", modifiedStats);
    }

    private static JSONObject affinity(ShipAPI ship) throws JSONException {
        JSONObject affinity = new JSONObject();
        FleetMemberAPI member = ship.getFleetMember();
        ShipVariantAPI variant = ship.getVariant();
        ShipSkillData shipData = ShipRecords.resolve(member, variant);
        if (shipData != null) {
            for (Map.Entry<SkillEffect, Float> total : SkillTreeHullMod.affinityTotals(shipData, member, variant).entrySet()) {
                affinity.put(total.getKey().name(), total.getValue());
            }
        }
        return affinity;
    }

    static String statName(String getter) {
        String name = getter.startsWith(GETTER_PREFIX) ? getter.substring(GETTER_PREFIX.length()) : getter;
        return name.isEmpty() ? getter : Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }

    static JSONObject statJson(MutableStat stat) throws JSONException {
        return new JSONObject().put("base", stat.getBaseValue()).put("modified", stat.getModifiedValue())
                .put("flat", mods(stat.getFlatMods())).put("percent", mods(stat.getPercentMods())).put("mult", mods(stat.getMultMods()));
    }

    static JSONObject bonusJson(StatBonus bonus) throws JSONException {
        return new JSONObject().put("flatTotal", bonus.getFlatBonus()).put("percentTotal", bonus.getPercentMod()).put("multTotal", bonus.getMult())
                .put("flat", mods(bonus.getFlatBonuses())).put("percent", mods(bonus.getPercentBonuses())).put("mult", mods(bonus.getMultBonuses()));
    }

    private static JSONObject mods(Map<String, MutableStat.StatMod> modsBySource) throws JSONException {
        JSONObject json = new JSONObject();
        for (Map.Entry<String, MutableStat.StatMod> entry : modsBySource.entrySet()) {
            MutableStat.StatMod mod = entry.getValue();
            json.put(entry.getKey(), mod.getDesc() == null ? (Object) mod.getValue() : new JSONObject().put("value", mod.getValue()).put("desc", mod.getDesc()));
        }
        return json;
    }
}
