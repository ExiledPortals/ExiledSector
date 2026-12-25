package exiledsector.charts.effect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.charts.ChartIds;
import exiledsector.effectsource.ModuleParents;
import exiledsector.effectsource.PlayerFleetStats;
import exiledsector.effectsource.SkillTreeHullMod;

import java.util.EnumMap;
import java.util.Map;

public final class ChartPlayerModifiers {

    public static final String MOD_ID = ChartIds.PREFIX + "fleet_conditions";

    private static Map<ChartFleetStat, Float> activeMults = Map.of();
    private static Map<ChartFleetStat, Float> lastSource = Map.of();
    private static ChartBattleRules battleRules = ChartBattleRules.NONE;

    private ChartPlayerModifiers() {
    }

    public static Map<ChartFleetStat, Float> active() {
        return activeMults;
    }

    public static boolean isActive() {
        return !activeMults.isEmpty() || battleRules.isActive();
    }

    public static ChartBattleRules battleRules() {
        return battleRules;
    }

    public static void setBattleRules(ChartBattleRules rules) {
        battleRules = rules;
    }

    public static float mult(ChartFleetStat stat) {
        return activeMults.getOrDefault(stat, 1f);
    }

    public static boolean set(Map<ChartFleetStat, Float> mults, CampaignFleetAPI playerFleet) {
        Map<ChartFleetStat, Float> next = mults == null || mults.isEmpty() ? Map.of() : mults;
        if (next == lastSource) {
            return false;
        }
        lastSource = next;
        if (next.equals(activeMults)) {
            return false;
        }
        activeMults = next.isEmpty() ? Map.of() : new EnumMap<>(next);
        PlayerFleetStats.markForStatUpdate(playerFleet);
        return true;
    }

    public static boolean clear(CampaignFleetAPI playerFleet) {
        battleRules = ChartBattleRules.NONE;
        return set(Map.of(), playerFleet);
    }

    public static void afterShipCreation(ShipAPI ship) {
        if (ship != null && ownedByPlayer(SkillTreeHullMod.memberOf(ship), ship.getVariant())) {
            applyBattleRules(ship);
        }
    }

    public static void afterModuleCreation(FleetMemberAPI parent, ShipAPI module) {
        if (module != null && isPlayerFleetMember(parent)) {
            applyBattleRules(module);
        }
    }

    private static void applyBattleRules(ShipAPI ship) {
        if (!battleRules.shipSystemsDisabled() && battleRules.damagePercentPerSMod() == 0f) {
            return;
        }
        if (battleRules.shipSystemsDisabled()) {
            ship.setShipSystemDisabled(true);
        }
        addSModDamageListener(ship, ship.getVariant());
    }

    public static void applyToShip(MutableShipStatsAPI stats) {
        if (!activeMults.isEmpty() && stats != null && ownedByPlayer(stats.getFleetMember(), stats.getVariant())) {
            apply(stats);
        }
    }

    public static void applyToModule(FleetMemberAPI parent, MutableShipStatsAPI moduleStats) {
        if (!activeMults.isEmpty() && moduleStats != null && isPlayerFleetMember(parent)) {
            apply(moduleStats);
        }
    }

    public static void applyToFighter(ShipAPI fighter, ShipAPI ship) {
        if (fighter != null && ship != null && ownedByPlayer(ship.getMutableStats().getFleetMember(), ship.getVariant())) {
            applyFighterRules(fighter, ship);
        }
    }

    public static void applyToModuleFighter(FleetMemberAPI parent, ShipAPI fighter, ShipAPI module) {
        if (fighter != null && module != null && isPlayerFleetMember(parent)) {
            applyFighterRules(fighter, module);
        }
    }

    private static void applyFighterRules(ShipAPI fighter, ShipAPI ship) {
        if (activeMults.isEmpty() && battleRules.damagePercentPerSMod() == 0f) {
            return;
        }
        if (!activeMults.isEmpty()) {
            apply(fighter.getMutableStats());
        }
        addSModDamageListener(fighter, ship.getVariant());
    }

    private static void addSModDamageListener(ShipAPI ship, ShipVariantAPI sModSource) {
        ChartSModDamageListener listener = ChartSModDamageListener.of(battleRules.damagePercentPerSMod(), sModSource);
        if (listener != null && !ship.hasListenerOfClass(ChartSModDamageListener.class)) {
            ship.addListener(listener);
        }
    }

    private static void apply(MutableShipStatsAPI stats) {
        for (Map.Entry<ChartFleetStat, Float> entry : activeMults.entrySet()) {
            if (entry.getKey().appliesToShips()) {
                entry.getKey().applyToShip(stats, MOD_ID, entry.getValue());
            }
        }
    }

    static boolean ownedByPlayer(FleetMemberAPI member, ShipVariantAPI variant) {
        return isPlayerFleetMember(member) || ModuleParents.playerParentOfOwnTree(variant) != null;
    }

    static boolean isPlayerFleetMember(FleetMemberAPI member) {
        CampaignFleetAPI fleet = ChartFleetMembers.sourceFleetOf(member);
        return fleet != null && fleet.isPlayerFleet();
    }
}
