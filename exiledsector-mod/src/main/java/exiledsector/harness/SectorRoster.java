package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class SectorRoster {

    private final Set<SectorEntityToken> fleets = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<SectorEntityToken> hyperspaceEntities = Collections.newSetFromMap(new IdentityHashMap<>());
    private final long timestamp;

    private SectorRoster(long timestamp) {
        this.timestamp = timestamp;
    }

    static SectorRoster take(SectorAPI sector) {
        SectorRoster roster = new SectorRoster(sector.getClock().getTimestamp());
        for (StarSystemAPI system : sector.getStarSystems()) {
            roster.fleets.addAll(system.getFleets());
        }
        LocationAPI hyperspace = sector.getHyperspace();
        if (hyperspace != null) {
            roster.fleets.addAll(hyperspace.getFleets());
            for (SectorEntityToken entity : hyperspace.getAllEntities()) {
                if (!(entity instanceof CampaignFleetAPI)) {
                    roster.hyperspaceEntities.add(entity);
                }
            }
        }
        return roster;
    }

    List<String> arrivalsSince(SectorRoster earlier) {
        List<String> arrivals = new ArrayList<>();
        for (SectorEntityToken fleet : fleets) {
            if (!earlier.fleets.contains(fleet)) {
                arrivals.add("fleet " + describe(fleet));
            }
        }
        for (SectorEntityToken entity : hyperspaceEntities) {
            if (!earlier.hyperspaceEntities.contains(entity)) {
                arrivals.add("hyperspace entity " + describe(entity));
            }
        }
        return arrivals;
    }

    float daysSince(SectorRoster earlier, SectorAPI sector) {
        return sector.getClock().getElapsedDaysSince(earlier.timestamp) - sector.getClock().getElapsedDaysSince(timestamp);
    }

    static String describe(SectorEntityToken entity) {
        String fleetType = entity.getMemoryWithoutUpdate() == null ? null : entity.getMemoryWithoutUpdate().getString(MemFlags.MEMORY_KEY_FLEET_TYPE);
        LocationAPI location = entity.getContainingLocation();
        return String.format(Locale.ROOT, "\"%s\" (id %s, %s%s%s, faction %s, at %s (%.0f, %.0f)%s)", entity.getName(), entity.getId(),
                entity.getClass().getSimpleName(), entity.getCustomEntityType() == null ? "" : ", entity type " + entity.getCustomEntityType(),
                fleetType == null ? "" : ", fleet type " + fleetType, entity.getFaction() == null ? "none" : entity.getFaction().getId(),
                location == null ? "nowhere" : location.getName(), entity.getLocation().x, entity.getLocation().y,
                entity.getTags().isEmpty() ? "" : ", tags " + entity.getTags());
    }
}
