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

    public record Spot(LocationAPI location, Vector2f at) {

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
        return spot == null ? null : drop(spot.location(), spot.at(), cargo);
    }

    public static SectorEntityToken drop(LocationAPI location, Vector2f at, CargoAPI cargo) {
        if (location == null || cargo == null || cargo.isEmpty()) {
            return null;
        }
        CustomCampaignEntityAPI pods = Misc.addCargoPods(location, at);
        pods.getCargo().addAll(cargo);
        if (pods.getCustomPlugin() instanceof CargoPodsEntityPlugin plugin) {
            plugin.setNeverExpire(true);
        }
        LootSources.all().forEach(source -> source.lootPodsDropped(pods));
        return pods;
    }

    private static Spot playerFleetSpot() {
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        return Spot.of(playerFleet);
    }
}
