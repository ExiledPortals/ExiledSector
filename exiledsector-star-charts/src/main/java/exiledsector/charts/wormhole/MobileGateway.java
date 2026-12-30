package exiledsector.charts.wormhole;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import exiledsector.charts.ChartIds;
import exiledsector.charts.StarChartSettings;
import exiledsector.i18n.Translation;

import java.util.Locale;

public final class MobileGateway {

    public static final String ABILITY_ID = "exiledSector_mobile_gateway";
    public static final String ENTITY_ID = "exiledSector_mobile_gateway";
    public static final int MAX_TIER = GatewayTierLimit.BASE_MAX_TIER;
    static final float FLEET_OFFSET = 250f;

    public enum Blocker {
        NONE,
        DISABLED,
        NO_FLEET,
        IN_TRANSITION,
        NOT_IN_SYSTEM,
        IN_CHART,
        CANNOT_AFFORD;

        /*
         * @sps mobile-gateway.blocker.allows-placing
         * @what Tell whether the gateway can be placed.
         * @params none
         * @sideEffects none
         * @returns True only for NONE.
         */
        public boolean allowsPlacing() {
            return this == NONE;
        }

        /*
         * @sps mobile-gateway.blocker.reason-key
         * @what Name the catalogue entry that explains this blocker.
         * @params none
         * @sideEffects none
         * @returns Text key. NONE has no catalogue entry.
         */
        public String reasonKey() {
            return "chart.mobileGateway.blocked." + name().toLowerCase(Locale.ROOT);
        }
    }

    public record Cost(int credits, int fuel, int supplies) {

        /*
         * @sps mobile-gateway.cost.covered-by
         * @what Tell whether a cargo hold can pay the whole cost.
         * @params cargo - Fleet cargo, or null.
         * @sideEffects none
         * @returns False when cargo is null or short of credits, fuel or supplies.
         */
        public boolean isCoveredBy(CargoAPI cargo) {
            return cargo != null && cargo.getCredits().get() >= credits && cargo.getFuel() >= fuel && cargo.getSupplies() >= supplies;
        }

        /*
         * @sps mobile-gateway.cost.charge
         * @what Take the whole cost from a cargo hold.
         * @params cargo - Fleet cargo that pays.
         * @pre isCoveredBy returned true for this cargo.
         * @sideEffects Removes credits, fuel and supplies from the cargo.
         */
        void charge(CargoAPI cargo) {
            cargo.getCredits().subtract(credits);
            cargo.removeFuel(fuel);
            cargo.removeSupplies(supplies);
        }
    }

    /*
     * @sps mobile-gateway.constructor
     * @what Prevent instances of this helper.
     * @params none
     * @sideEffects none
     */
    private MobileGateway() {
    }

    /*
     * @sps mobile-gateway.cost
     * @what Read the configured price of placing or moving the gateway.
     * @params none
     * @sideEffects none
     * @returns Price from the LunaLib settings.
     */
    public static Cost cost() {
        return new Cost(StarChartSettings.mobileGatewayCredits(), StarChartSettings.mobileGatewayFuel(), StarChartSettings.mobileGatewaySupplies());
    }

    /*
     * @sps mobile-gateway.is-gateway
     * @what Recognise the Mobile Gateway among campaign entities.
     * @params entity - Entity to check, or null.
     * @sideEffects none
     * @returns True for the Mobile Gateway.
     */
    public static boolean isGateway(SectorEntityToken entity) {
        return entity != null && ENTITY_ID.equals(entity.getId());
    }

    /*
     * @sps mobile-gateway.find
     * @what Find the placed gateway.
     * @params sector - Current campaign sector, or null.
     * @sideEffects none
     * @returns The gateway, or null while none is placed.
     */
    public static SectorEntityToken find(SectorAPI sector) {
        return sector == null ? null : sector.getEntityById(ENTITY_ID);
    }

    /*
     * @sps mobile-gateway.system
     * @what Find the star system that holds the gateway.
     * @params sector - Current campaign sector, or null.
     * @sideEffects none
     * @returns The system, or null while no gateway is placed.
     */
    public static StarSystemAPI system(SectorAPI sector) {
        SectorEntityToken gateway = find(sector);
        return gateway == null ? null : gateway.getStarSystem();
    }

    /*
     * @sps mobile-gateway.sync-ability
     * @what Give the player the gateway ability while Star Charts are on.
     * @params sector - Current campaign sector.
     * @sideEffects Grants the ability, or removes it when Star Charts are off. A placed gateway stays where it is.
     */
    public static void syncAbility(SectorAPI sector) {
        AbilityGrant.sync(sector, ABILITY_ID, StarChartSettings.enabled());
    }

    /*
     * @sps mobile-gateway.blocker-for
     * @what Find the first reason the gateway can't be placed at a fleet.
     * @params fleet - Player fleet, or null.
     * @params cost - Price the fleet would pay.
     * @sideEffects none
     * @returns NONE when the gateway can be placed.
     */
    public static Blocker blockerFor(CampaignFleetAPI fleet, Cost cost) {
        if (!StarChartSettings.enabled()) {
            return Blocker.DISABLED;
        }
        LocationAPI location = fleet == null ? null : fleet.getContainingLocation();
        if (location == null) {
            return Blocker.NO_FLEET;
        }
        if (fleet.isInHyperspaceTransition()) {
            return Blocker.IN_TRANSITION;
        }
        if (!(location instanceof StarSystemAPI)) {
            return Blocker.NOT_IN_SYSTEM;
        }
        if (ChartIds.isChartSystem(location)) {
            return Blocker.IN_CHART;
        }
        return cost.isCoveredBy(fleet.getCargo()) ? Blocker.NONE : Blocker.CANNOT_AFFORD;
    }

    /*
     * @sps mobile-gateway.place
     * @what Place the gateway beside the player fleet, moving it there if it already stands elsewhere.
     * @params sector - Current campaign sector.
     * @params cost - Price agreed by the player.
     * @sideEffects On success, removes the old gateway, creates one beside the fleet and charges the fleet. Otherwise changes nothing.
     * @returns NONE on success, or the reason nothing changed.
     * @invariants At most one gateway exists.
     */
    public static Blocker place(SectorAPI sector, Cost cost) {
        CampaignFleetAPI fleet = sector.getPlayerFleet();
        Blocker blocker = blockerFor(fleet, cost);
        if (!blocker.allowsPlacing()) {
            return blocker;
        }
        SectorEntityToken previous = find(sector);
        if (previous != null) {
            previous.getContainingLocation().removeEntity(previous);
        }
        SectorEntityToken gateway = fleet.getContainingLocation().addCustomEntity(ENTITY_ID, Translation.gameText("chart.mobileGateway.name"),
                ENTITY_ID, Factions.NEUTRAL);
        gateway.setFixedLocation(fleet.getLocation().x + FLEET_OFFSET, fleet.getLocation().y);
        cost.charge(fleet.getCargo());
        return Blocker.NONE;
    }
}
