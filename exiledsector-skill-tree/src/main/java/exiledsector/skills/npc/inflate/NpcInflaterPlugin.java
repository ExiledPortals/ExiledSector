package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.PluginPick;
import com.fs.starfarer.api.campaign.BaseCampaignPlugin;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.BattleAutoresolverPlugin;
import com.fs.starfarer.api.campaign.BattleCreationPlugin;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignPlugin;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import exiledsector.PlayerFleet;
import exiledsector.effectsource.NpcFleetLeveller;

public class NpcInflaterPlugin extends BaseCampaignPlugin {

    public static final String ID = "exiledSector_npcInflaterPlugin";

    public static void register(SectorAPI sector) {
        sector.unregisterPlugin(ID);
        sector.registerPlugin(new NpcInflaterPlugin());
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public boolean isTransient() {
        return true;
    }

    @Override
    public PluginPick<FleetInflater> pickFleetInflater(CampaignFleetAPI fleet, Object params) {
        if (!(params instanceof DefaultFleetInflaterParams inflaterParams) || !NpcWeaponStep.appliesTo(fleet, inflaterParams.factionId)) {
            return null;
        }
        return new PluginPick<>(new NpcFleetInflater(inflaterParams), CampaignPlugin.PickPriority.MOD_GENERAL);
    }

    @Override
    public PluginPick<BattleCreationPlugin> pickBattleCreationPlugin(SectorEntityToken opponent) {
        if (opponent instanceof CampaignFleetAPI opponentFleet) {
            ensureTreesAround(opponentFleet);
        }
        return null;
    }

    @Override
    public PluginPick<BattleAutoresolverPlugin> pickBattleAutoresolverPlugin(BattleAPI battle) {
        if (battle != null && isInPlayersLocation(battle)) {
            ensureTreesFor(battle);
        }
        return null;
    }

    public static void ensureTreesAround(CampaignFleetAPI fleet) {
        if (fleet.getBattle() != null) {
            ensureTreesFor(fleet.getBattle());
        } else {
            NpcFleetLeveller.ensure(fleet);
        }
    }

    static void ensureTreesFor(BattleAPI battle) {
        for (CampaignFleetAPI fleet : battle.getBothSides()) {
            NpcFleetLeveller.ensure(fleet);
        }
    }

    private static boolean isInPlayersLocation(BattleAPI battle) {
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        LocationAPI playerLocation = playerFleet == null ? null : playerFleet.getContainingLocation();
        if (playerLocation == null) {
            return false;
        }
        for (CampaignFleetAPI fleet : battle.getBothSides()) {
            if (fleet.getContainingLocation() == playerLocation) {
                return true;
            }
        }
        return false;
    }
}
