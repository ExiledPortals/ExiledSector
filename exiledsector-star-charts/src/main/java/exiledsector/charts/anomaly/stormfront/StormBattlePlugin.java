package exiledsector.charts.anomaly.stormfront;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.ExiledSector;
import exiledsector.ModSounds;
import exiledsector.charts.effect.TimedStrikePlugin;
import exiledsector.charts.run.ChartRun;
import exiledsector.compat.CombatGlow;
import exiledsector.compat.FirstFailureLog;
import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Random;

public class StormBattlePlugin extends TimedStrikePlugin {

    static final String THUNDER_SOUND = "terrain_hyperspace_lightning";
    static final float LIGHT_SIZE = 600f;
    static final float LIGHT_INTENSITY = 1f;
    static final float LIGHT_SECONDS = 0.5f;
    private static final String FAILURE_MESSAGE = ExiledSector.LOG_PREFIX + "The Storm Front's battle strikes failed; they are off for this battle";
    private static final FirstFailureLog FAILURES = FirstFailureLog.errors(Logger.getLogger(StormBattlePlugin.class));

    private int tier;
    private float strikeSeconds;
    private Random random;
    private StormPalette palette = StormPalette.ION;
    private StormOverlay overlay;

    public StormBattlePlugin() {
        super(FAILURES, FAILURE_MESSAGE, FAILURE_MESSAGE);
    }

    @Override
    protected boolean activate(CombatEngineAPI engine) {
        StormFrontTerrainPlugin front = StormBattles.playerFront();
        if (front == null) {
            return false;
        }
        ChartRun run = StormBattles.runOf(front);
        tier = run == null ? 1 : run.tier();
        strikeSeconds = StormRules.strikeSeconds(StormBattles.contextOf(run).anomalyMult(StormFront.STRIKE_KEY));
        random = new Random();
        palette = front.palette();
        overlay = new StormOverlay(engine.getMapWidth(), engine.getMapHeight(), random.nextLong(), palette);
        engine.addLayeredRenderingPlugin(overlay);
        return true;
    }

    @Override
    protected float strikeIntervalSeconds() {
        return strikeSeconds;
    }

    @Override
    protected ShipAPI pickTarget(List<ShipAPI> ships) {
        return StormStrikes.pickTarget(ships, random);
    }

    @Override
    protected void strike(CombatEngineAPI engine, ShipAPI target) {
        Vector2f origin = StormStrikes.origin(target.getLocation(), random);
        engine.spawnEmpArc(null, origin, null, target, DamageType.ENERGY, StormRules.strikeDamage(tier), StormRules.strikeEmp(tier), ARC_RANGE,
                ModSounds.orSilent(IMPACT_SOUND), ARC_THICKNESS, palette.arcFringe(), palette.arcCore());
        ModSounds.playAt(THUNDER_SOUND, 1f, origin, new Vector2f());
        overlay.flash(target.getLocation());
        CombatGlow.flash(new Vector2f(target.getLocation()), null, palette.arcFringe(), LIGHT_SIZE, LIGHT_INTENSITY, LIGHT_SECONDS);
    }
}
