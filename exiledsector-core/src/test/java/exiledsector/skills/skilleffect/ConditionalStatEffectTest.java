package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConditionalStatEffectTest {

    @Test
    void damageTakenConditionalsAreLowerIsBetterWhileOtherConditionalsAreNot() {
        StatTarget shieldDamageTaken = StatTarget.liveStat(MutableShipStatsAPI::getShieldDamageTakenMult);
        StatTarget topSpeed = StatTarget.liveStat(MutableShipStatsAPI::getMaxSpeed);

        assertTrue(ConditionalStatEffect.damageTaken(StatMode.PERCENT, shieldDamageTaken, "stat.damageTaken", ship -> true).lowerIsBetter());
        assertFalse(new ConditionalStatEffect(StatMode.PERCENT, topSpeed, "stat.topSpeed", ship -> true).lowerIsBetter());
        assertTrue(ShieldSkillEffect.SHIELD_DAMAGE_TAKEN_AT_SPEED_PERCENT.lowerIsBetter());
        assertFalse(ShieldSkillEffect.SHIELD_DAMAGE_TAKEN_AT_SPEED_PERCENT.invertsDescriptionColours());
    }
}
