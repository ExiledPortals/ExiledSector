package exiledsector.items.custody;

import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public record ShipPlace(FleetMemberAPI member, Kind kind, String submarketName, String marketName, String marketId) {

    public enum Kind {PLAYER_FLEET, OTHER_FLEET, STORAGE, INDUSTRIAL_EVOLUTION, DOCKED}

    public static ShipPlace of(FleetMemberAPI member, Kind kind) {
        return new ShipPlace(member, kind, null, null, null);
    }

    public static ShipPlace stored(FleetMemberAPI member, String submarketName, String marketName, String marketId) {
        return new ShipPlace(member, Kind.STORAGE, submarketName, marketName, marketId);
    }

    public static List<FleetMemberAPI> membersOf(Collection<ShipPlace> places) {
        Set<FleetMemberAPI> seenMembers = Collections.newSetFromMap(new IdentityHashMap<>());
        List<FleetMemberAPI> members = new ArrayList<>();
        for (ShipPlace place : places) {
            if (place.member() != null && seenMembers.add(place.member())) {
                members.add(place.member());
            }
        }
        return members;
    }
}
