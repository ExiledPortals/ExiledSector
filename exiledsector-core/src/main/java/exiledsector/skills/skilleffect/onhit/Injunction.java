package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.TimedGrantListener;

final class Injunction extends TimedGrantListener<Injunction.Slowdown> {

    static final int MAX_STACKS = 10;
    static final float STACK_SECONDS = 10f;
    static final float SECONDS_BETWEEN_STACKS = 1f;
    static final String MOD_ID = "exiledSector_injunction";

    record Slowdown(float rechargePercent, float ventPercent) {

        boolean slowsAnything() {
            return rechargePercent > 0f || ventPercent > 0f;
        }
    }

    private float clockSeconds;
    private float nextStackAtSeconds;
    private float appliedRechargeSlowdownPercent;
    private float appliedVentSlowdownPercent;

    Injunction(ShipAPI debuffedShip) {
        super(debuffedShip);
    }

    static void inflict(ShipAPI target, Slowdown slowdown) {
        SkillEffectSupport.ensureListener(target, Injunction.class, Injunction::new).gain(slowdown);
    }

    static float slowdownTimeMult(float slowdownPercent) {
        return SkillEffectSupport.multFrom(slowdownPercent);
    }

    int stacks() {
        return grants().size();
    }

    float rechargeSlowdownPercent() {
        float total = 0f;
        for (Slowdown stack : grants()) {
            total += stack.rechargePercent();
        }
        return total;
    }

    float ventSlowdownPercent() {
        float total = 0f;
        for (Slowdown stack : grants()) {
            total += stack.ventPercent();
        }
        return total;
    }

    void gain(Slowdown slowdown) {
        if (!slowdown.slowsAnything() || clockSeconds < nextStackAtSeconds) {
            return;
        }
        nextStackAtSeconds = clockSeconds + SECONDS_BETWEEN_STACKS;
        if (stacks() >= MAX_STACKS) {
            dropOldestGrant();
        }
        grant(slowdown, STACK_SECONDS);
    }

    @Override
    public void advance(float amount) {
        clockSeconds += amount;
        super.advance(amount);
    }

    @Override
    protected void grantsChanged() {
        MutableShipStatsAPI stats = grantedShip.getMutableStats();
        float rechargeSlowdownPercent = rechargeSlowdownPercent();
        if (rechargeSlowdownPercent != appliedRechargeSlowdownPercent) {
            appliedRechargeSlowdownPercent = rechargeSlowdownPercent;
            applyRechargeSlowdown(stats, rechargeSlowdownPercent);
        }
        float ventSlowdownPercent = ventSlowdownPercent();
        if (ventSlowdownPercent != appliedVentSlowdownPercent) {
            appliedVentSlowdownPercent = ventSlowdownPercent;
            applyVentSlowdown(stats, ventSlowdownPercent);
        }
    }

    private static void applyRechargeSlowdown(MutableShipStatsAPI stats, float slowdownPercent) {
        if (slowdownPercent <= 0f) {
            stats.getSystemCooldownBonus().unmodify(MOD_ID);
            stats.getSystemRegenBonus().unmodify(MOD_ID);
            return;
        }
        float timeMult = slowdownTimeMult(slowdownPercent);
        stats.getSystemCooldownBonus().modifyMult(MOD_ID, timeMult);
        stats.getSystemRegenBonus().modifyMult(MOD_ID, 1f / timeMult);
    }

    private static void applyVentSlowdown(MutableShipStatsAPI stats, float slowdownPercent) {
        if (slowdownPercent <= 0f) {
            stats.getVentRateMult().unmodify(MOD_ID);
            return;
        }
        stats.getVentRateMult().modifyMult(MOD_ID, 1f / slowdownTimeMult(slowdownPercent));
    }
}
