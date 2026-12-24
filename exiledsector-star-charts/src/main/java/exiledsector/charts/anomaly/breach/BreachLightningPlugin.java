package exiledsector.charts.anomaly.breach;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.charts.effect.TimedStrikePlugin;
import exiledsector.compat.FirstFailureLog;
import org.apache.log4j.Logger;

import java.awt.Color;
import java.util.List;
import java.util.Random;

public class BreachLightningPlugin extends TimedStrikePlugin {

    static final int PLAYER_OWNER = 0;
    static final int ENEMY_OWNER = 1;
    static final Color ARC_FRINGE = new Color(170, 90, 255, 255);
    static final Color ARC_CORE = new Color(240, 225, 255, 255);
    private static final FirstFailureLog FAILURES = FirstFailureLog.errors(Logger.getLogger(BreachLightningPlugin.class));

    private final Random random;

    public BreachLightningPlugin() {
        this(new Random());
    }

    BreachLightningPlugin(Random random) {
        super(FAILURES, ExiledSector.LOG_PREFIX + "Checking for hyperspace lightning in a Spatial Breach failed; it is off for this battle",
                ExiledSector.LOG_PREFIX + "The Spatial Breach's hyperspace lightning failed; it is off for this battle");
        this.random = random;
    }

    @Override
    protected boolean activate(CombatEngineAPI engine) {
        return playerInLightningBreach();
    }

    static boolean playerInLightningBreach() {
        CampaignFleetAPI player = PlayerFleet.orNull();
        BreachTerrainPlugin breach = player == null ? null : SpatialBreach.breachIn(player.getContainingLocation());
        return breach != null && breach.holds(player) && BreachLines.contextIn(player.getContainingLocation()).anomalyOn(BreachLines.LIGHTNING_KEY);
    }

    @Override
    protected float strikeIntervalSeconds() {
        return BreachRules.LIGHTNING_INTERVAL_SECONDS;
    }

    @Override
    protected ShipAPI pickTarget(List<ShipAPI> ships) {
        return pickTarget(ships, random);
    }

    static ShipAPI pickTarget(List<ShipAPI> ships, Random random) {
        return uniformPick(ships, BreachLightningPlugin::canBeStruck, random);
    }

    static boolean canBeStruck(ShipAPI ship) {
        return isStrikable(ship) && (ship.getOwner() == PLAYER_OWNER || ship.getOwner() == ENEMY_OWNER) && !ship.isShuttlePod();
    }

    @Override
    protected void strike(CombatEngineAPI engine, ShipAPI target) {
        spawnPiercingArc(engine, target, BreachRules.LIGHTNING_DAMAGE, BreachRules.LIGHTNING_EMP, ARC_FRINGE, ARC_CORE, random);
    }
}
