package exiledsector.skills.skilleffect.phase;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.Countdown;
import exiledsector.skills.skilleffect.ScaledBonus;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;

final class PhaseExitCritListener extends PhaseTransitionListener {

    static final String CHANCE_PERCENT_KEY = "exiledSector_phaseExitCriticalStrikeChancePercent";
    static final float WINDOW_SECONDS = 3f;
    private static final String MOD_ID_PREFIX = "exiledSector_phaseExitCriticalStrikeChance_";
    private static final ScaledBonus CHANCE_BONUS = new ScaledBonus(
            ScaledBonus.percent(new StatTarget.CriticalHit(WeaponScope.ALL, CriticalHits.Stat.CHANCE), CHANCE_PERCENT_KEY));

    private final ScaledBonus.Tracker chanceBonus = CHANCE_BONUS.tracker();
    private final Countdown window = new Countdown();

    PhaseExitCritListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
        CriticalHits.install(ownerShip);
    }

    @Override
    void onPhaseExit() {
        if (ownerIsAliveNotHulk()) {
            window.start(WINDOW_SECONDS);
        }
    }

    @Override
    void afterTransitionCheck(float amount) {
        if (!ownerIsAliveNotHulk()) {
            window.stop();
        }
        chanceBonus.apply(ownerShip.getMutableStats(), modId, window.isRunning() ? 1f : 0f);
        window.advance(amount);
    }
}
