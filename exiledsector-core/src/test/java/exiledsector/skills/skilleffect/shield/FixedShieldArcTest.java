package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import exiledsector.skills.SkillTypeEffect;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FixedShieldArcTest {

    private static SkillTypeEffect fixedArc(float arc) {
        return new SkillTypeEffect(ShieldSkillEffect.SHIELD_ARC_FIXED, arc);
    }

    private static SkillTypeEffect effect(ShieldSkillEffect effect) {
        return new SkillTypeEffect(effect, 1f);
    }

    static Stream<Arguments> fixedArcCases() {
        return Stream.of(
                Arguments.of("a shielded hull takes the fixed arc", ShieldType.FRONT, List.of(fixedArc(60f)), 60f),
                Arguments.of("the last fixed arc applied wins", ShieldType.OMNI, List.of(fixedArc(60f), fixedArc(240f)), 240f),
                Arguments.of("a shieldless hull ignores the fixed arc", ShieldType.NONE, List.of(fixedArc(60f)), null),
                Arguments.of("a phase hull ignores the fixed arc", ShieldType.PHASE, List.of(fixedArc(60f)), null),
                Arguments.of("a fixed arc before the makeshift shield is created does nothing", ShieldType.NONE,
                        List.of(fixedArc(60f), effect(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE)), null),
                Arguments.of("a fixed arc after the makeshift shield is created sets its arc", ShieldType.NONE,
                        List.of(effect(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE), fixedArc(60f)), 60f),
                Arguments.of("converting the shield keeps its fixed arc", ShieldType.FRONT,
                        List.of(fixedArc(60f), effect(ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI)), 60f),
                Arguments.of("removing the shield drops its fixed arc", ShieldType.FRONT,
                        List.of(fixedArc(60f), effect(ShieldSkillEffect.REMOVE_SHIELD)), null),
                Arguments.of("a shield created again after removal has no fixed arc", ShieldType.FRONT,
                        List.of(fixedArc(60f), effect(ShieldSkillEffect.REMOVE_SHIELD), effect(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE)), null),
                Arguments.of("without a fixed arc there is none", ShieldType.FRONT, List.of(effect(ShieldSkillEffect.SHIELD_ARC_PERCENT)), null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fixedArcCases")
    void resolvesTheFixedShieldArc(String name, ShieldType startingShield, List<SkillTypeEffect> effects, Float expectedArc) {
        assertEquals(expectedArc, ShieldSkillEffect.resolveFixedShieldArc(startingShield, effects));
    }
}
