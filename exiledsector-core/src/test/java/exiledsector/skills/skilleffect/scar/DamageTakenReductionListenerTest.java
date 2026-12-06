package exiledsector.skills.skilleffect.scar;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.DamageTakenReductionListener;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static exiledsector.skills.skilleffect.TestHits.damage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class DamageTakenReductionListenerTest {

    private static final String REDUCTION_KEY = "test_reductionPercent";
    private static final Object REDUCED_HIT = new Object();
    private static final Object ORDINARY_HIT = new Object();

    private static final class ReducingListener extends DamageTakenReductionListener {

        private final float reductionPercent;

        ReducingListener(ShipAPI ownerShip, float reductionPercent) {
            super(ownerShip, "test_reduction_", REDUCTION_KEY);
            this.reductionPercent = reductionPercent;
        }

        @Override
        protected boolean isReducedHit(Object param, DamageAPI damage, boolean shieldHit) {
            return param == REDUCED_HIT;
        }

        @Override
        protected float reductionPercent(Object param, float magnitude) {
            return reductionPercent;
        }
    }

    private static ShipAPI owner(float magnitude) {
        return TestShip.ship("owner").dynamic(REDUCTION_KEY, magnitude).build();
    }

    private static void assertUntouched(DamageAPI hit) {
        verify(hit.getModifier(), never()).modifyMult(anyString(), anyFloat());
    }

    @Test
    void aReducedHitOnTheOwnerIsMultipliedDownUnderItsModId() {
        ShipAPI owner = owner(25f);
        DamageAPI hit = damage();

        String modId = new ReducingListener(owner, 25f).modifyDamageTaken(REDUCED_HIT, owner, hit, new Vector2f(), false);

        assertEquals("test_reduction_owner", modId);
        verify(hit.getModifier()).modifyMult(modId, 0.75f);
    }

    @Test
    void hitsOnOtherShipsAndOrdinaryHitsKeepTheirDamage() {
        ShipAPI owner = owner(25f);
        ReducingListener listener = new ReducingListener(owner, 25f);
        DamageAPI hit = damage();

        assertNull(listener.modifyDamageTaken(REDUCED_HIT, TestShip.ship("other").build(), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageTaken(ORDINARY_HIT, owner, hit, new Vector2f(), false));
        assertUntouched(hit);
    }

    @Test
    void noMagnitudeOrNoReductionLeavesTheHitAlone() {
        ShipAPI withoutEffect = owner(0f);
        ShipAPI withEffect = owner(25f);
        DamageAPI hit = damage();

        assertNull(new ReducingListener(withoutEffect, 25f).modifyDamageTaken(REDUCED_HIT, withoutEffect, hit, new Vector2f(), false));
        assertNull(new ReducingListener(withEffect, 0f).modifyDamageTaken(REDUCED_HIT, withEffect, hit, new Vector2f(), false));
        assertUntouched(hit);
    }
}
