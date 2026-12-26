package exiledsector.combat;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HitMarksTest {

    @Test
    void eachHitAppliesTheMarksOfEarlierHitsUpToTheCap() {
        HitMarks hitMarks = new HitMarks();
        ShipAPI target = TestShip.ship().enemy().build();

        float appliedPercent = 0f;
        for (int hit = 0; hit < 8; hit++) {
            appliedPercent = hitMarks.hit(target, 2f, 10f, hit * 0.1f);
        }

        assertEquals(10f, appliedPercent);
    }

    @Test
    void marksResetWhenTheTargetGoesUnhitTooLong() {
        HitMarks hitMarks = new HitMarks();
        ShipAPI target = TestShip.ship().enemy().build();
        hitMarks.hit(target, 2f, 10f, 0f);

        assertEquals(0f, hitMarks.hit(target, 2f, 10f, HitMarks.RESET_AFTER_SECONDS + 1f));
    }

    @Test
    void eachTargetIsMarkedOnItsOwn() {
        HitMarks hitMarks = new HitMarks();
        ShipAPI firstTarget = TestShip.ship().enemy().build();
        ShipAPI secondTarget = TestShip.ship().enemy().build();
        hitMarks.hit(firstTarget, 2f, 10f, 0f);

        assertEquals(0f, hitMarks.hit(secondTarget, 2f, 10f, 0.1f));
        assertEquals(2f, hitMarks.hit(firstTarget, 2f, 10f, 0.2f));
    }
}
