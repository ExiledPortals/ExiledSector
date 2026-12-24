package exiledsector.charts.effect;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.ExiledSector;
import exiledsector.compat.FirstFailureLog;
import org.apache.log4j.Logger;

import java.awt.Color;
import java.util.List;
import java.util.Random;

public class ChartArcStrikePlugin extends TimedStrikePlugin {

    static final int INTERVAL_SECONDS = 8;
    static final Color ARC_FRINGE = new Color(110, 130, 255, 255);
    static final Color ARC_CORE = new Color(235, 240, 255, 255);
    private static final String FAILURE_MESSAGE = ExiledSector.LOG_PREFIX + "The Star Chart's EMP arc strikes failed; they are off for this battle";
    private static final FirstFailureLog FAILURES = FirstFailureLog.errors(Logger.getLogger(ChartArcStrikePlugin.class));

    private final Random random;
    private float emp;

    public ChartArcStrikePlugin() {
        this(new Random());
    }

    ChartArcStrikePlugin(Random random) {
        super(FAILURES, FAILURE_MESSAGE, FAILURE_MESSAGE);
        this.random = random;
    }

    @Override
    protected boolean activate(CombatEngineAPI engine) {
        emp = ChartPlayerModifiers.battleRules().arcStrikeEmp();
        return emp > 0f;
    }

    @Override
    protected float strikeIntervalSeconds() {
        return INTERVAL_SECONDS;
    }

    @Override
    protected ShipAPI pickTarget(List<ShipAPI> ships) {
        return pickTarget(ships, random);
    }

    static ShipAPI pickTarget(List<ShipAPI> ships, Random random) {
        return uniformPick(ships, ChartArcStrikePlugin::canBeStruck, random);
    }

    static boolean canBeStruck(ShipAPI ship) {
        return isStrikable(ship) && ship.getOwner() == ChartBattlePlugin.PLAYER_OWNER && !ship.isShuttlePod();
    }

    @Override
    protected void strike(CombatEngineAPI engine, ShipAPI target) {
        spawnPiercingArc(engine, target, 0f, emp, ARC_FRINGE, ARC_CORE, random);
    }
}
