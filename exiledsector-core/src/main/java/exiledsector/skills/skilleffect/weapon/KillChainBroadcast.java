package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.SkillEffectSupport;

import java.util.List;
import java.util.function.DoubleSupplier;

final class KillChainBroadcast {

    static final String RATE_OF_FIRE_PERCENT_KEY = "exiledSector_killChainRateOfFirePercent";
    static final float RANGE = 1000f;
    static final float BUFF_SECONDS = 3f;
    private static final float REBROADCAST_SECONDS = 0.25f;

    private final DoubleSupplier clock;
    private double lastBroadcastSeconds = Double.NEGATIVE_INFINITY;

    KillChainBroadcast(DoubleSupplier clock) {
        this.clock = clock;
    }

    void broadcast(ShipAPI source, float rateOfFirePercent) {
        double nowSeconds = clock.getAsDouble();
        if (nowSeconds - lastBroadcastSeconds < REBROADCAST_SECONDS) {
            return;
        }
        lastBroadcastSeconds = nowSeconds;
        List<ShipAPI> allies = CombatQueries.shipsWithin(source.getLocation(), RANGE, other -> CombatQueries.isAlliedShip(source, other));
        for (ShipAPI ally : allies) {
            SkillEffectSupport.ensureListener(ally, KillChainBuffListener.class, KillChainBuffListener::new).refresh(rateOfFirePercent, BUFF_SECONDS);
        }
    }
}
