package exiledsector.items.custody;

import com.fs.starfarer.api.fleet.FleetMemberAPI;

public record ShipPlace(FleetMemberAPI member, Kind kind, String submarketName, String marketName) {

    public enum Kind {PLAYER_FLEET, OTHER_FLEET, STORAGE, INDUSTRIAL_EVOLUTION, DOCKED}

    public static ShipPlace of(FleetMemberAPI member, Kind kind) {
        return new ShipPlace(member, kind, null, null);
    }

    public static ShipPlace stored(FleetMemberAPI member, String submarketName, String marketName) {
        return new ShipPlace(member, Kind.STORAGE, submarketName, marketName);
    }
}
