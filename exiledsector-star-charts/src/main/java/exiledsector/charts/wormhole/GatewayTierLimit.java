package exiledsector.charts.wormhole;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.CurrentDialog;
import exiledsector.charts.generation.ChartTiers;

public final class GatewayTierLimit {

    public static final int BASE_MAX_TIER = 5;
    public static final int ARRAY_MAX_TIER = 10;

    private GatewayTierLimit() {
    }

    /*
     * @sps gateway-tier-limit.at-mobile-gateway
     * @what Tell whether the player is visiting the Mobile Gateway.
     * @params sector - Current campaign sector, or null.
     * @sideEffects none
     * @returns True while the open dialog targets the Mobile Gateway.
     */
    public static boolean atMobileGateway(SectorAPI sector) {
        return MobileGateway.isGateway(CurrentDialog.targetOrNull(sector));
    }

    /*
     * @sps gateway-tier-limit.max-tier
     * @what Find the highest Star Chart tier the player can open where they are.
     * @params sector - Current campaign sector, or null.
     * @sideEffects none
     * @returns The Mobile Gateway's limit while visiting it. Otherwise the colony gateway's researched limit, or the highest tier when gateways need no research or sector is null.
     */
    public static int maxTier(SectorAPI sector) {
        if (atMobileGateway(sector)) {
            return MobileGateway.MAX_TIER;
        }
        if (sector == null || !WormholeGateway.researchGated()) {
            return ChartTiers.HIGHEST_TIER;
        }
        return maxTierFor(WormholeGateway.playerGatewayId(sector));
    }

    static int maxTierFor(String industryId) {
        if (WormholeGateway.NEXUS_INDUSTRY_ID.equals(industryId)) {
            return ChartTiers.HIGHEST_TIER;
        }
        return WormholeGateway.ARRAY_INDUSTRY_ID.equals(industryId) ? ARRAY_MAX_TIER : BASE_MAX_TIER;
    }
}
