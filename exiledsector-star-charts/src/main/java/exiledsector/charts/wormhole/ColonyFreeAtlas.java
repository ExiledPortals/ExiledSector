package exiledsector.charts.wormhole;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.charts.StarChartSettings;
import exiledsector.compat.VaultsOfKnowledgeCompat;
import exiledsector.effects.TransientScripts;

public final class ColonyFreeAtlas {

    public static final String ABILITY_ID = "exiledSector_outer_reach_atlas";

    private ColonyFreeAtlas() {
    }

    public static boolean active() {
        return StarChartSettings.enabled() && StarChartSettings.noColony();
    }

    public static void onGameLoad(SectorAPI sector) {
        syncAbility(sector);
        TransientScripts.nextFrame(sector, ColonyFreeAtlas::syncResearch);
    }

    /*
     * @sps colony-free-atlas.on-settings-changed
     * @what Apply changed settings to the gateway abilities and research.
     * @params none
     * @sideEffects Grants or removes the Atlas and Mobile Gateway abilities and shows or hides the gateway research. Does nothing outside a campaign.
     */
    public static void onSettingsChanged() {
        SectorAPI sector = Global.getSector();
        if (sector == null || Global.getCurrentState() != GameState.CAMPAIGN) {
            return;
        }
        syncAbility(sector);
        MobileGateway.syncAbility(sector);
        syncResearch();
    }

    static void syncResearch() {
        VaultsOfKnowledgeCompat.showGatewayResearch(!active());
    }

    /*
     * @sps colony-free-atlas.sync-ability
     * @what Give the player the Outer Reach Atlas ability while the No Colony Requirement setting is on and the blueprint is used.
     * @params sector - Current campaign sector.
     * @sideEffects Grants or removes the ability and its slots on the ability bars.
     */
    public static void syncAbility(SectorAPI sector) {
        AbilityGrant.sync(sector, ABILITY_ID, active() && WormholeGateway.blueprintUsed());
    }
}
