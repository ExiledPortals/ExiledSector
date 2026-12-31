package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.GameSpecs;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.splash.NpcSplashStops;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.weapon.NpcWeaponRules;
import exiledsector.skills.progression.ShipLevelConfig;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class NpcBuildaroundFit {

    @FunctionalInterface
    public interface HullCheck {
        boolean meets(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec);
    }

    private NpcBuildaroundFit() {
    }

    public static HullCheck forFaction(FactionAPI faction) {
        List<WeaponSpecAPI> palette = knownWeapons(faction);
        Set<String> knownWingIds = faction == null || faction.getKnownFighters() == null ? Set.of() : Set.copyOf(faction.getKnownFighters());
        return (buildaround, hullSpec) -> meets(buildaround, hullSpec, palette, knownWingIds);
    }

    public static List<WeaponSpecAPI> knownWeapons(FactionAPI faction) {
        Set<String> weaponIds = faction == null ? null : faction.getKnownWeapons();
        List<WeaponSpecAPI> weapons = new ArrayList<>();
        if (weaponIds == null) {
            return weapons;
        }
        for (String weaponId : new TreeSet<>(weaponIds)) {
            WeaponSpecAPI weapon = GameSpecs.weaponOrNull(weaponId);
            if (weapon != null) {
                weapons.add(weapon);
            }
        }
        return weapons;
    }

    public static boolean meets(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec, Collection<WeaponSpecAPI> palette, Set<String> knownWingIds) {
        return shortfall(buildaround, hullSpec, palette, knownWingIds) == null;
    }

    public static NpcBuildaroundShortfall shortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec, Collection<WeaponSpecAPI> palette,
                                                    Set<String> knownWingIds) {
        NpcBuildaroundShortfall shortfall = usableShortfall(buildaround, knownWingIds);
        if (shortfall == null) {
            shortfall = hullSizeShortfall(buildaround, hullSpec);
        }
        if (shortfall == null) {
            shortfall = nodesShortfall(buildaround, hullSpec);
        }
        if (shortfall == null) {
            shortfall = wingsShortfall(buildaround, hullSpec);
        }
        if (shortfall == null) {
            shortfall = wingRoleShortfall(buildaround, hullSpec, knownWingIds);
        }
        return shortfall == null ? weaponsShortfall(buildaround.weaponRules(), hullSpec, palette) : shortfall;
    }

    public static NpcBuildaroundShortfall usableShortfall(NpcBuildaround buildaround, Set<String> knownWingIds) {
        for (NpcRequiredNode node : buildaround.nodes()) {
            NpcBuildaroundShortfall shortfall = node.neverTurnsHullsAway() ? null : NpcNodeFit.treeShortfall(node);
            if (shortfall != null) {
                return shortfall;
            }
        }
        for (String wingId : buildaround.wings().wingIds()) {
            FighterWingSpecAPI wing = GameSpecs.wingOrNull(wingId);
            if (wing == null) {
                return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.UNKNOWN_WING, wingId);
            }
            if (!knownWingIds.contains(wingId) && NpcSplashStops.stops(wing)) {
                return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.SPLASH_EXCLUDED_WING, wingId);
            }
        }
        return null;
    }

    static NpcBuildaroundShortfall hullSizeShortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        if (buildaround.takesHullSize(hullSpec.getHullSize())) {
            return null;
        }
        List<String> allowedHullSizeIds = NpcPlanHulls.HULL_SIZES_BY_ID.entrySet().stream().filter(entry -> buildaround.hullSizes().contains(entry.getValue()))
                .map(Map.Entry::getKey).toList();
        return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.HULL_SIZE_NOT_ALLOWED, hullSpec.getHullSize().name(),
                String.join(", ", allowedHullSizeIds));
    }

    static NpcBuildaroundShortfall nodesShortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        for (NpcRequiredNode node : NpcHullNodes.required(buildaround, hullSpec)) {
            NpcBuildaroundShortfall shortfall = NpcNodeFit.hullShortfall(node, hullSpec);
            if (shortfall != null) {
                return shortfall;
            }
        }
        List<String> typeIds = NpcHullNodes.requiredTypeIds(buildaround, hullSpec);
        NpcTechLevel rootTech = buildaround.rootTech(hullSpec);
        int nodesNeeded = NpcRequiredTreePath.nodesNeeded(typeIds, rootTech);
        if (nodesNeeded == NpcRequiredTreePath.UNREACHABLE) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.UNREACHABLE_NODE, NpcRequiredTreePath.firstUnreachable(typeIds, rootTech));
        }
        int nodeBudget = ShipLevelConfig.maxAllocatedNodesBesidesRoot();
        return nodesNeeded <= nodeBudget ? null
                : new NpcBuildaroundShortfall(NpcBuildaroundShortfall.Reason.TOO_MANY_NODES, null, null, nodesNeeded, nodeBudget);
    }

    static NpcBuildaroundShortfall wingsShortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        int freeBays = freeBays(hullSpec);
        int wingsNeeded = buildaround.wings().wingIds().size();
        return wingsNeeded == 0 || freeBays >= wingsNeeded ? null
                : new NpcBuildaroundShortfall(NpcBuildaroundShortfall.Reason.NO_FREE_BAY, null, null, freeBays, wingsNeeded);
    }

    static NpcBuildaroundShortfall wingRoleShortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec, Set<String> knownWingIds) {
        WingRole wantedRole = buildaround.wings().role();
        if (wantedRole == null) {
            return null;
        }
        if (knownWingIds.stream().map(GameSpecs::wingOrNull).noneMatch(wing -> wing != null && wing.getRole() == wantedRole)) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NO_ROLE_WING, wantedRole.name());
        }
        int freeBays = freeBays(hullSpec);
        return freeBays > 0 ? null : new NpcBuildaroundShortfall(NpcBuildaroundShortfall.Reason.NO_FREE_BAY, null, null, freeBays, 1f);
    }

    public static int freeBays(ShipHullSpecAPI hullSpec) {
        int builtInWings = hullSpec.getBuiltInWings() == null ? 0 : hullSpec.getBuiltInWings().size();
        return hullSpec.getFighterBays() - builtInWings;
    }

    static NpcBuildaroundShortfall weaponsShortfall(NpcWeaponRules weaponRules, ShipHullSpecAPI hullSpec, Collection<WeaponSpecAPI> palette) {
        for (NpcWeaponRule rule : weaponRules.rules()) {
            if (rule.minimum() && rule.share() > 0f) {
                float reachable = NpcMountShare.reachable(rule, hullSpec, palette);
                if (reachable < rule.share()) {
                    return new NpcBuildaroundShortfall(NpcBuildaroundShortfall.Reason.WEAPON_SHARE, rule.property().id(), null, reachable, rule.share());
                }
            }
        }
        return null;
    }
}
