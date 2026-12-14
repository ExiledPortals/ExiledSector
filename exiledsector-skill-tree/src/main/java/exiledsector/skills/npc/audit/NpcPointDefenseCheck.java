package exiledsector.skills.npc.audit;

import exiledsector.skills.npc.inflate.NpcShipJobs;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

final class NpcPointDefenseCheck implements NpcAuditCheck {

    static final String ID = "point_defense";
    static final float MIN_COVER_PER_SHIP = 1f;
    static final float INTERCEPTOR_WING_COVER = 2f;
    static final Set<String> JOBS_KEPT = jobsKept();

    @Override
    public String id() {
        return ID;
    }

    @Override
    public float shortfall(NpcAuditedFleet fleet) {
        float cover = 0f;
        for (NpcAuditShip ship : fleet.ships()) {
            cover += ship.armament().pointDefense() + ship.armament().interceptorWings() * INTERCEPTOR_WING_COVER;
        }
        return Math.max(0f, MIN_COVER_PER_SHIP * fleet.ships().size() - cover);
    }

    @Override
    public List<NpcAuditRepair> repairsFor(NpcAuditedFleet fleet, Random random) {
        List<NpcAuditRepair> repairs = new ArrayList<>();
        fleet.ships().stream()
                .filter(ship -> ship.repairable() && mayBecomeEscort(ship))
                .sorted(Comparator.comparingInt(NpcAuditShip::sizeRank).thenComparingDouble(ship -> ship.armament().pointDefense())
                        .thenComparing(NpcAuditShip::memberId))
                .forEach(ship -> repairs.add(NpcAuditRepair.job(ship.memberId(), NpcShipJobs.ESCORT)));
        repairs.addAll(weaponRepairs(fleet, ID));
        return repairs;
    }

    static List<NpcAuditRepair> weaponRepairs(NpcAuditedFleet fleet, String checkId) {
        return fleet.armedShips().stream()
                .filter(NpcAuditShip::repairable)
                .sorted(Comparator.comparingDouble((NpcAuditShip ship) -> ship.armament().pointDefense() + ship.armament().flak())
                        .thenComparingInt(NpcAuditShip::sizeRank).thenComparing(NpcAuditShip::memberId))
                .map(ship -> NpcAuditRepair.weapons(ship.memberId(), checkId))
                .toList();
    }

    private static boolean mayBecomeEscort(NpcAuditShip ship) {
        return !JOBS_KEPT.contains(ship.jobId()) && !ship.isCarrier() && ship.hullSize() != null
                && ship.hullSize().ordinal() <= NpcShipJobs.LARGEST_ESCORT_SIZE.ordinal();
    }

    private static Set<String> jobsKept() {
        Set<String> kept = new HashSet<>(NpcShipJobs.FLEET_PLACE_JOBS);
        kept.add(NpcShipJobs.SUPPORT);
        return Set.copyOf(kept);
    }
}
