package exiledsector.charts.effect;

import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import exiledsector.ModSounds;
import exiledsector.charts.layout.ChartGeometry;
import exiledsector.compat.FirstFailureLog;
import exiledsector.skills.skilleffect.CombatQueries;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

public abstract class TimedStrikePlugin extends BaseEveryFrameCombatPlugin {

    public static final float ARC_RANGE = 100000f;
    public static final float ARC_THICKNESS = 30f;
    public static final String IMPACT_SOUND = "tachyon_lance_emp_impact";
    static final float PIERCING_ARC_ORIGIN_DISTANCE = 400f;

    private final FirstFailureLog failures;
    private final String setupFailureMessage;
    private final String strikeFailureMessage;
    private CombatEngineAPI engine;
    private boolean active;
    private float intervalSeconds;
    private float secondsToStrike;

    protected TimedStrikePlugin(FirstFailureLog failures, String setupFailureMessage, String strikeFailureMessage) {
        this.failures = failures;
        this.setupFailureMessage = setupFailureMessage;
        this.strikeFailureMessage = strikeFailureMessage;
    }

    @Override
    public final void init(CombatEngineAPI engine) {
        this.engine = engine;
        active = false;
        try {
            if (ChartCombatPlugins.isCampaignBattle(engine) && activate(engine)) {
                intervalSeconds = strikeIntervalSeconds();
                secondsToStrike = intervalSeconds;
                active = true;
            }
        } catch (RuntimeException | LinkageError e) {
            active = false;
            failures.report(setupFailureMessage, e);
        }
    }

    @Override
    public final void advance(float amount, List<InputEventAPI> events) {
        if (!active || engine.isPaused() || engine.isCombatOver() || amount <= 0f) {
            return;
        }
        secondsToStrike -= amount;
        if (secondsToStrike > 0f) {
            return;
        }
        secondsToStrike += intervalSeconds;
        try {
            ShipAPI target = pickTarget(engine.getShips());
            if (target != null) {
                strike(engine, target);
            }
        } catch (RuntimeException | LinkageError e) {
            active = false;
            failures.report(strikeFailureMessage, e);
        }
    }

    public boolean isActive() {
        return active;
    }

    protected abstract boolean activate(CombatEngineAPI engine);

    protected abstract float strikeIntervalSeconds();

    protected abstract ShipAPI pickTarget(List<ShipAPI> ships);

    protected abstract void strike(CombatEngineAPI engine, ShipAPI target);

    public static boolean isStrikable(ShipAPI ship) {
        return ship != null && ship.isAlive() && !ship.isHulk() && !ship.isFighter() && !ship.isPhased() && ship.getParentStation() == null
                && !CombatQueries.isAfterimage(ship);
    }

    protected static ShipAPI uniformPick(List<ShipAPI> ships, Predicate<ShipAPI> canBeStruck, Random random) {
        List<ShipAPI> targets = ships.stream().filter(canBeStruck).toList();
        return targets.isEmpty() ? null : targets.get(random.nextInt(targets.size()));
    }

    protected static void spawnPiercingArc(CombatEngineAPI engine, ShipAPI target, float damage, float emp, Color fringe, Color core, Random random) {
        Vector2f origin = ChartGeometry.pointAtRandomAngle(target.getLocation(), target.getCollisionRadius() + PIERCING_ARC_ORIGIN_DISTANCE, random);
        engine.spawnEmpArcPierceShields(null, origin, null, target, DamageType.ENERGY, damage, emp, ARC_RANGE, ModSounds.orSilent(IMPACT_SOUND), ARC_THICKNESS,
                fringe, core);
    }
}
