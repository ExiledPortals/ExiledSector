package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitDamageRestorer;
import exiledsector.skills.skilleffect.ShipFramePoint;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.TickTimer;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

final class Hex implements AdvanceableListener {

    static final float TICK_SECONDS = 1f;
    private static final Color HEX_COLOR = new Color(170, 90, 255, 255);
    private static final float HEX_PARTICLE_SIZE = 40f;
    private static final float HEX_PARTICLE_SECONDS = 0.5f;

    private final ShipAPI hexedShip;
    private final TickTimer tickTimer = new TickTimer(TICK_SECONDS);
    private final Pool damage = new Pool();
    private final Pool emp = new Pool();
    private ShipAPI hexer;
    private ShipFramePoint hexPoint;

    Hex(ShipAPI hexedShip) {
        this.hexedShip = hexedShip;
    }

    static Hex on(ShipAPI target) {
        return SkillEffectSupport.ensureListener(target, Hex.class, Hex::new);
    }

    void queue(ShipAPI source, Vector2f point, float energyDamage, float empDamage, float seconds) {
        if (!(seconds > 0f)) {
            return;
        }
        hexer = source;
        hexPoint = ShipFramePoint.of(hexedShip, point);
        damage.add(energyDamage, seconds);
        emp.add(empDamage, seconds);
    }

    boolean active() {
        return damage.pending > 0f || emp.pending > 0f;
    }

    @Override
    public void advance(float amount) {
        if (!active() || !tickTimer.advance(amount)) {
            return;
        }
        if (!CombatQueries.isAliveNotHulk(hexedShip)) {
            damage.clear();
            emp.clear();
            return;
        }
        if (hexedShip.isPhased()) {
            return;
        }
        float elapsed = tickTimer.elapsed();
        float tickDamage = damage.take(elapsed);
        float tickEmp = emp.take(elapsed);
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || (tickDamage <= 0f && tickEmp <= 0f)) {
            return;
        }
        Vector2f point = hexPoint.worldPoint();
        HitDamageRestorer.whileDealingSideDamage(() -> {
            engine.applyDamage(hexedShip, point, tickDamage, DamageType.ENERGY, tickEmp, true, false, hexer);
            return null;
        });
        engine.addHitParticle(point, hexedShip.getVelocity(), HEX_PARTICLE_SIZE, 1f, HEX_PARTICLE_SECONDS, HEX_COLOR);
    }

    static final class Pool {

        private float pending;
        private float ratePerSecond;

        void add(float amount, float seconds) {
            if (!(amount > 0f)) {
                return;
            }
            pending += amount;
            ratePerSecond += amount / seconds;
        }

        float take(float elapsedSeconds) {
            float taken = Math.min(pending, ratePerSecond * elapsedSeconds);
            pending -= taken;
            if (pending <= 0f) {
                clear();
            }
            return taken;
        }

        void clear() {
            pending = 0f;
            ratePerSecond = 0f;
        }

        float pending() {
            return pending;
        }
    }
}
