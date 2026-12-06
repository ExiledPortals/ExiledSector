package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TopSpeedWhileRetreatingTest {

    @Test
    void topSpeedRisesOnlyWhileRetreating() {
        ShipAPI retreating = TestShip.ship().retreating().build();
        ShipAPI fighting = TestShip.create();
        MutableStat retreatingSpeed = retreating.getMutableStats().getMaxSpeed();
        MutableStat fightingSpeed = fighting.getMutableStats().getMaxSpeed();

        MovementSkillEffect.TOP_SPEED_WHILE_RETREATING_PERCENT.advanceInCombat(retreating, "retreat", 30f);
        MovementSkillEffect.TOP_SPEED_WHILE_RETREATING_PERCENT.advanceInCombat(fighting, "retreat", 30f);

        assertEquals(30f, retreatingSpeed.getPercentStatMod("retreat").getValue(), 1e-4f);
        assertNull(fightingSpeed.getPercentStatMod("retreat"));
    }
}
