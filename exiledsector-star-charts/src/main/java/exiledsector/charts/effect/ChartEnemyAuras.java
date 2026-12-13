package exiledsector.charts.effect;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class ChartEnemyAuras {

    private ChartEnemyAuras() {
    }

    static Map<String, String> assign(List<FleetMemberAPI> members, Map<String, Integer> shipsByHullItemId, Random random) {
        if (members == null || shipsByHullItemId.isEmpty()) {
            return Map.of();
        }
        List<FleetMemberAPI> candidates = ChartFleetMembers.shuffledCombatShips(members, random);
        candidates.sort(Comparator.comparingInt(ChartEnemyAuras::hullSizeRank).reversed());
        Map<String, String> hullItemIdByMemberId = new LinkedHashMap<>();
        int next = 0;
        for (Map.Entry<String, Integer> aura : shipsByHullItemId.entrySet()) {
            for (int i = 0; i < aura.getValue() && next < candidates.size(); i++) {
                hullItemIdByMemberId.put(candidates.get(next++).getId(), aura.getKey());
            }
        }
        return hullItemIdByMemberId;
    }

    private static int hullSizeRank(FleetMemberAPI member) {
        HullSize hullSize = member.getHullSpec() == null ? null : member.getHullSpec().getHullSize();
        return hullSize == null ? -1 : hullSize.ordinal();
    }
}
