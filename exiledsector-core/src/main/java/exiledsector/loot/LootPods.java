package exiledsector.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.CargoPodsEntityPlugin;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import org.lwjgl.util.vector.Vector2f;

public final class LootPods {

    public record Spot(LocationAPI containingLocation, Vector2f point) {

        public static Spot of(SectorEntityToken entity) {
            if (entity == null || entity.getContainingLocation() == null || entity.getLocation() == null) {
                return null;
            }
            return new Spot(entity.getContainingLocation(), new Vector2f(entity.getLocation()));
        }
    }

    private LootPods() {
    }

    public static SectorEntityToken drop(Spot fallenAt, CargoAPI cargo) {
        Spot spot = fallenAt != null ? fallenAt : playerFleetSpot();
        return spot == null ? null : drop(spot.containingLocation(), spot.point(), cargo);
    }

    public static SectorEntityToken drop(LocationAPI podLocation, Vector2f podPoint, CargoAPI cargo) {
        if (podLocation == null || cargo == null || cargo.isEmpty()) {
            return null;
        }
        CustomCampaignEntityAPI pods = Misc.addCargoPods(podLocation, podPoint);
        pods.getCargo().addAll(cargo);
        boolean claimed = false;
        for (LootSource source : LootSources.all()) {
            claimed |= source.claimsDroppedPods(pods);
        }
        if (claimed) {
            neverExpire(pods);
        }
        return pods;
    }

    public static void neverExpire(SectorEntityToken pods) {
        if (pods != null && pods.getCustomPlugin() instanceof CargoPodsEntityPlugin plugin) {
            plugin.setNeverExpire(true);
        }
    }

    private static Spot playerFleetSpot() {
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        return Spot.of(playerFleet);
    }
}
