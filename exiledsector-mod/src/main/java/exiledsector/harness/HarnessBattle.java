package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.combat.BattleCreationContext;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetGoal;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.mission.FleetSide;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class HarnessBattle {

    static final String COMMAND_POINTS_SETTING = "startingCommandPoints";

    private static HarnessBattle open;

    private final CampaignBattleStep.Options options;
    private final PlayerFleetBench bench;
    private final List<CommandPointPin> commandPointPins = new ArrayList<>();
    private final HarnessBattleDialog dialog;
    private final boolean campaignPausedBefore;
    private BattleAPI battle;
    private BattleCreationContext context;
    private int commandPoints;
    private boolean playerShipSidelined;
    private boolean finishedByDialog;

    private HarnessBattle(CampaignBattleStep.Options options, PlayerFleetBench bench, boolean campaignPausedBefore) {
        this.options = options;
        this.bench = bench;
        this.campaignPausedBefore = campaignPausedBefore;
        this.dialog = new HarnessBattleDialog(this);
    }

    static HarnessBattle open() {
        return open;
    }

    static void finishOpen() {
        if (open != null) {
            open.finish();
        }
    }

    static HarnessBattle begin(CampaignFleetAPI playerFleet, CampaignFleetAPI allyFleet, CampaignFleetAPI enemyFleet, CampaignBattleStep.Options options) {
        finishOpen();
        HarnessBattle harnessBattle = new HarnessBattle(options, PlayerFleetBench.keepOneSmallShip(playerFleet), Global.getSector().isPaused());
        open = harnessBattle;
        try {
            harnessBattle.join(playerFleet, allyFleet, enemyFleet);
        } catch (RuntimeException e) {
            harnessBattle.finish();
            throw e;
        }
        return harnessBattle;
    }

    private void join(CampaignFleetAPI playerFleet, CampaignFleetAPI allyFleet, CampaignFleetAPI enemyFleet) {
        enemyFleet.getMemoryWithoutUpdate().set(MemFlags.SALVAGE_SEED, options.mapSeed());
        battle = Global.getFactory().createBattle(playerFleet, enemyFleet);
        battle.join(allyFleet, battle.getSideOne().contains(playerFleet) ? BattleAPI.BattleSide.ONE : BattleAPI.BattleSide.TWO);
        battle.genCombined();
        context = new BattleCreationContext(battle.getPlayerCombined(), FleetGoal.ATTACK, battle.getNonPlayerCombined(), FleetGoal.ATTACK);
        context.forceObjectivesOnMap = options.forceObjectives();
        context.aiRetreatAllowed = options.aiRetreatAllowed();
        commandPoints = Math.round(Global.getSettings().getFloat(COMMAND_POINTS_SETTING));
        context.setPlayerCommandPoints(commandPoints);
        commandPointPins.add(CommandPointPin.pin(context.getPlayerFleet().getCommanderStats().getCommandPoints(), commandPoints));
        commandPointPins.add(CommandPointPin.pin(context.getOtherFleet().getCommanderStats().getCommandPoints(), commandPoints));
    }

    boolean openDialog(CampaignUIAPI campaignUI, CampaignFleetAPI playerFleet) {
        return campaignUI.showInteractionDialog(dialog, playerFleet);
    }

    boolean startWhenDialogReady() {
        return dialog.startBattle(context);
    }

    boolean battleStarted() {
        return dialog.battleStarted();
    }

    void finishFromDialog() {
        finishedByDialog = true;
        finish();
    }

    boolean finishedByDialog() {
        return finishedByDialog;
    }

    void finish() {
        if (open == this) {
            open = null;
        }
        if (battle != null && !battle.isDone()) {
            battle.finish(BattleAPI.BattleSide.NO_JOIN, false);
        }
        for (CommandPointPin pin : commandPointPins) {
            pin.release();
        }
        commandPointPins.clear();
        bench.restore();
    }

    boolean campaignPausedBefore() {
        return campaignPausedBefore;
    }

    boolean sidelineDeployedPlayerShip(CombatEngineAPI engine) {
        CombatFleetManagerAPI playerSide = engine.getFleetManager(FleetSide.PLAYER);
        ShipAPI playerShip = playerSide == null ? null : playerSide.getShipFor(bench.keptMember());
        if (playerShip == null || SpawnFleetStep.isSidelined(playerShip)) {
            return false;
        }
        SpawnFleetStep.sideline(engine, playerShip);
        playerShipSidelined = true;
        return true;
    }

    String describePlayerShip() {
        String hullId = bench.keptMember().getHullId();
        return playerShipSidelined ? "the player's " + hullId + " deployed and was sidelined" : "the player's " + hullId + " stayed in reserve";
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("pipelineSide", options.pipelineSide().scenarioName()).put("mapSeed", options.mapSeed())
                .put("forceObjectivesOnMap", options.forceObjectives()).put("aiRetreatAllowed", options.aiRetreatAllowed())
                .put("fightToTheLast", context != null && context.fightToTheLast).put("commandPoints", commandPoints)
                .put("playerShip", bench.keptMember().getHullId()).put("playerShipSidelined", playerShipSidelined)
                .put("mothballedPlayerShips", bench.mothballedCount());
    }
}
