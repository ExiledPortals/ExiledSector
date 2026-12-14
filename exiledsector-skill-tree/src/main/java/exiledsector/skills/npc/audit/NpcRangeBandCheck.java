package exiledsector.skills.npc.audit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

final class NpcRangeBandCheck implements NpcAuditCheck {

    static final String ID = "range_band";
    static final float TOLERANCE = 0.35f;
    static final int MIN_BANDED_SHIPS = 2;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public float shortfall(NpcAuditedFleet fleet) {
        List<NpcAuditShip> bandedShips = bandedShips(fleet);
        if (bandedShips.size() < MIN_BANDED_SHIPS) {
            return 0f;
        }
        float bandCentre = bandCentre(bandedShips);
        float shortfall = 0f;
        for (NpcAuditShip ship : bandedShips) {
            shortfall += Math.max(0f, distanceFromBand(ship, bandCentre) - TOLERANCE);
        }
        return shortfall;
    }

    @Override
    public List<NpcAuditRepair> repairsFor(NpcAuditedFleet fleet, Random random) {
        List<NpcAuditShip> bandedShips = bandedShips(fleet);
        if (bandedShips.size() < MIN_BANDED_SHIPS) {
            return List.of();
        }
        float bandCentre = bandCentre(bandedShips);
        return bandedShips.stream()
                .filter(ship -> ship.repairable() && distanceFromBand(ship, bandCentre) > TOLERANCE)
                .sorted(Comparator.comparingDouble((NpcAuditShip ship) -> -distanceFromBand(ship, bandCentre)).thenComparing(NpcAuditShip::memberId))
                .map(ship -> NpcAuditRepair.weapons(ship.memberId(), ID))
                .toList();
    }

    static List<NpcAuditShip> bandedShips(NpcAuditedFleet fleet) {
        return fleet.ships().stream()
                .filter(ship -> (ship.isLineShip() || ship.isEscort()) && !ship.isCarrier() && !ship.safetyOverrides() && ship.armament().gunRange().hasGuns())
                .toList();
    }

    static float bandCentre(List<NpcAuditShip> bandedShips) {
        List<NpcAuditShip> byRange = new ArrayList<>(bandedShips);
        byRange.sort(Comparator.comparingDouble(ship -> ship.armament().gunRange().range()));
        float totalWeight = 0f;
        for (NpcAuditShip ship : byRange) {
            totalWeight += ship.armament().gunRange().mountWeight();
        }
        float reachedWeight = 0f;
        for (NpcAuditShip ship : byRange) {
            reachedWeight += ship.armament().gunRange().mountWeight();
            if (reachedWeight * 2f >= totalWeight) {
                return ship.armament().gunRange().range();
            }
        }
        return byRange.get(byRange.size() - 1).armament().gunRange().range();
    }

    static float distanceFromBand(NpcAuditShip ship, float bandCentre) {
        return Math.abs(ship.armament().gunRange().range() - bandCentre) / bandCentre;
    }
}
