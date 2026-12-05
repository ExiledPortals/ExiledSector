package exiledsector.items.custody;

import com.fs.starfarer.api.fleet.FleetMemberAPI;

public record HeldItem(SocketCustody.Installation installation, ShipPlace place) {

    public enum Reach {IN_FLEET, STORED, OTHER_FLEET, INDUSTRIAL_EVOLUTION, DOCKED, LOST}

    public Reach reach() {
        if (place == null) {
            return Reach.LOST;
        }
        return switch (place.kind()) {
            case PLAYER_FLEET -> Reach.IN_FLEET;
            case STORAGE -> Reach.STORED;
            case OTHER_FLEET -> Reach.OTHER_FLEET;
            case INDUSTRIAL_EVOLUTION -> Reach.INDUSTRIAL_EVOLUTION;
            case DOCKED -> Reach.DOCKED;
        };
    }

    public boolean outsideFleet() {
        return reach() != Reach.IN_FLEET;
    }

    public boolean transferableWhileDockedAt(String dockedMarketId) {
        return reach() == Reach.STORED && dockedMarketId != null && dockedMarketId.equals(place.marketId());
    }

    public boolean awaitsDockingWhileDockedAt(String dockedMarketId) {
        return reach() == Reach.STORED && !transferableWhileDockedAt(dockedMarketId);
    }

    public String shipId() {
        return installation.shipId();
    }

    public FleetMemberAPI member() {
        return place == null ? null : place.member();
    }
}
