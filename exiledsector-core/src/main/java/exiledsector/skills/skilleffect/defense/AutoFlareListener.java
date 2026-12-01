package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.GuidedMissileAI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.Countdown;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

import java.util.Random;

abstract sealed class AutoFlareListener extends ShipCombatListener implements AdvanceableListener
        permits FlareBaysListener, SeekerFlareListener {

    static final float DETECTION_RANGE = 1000f;
    static final float COOLDOWN_SECONDS = 10f;
    private static final float CHECK_INTERVAL_SECONDS = 0.25f;
    private static final float SECONDS_BETWEEN_FLARES = 0.1f;
    private static final float FLARE_SPREAD_DEGREES = 60f;
    private static final int MAX_FLARES_PER_BURST = 20;

    private final Random random;
    private final String flaresPerBurstKey;
    private final String flareWeaponId;
    private final String flareSoundId;
    private float secondsUntilCheck;
    private final Countdown cooldown = new Countdown();
    private float secondsUntilNextFlare;
    private int flaresLeft;

    AutoFlareListener(ShipAPI ownerShip, Random random, String flaresPerBurstKey, String flareWeaponId, String flareSoundId) {
        super(ownerShip);
        this.random = random;
        this.flaresPerBurstKey = flaresPerBurstKey;
        this.flareWeaponId = flareWeaponId;
        this.flareSoundId = flareSoundId;
    }

    static boolean homesOn(Object nearby, ShipAPI ship) {
        return nearby instanceof MissileAPI missile && !missile.isFlare() && !missile.isDecoyFlare() && !missile.isFizzling()
                && !missile.didDamage() && CombatQueries.isHostileOwner(ship, missile.getOwner())
                && missile.getMissileAI() instanceof GuidedMissileAI guided && guided.getTarget() == ship;
    }

    static int flaresPerBurst(float magnitude) {
        return Math.min(MAX_FLARES_PER_BURST, Math.max(0, Math.round(magnitude)));
    }

    @Override
    public void advance(float amount) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || !ownerIsAliveNotHulk() || ownerShip.isPhased()) {
            flaresLeft = 0;
            return;
        }
        cooldown.advance(amount);
        if (flaresLeft > 0) {
            launchDueFlares(engine, amount);
            return;
        }
        secondsUntilCheck -= amount;
        if (secondsUntilCheck > 0f || cooldown.isRunning()) {
            return;
        }
        secondsUntilCheck = CHECK_INTERVAL_SECONDS;
        int burst = flaresPerBurst(magnitude(flaresPerBurstKey));
        if (burst > 0 && CombatQueries.anyNear(engine.getMissileGrid(), ownerShip.getLocation(), DETECTION_RANGE,
                nearby -> homesOn(nearby, ownerShip))) {
            flaresLeft = burst;
            secondsUntilNextFlare = 0f;
            cooldown.start(COOLDOWN_SECONDS);
            launchDueFlares(engine, 0f);
        }
    }

    private void launchDueFlares(CombatEngineAPI engine, float amount) {
        secondsUntilNextFlare -= amount;
        while (flaresLeft > 0 && secondsUntilNextFlare <= 0f) {
            launchFlare(engine);
            flaresLeft--;
            secondsUntilNextFlare += SECONDS_BETWEEN_FLARES;
        }
    }

    private void launchFlare(CombatEngineAPI engine) {
        float facing = ownerShip.getFacing() + 180f + (random.nextFloat() - 0.5f) * FLARE_SPREAD_DEGREES;
        Vector2f launchPoint = new Vector2f(ownerShip.getLocation());
        engine.spawnProjectile(ownerShip, null, flareWeaponId, launchPoint, facing, new Vector2f(ownerShip.getVelocity()));
        Global.getSoundPlayer().playSound(flareSoundId, 1f, 1f, launchPoint, ownerShip.getVelocity());
    }
}
