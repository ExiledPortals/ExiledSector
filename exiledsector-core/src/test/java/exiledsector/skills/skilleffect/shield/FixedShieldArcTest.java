package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import exiledsector.skills.SkillTypeEffect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FixedShieldArcTest {

    private static SkillTypeEffect fixedArc(float arc) {
        return new SkillTypeEffect(ShieldSkillEffect.SHIELD_ARC_FIXED, arc);
    }

    private static SkillTypeEffect effect(ShieldSkillEffect effect) {
        return new SkillTypeEffect(effect, 1f);
    }

    @Test
    void aShieldedHullTakesTheFixedArc() {
        assertEquals(60f, ShieldSkillEffect.resolveFixedShieldArc(ShieldType.FRONT, List.of(fixedArc(60f))));
    }

    @Test
    void theLastFixedArcAppliedWins() {
        assertEquals(240f, ShieldSkillEffect.resolveFixedShieldArc(ShieldType.OMNI, List.of(fixedArc(60f), fixedArc(240f))));
    }

    @Test
    void aShieldlessHullIgnoresTheFixedArc() {
        assertNull(ShieldSkillEffect.resolveFixedShieldArc(ShieldType.NONE, List.of(fixedArc(60f))));
        assertNull(ShieldSkillEffect.resolveFixedShieldArc(ShieldType.PHASE, List.of(fixedArc(60f))));
    }

    @Test
    void aFixedArcAppliedBeforeTheMakeshiftShieldIsCreatedDoesNothing() {
        assertNull(ShieldSkillEffect.resolveFixedShieldArc(ShieldType.NONE,
                List.of(fixedArc(60f), effect(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE))));
    }

    @Test
    void aFixedArcAppliedAfterTheMakeshiftShieldIsCreatedSetsItsArc() {
        assertEquals(60f, ShieldSkillEffect.resolveFixedShieldArc(ShieldType.NONE,
                List.of(effect(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE), fixedArc(60f))));
    }

    @Test
    void convertingTheShieldKeepsItsFixedArc() {
        assertEquals(60f, ShieldSkillEffect.resolveFixedShieldArc(ShieldType.FRONT,
                List.of(fixedArc(60f), effect(ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI))));
    }

    @Test
    void removingTheShieldDropsItsFixedArc() {
        assertNull(ShieldSkillEffect.resolveFixedShieldArc(ShieldType.FRONT, List.of(fixedArc(60f), effect(ShieldSkillEffect.REMOVE_SHIELD))));
        assertNull(ShieldSkillEffect.resolveFixedShieldArc(ShieldType.FRONT, List.of(fixedArc(60f), effect(ShieldSkillEffect.REMOVE_SHIELD),
                effect(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE))));
    }

    @Test
    void withoutAFixedArcThereIsNone() {
        assertNull(ShieldSkillEffect.resolveFixedShieldArc(ShieldType.FRONT, List.of(effect(ShieldSkillEffect.SHIELD_ARC_PERCENT))));
    }
}
