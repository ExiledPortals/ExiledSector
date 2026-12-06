package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.Chance;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.TickTimer;

import java.util.List;
import java.util.Random;

final class EntropyProjectorListener extends AuraSourceListener implements AdvanceableListener {

    static final String ARC_COUNT_KEY = "exiledSector_entropyProjectorArcs";
    static final String CHAIN_CHANCE_KEY = "exiledSector_entropyProjectorChainChance";
    static final float CHARGE_SECONDS = 10f;
    static final float BASE_RANGE = 1000f;
    static final float ENERGY_DAMAGE = 300f;
    static final float EMP_DAMAGE = 400f;
    static final float TARGET_SEARCH_SECONDS = 0.5f;
    static final float CHARGED_SPARK_SECONDS = 0.5f;
    static final int SPARKS_PER_CRACKLE = 2;

    private final Random random;
    private TickTimer targetSearch = TickTimer.dueOnFirstAdvance(TARGET_SEARCH_SECONDS);
    private TickTimer chargedCrackle = TickTimer.dueOnFirstAdvance(CHARGED_SPARK_SECONDS);
    private float chargedSeconds;
    private int strikesFired;

    EntropyProjectorListener(ShipAPI ownerShip) {
        this(ownerShip, new Random());
    }

    EntropyProjectorListener(ShipAPI ownerShip, Random random) {
        super(ownerShip);
        this.random = random;
    }

    float chargedSeconds() {
        return chargedSeconds;
    }

    @Override
    float range() {
        return auraRange(BASE_RANGE);
    }

    @Override
    public void advance(float amount) {
        if (amount <= 0f || !ownerIsAliveNotHulk()) {
            return;
        }
        int strikeCount = Math.round(magnitude(ARC_COUNT_KEY));
        if (strikeCount <= 0) {
            return;
        }
        chargedSeconds = Math.min(CHARGE_SECONDS, chargedSeconds + amount);
        if (chargedSeconds < CHARGE_SECONDS) {
            return;
        }
        boolean phased = ownerShip.isPhased();
        if (!phased && (strikesFired > 0 || targetSearch.advance(amount))) {
            ShipAPI target = nearestEnemyTo(ownerShip, null, range());
            if (target != null) {
                strike(target);
            }
        }
        if (strikesFired >= strikeCount && !phased) {
            recharge();
        } else if (chargedCrackle.advance(amount)) {
            for (int spark = 0; spark < SPARKS_PER_CRACKLE; spark++) {
                EntropyProjectorArcs.sparkOverHull(ownerShip, abyssal());
            }
        }
    }

    private void strike(ShipAPI target) {
        float damageMult = auraEffectMult();
        ShipAPI chainTarget = Chance.roll(random, magnitude(CHAIN_CHANCE_KEY)) ? nearestEnemyTo(target, target, BASE_RANGE) : null;
        EntropyProjectorArcs.strike(ownerShip, target, chainTarget, ENERGY_DAMAGE * damageMult, EMP_DAMAGE * damageMult, range(), abyssal());
        if (strikesFired == 0) {
            EntropyProjectorArcs.flash(ownerShip, abyssal());
        }
        strikesFired++;
    }

    private void recharge() {
        chargedSeconds = 0f;
        strikesFired = 0;
        targetSearch = TickTimer.dueOnFirstAdvance(TARGET_SEARCH_SECONDS);
        chargedCrackle = TickTimer.dueOnFirstAdvance(CHARGED_SPARK_SECONDS);
    }

    private boolean abyssal() {
        return magnitude(CHAIN_CHANCE_KEY) > 0f;
    }

    private ShipAPI nearestEnemyTo(ShipAPI centre, ShipAPI excluded, float radius) {
        List<ShipAPI> nearest = CombatQueries.nearestFirst(
                CombatQueries.hostilesNear(ownerShip, centre.getLocation(), radius, candidate -> !candidate.isFighter() && candidate != excluded),
                centre.getLocation(), 1);
        return nearest.isEmpty() ? null : nearest.get(0);
    }
}
