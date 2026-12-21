package exiledsector.skills.npc.scoring;

import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcMobilityTest {

    private static SkillType typeWith(String typeId, List<String> tags, SkillTypeEffect... effects) {
        return type(typeId, SkillTier.SMALL).tags(tags).effects(List.of(effects)).build();
    }

    @Test
    void mobilityNodesAreFoundByThemeTagOrARaisedSpeedOrManeuverability() {
        assertTrue(NpcMobility.serves(typeWith("tagged", List.of("hull", "mobility"))));
        assertTrue(NpcMobility.serves(typeWith("speedy", List.of("armour"), new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f),
                new SkillTypeEffect(MovementSkillEffect.TOP_SPEED_FLAT, 10f))));
        assertFalse(NpcMobility.serves(typeWith("heavy", List.of("armour"), new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f),
                new SkillTypeEffect(MovementSkillEffect.MANEUVERABILITY_MULT, -10f))));
        assertFalse(NpcMobility.serves(null));
    }

    @Test
    void theZeroFluxBoostAtAnyFluxLevelCountsAsMobilityThoughItCarriesNoMagnitude() {
        assertTrue(NpcMobility.serves(typeWith("generator", List.of("flux"), new SkillTypeEffect(FluxSkillEffect.FLUX_GENERATOR_FLUX_LEVEL_PERCENT, 50f),
                new SkillTypeEffect(FluxSkillEffect.ZERO_FLUX_AT_ANY_LEVEL, 0f))));
        assertTrue(NpcMobility.mainlyServes(typeWith("untagged_boost", List.of(), new SkillTypeEffect(FluxSkillEffect.ZERO_FLUX_AT_ANY_LEVEL, 0f))));
        assertFalse(NpcMobility.serves(typeWith("generator_only", List.of("flux"),
                new SkillTypeEffect(FluxSkillEffect.FLUX_GENERATOR_FLUX_LEVEL_PERCENT, 50f))));
    }

    @Test
    void aNodeMainlyServesMobilityWhenItsFirstTagOrFirstEffectIsMobility() {
        assertTrue(NpcMobility.mainlyServes(typeWith("first_tag", List.of("mobility", "damage_taken"))));
        assertFalse(NpcMobility.mainlyServes(typeWith("second_tag", List.of("damage", "mobility"))));
        assertTrue(NpcMobility.mainlyServes(typeWith("untagged_speed", List.of(), new SkillTypeEffect(MovementSkillEffect.TOP_SPEED_PERCENT, 10f))));
        assertFalse(NpcMobility.mainlyServes(typeWith("untagged_armour", List.of(), new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f),
                new SkillTypeEffect(MovementSkillEffect.TOP_SPEED_PERCENT, 10f))));
    }

    @Test
    void onlyAPositiveMobilityFocusIsDamped() {
        Map<String, Float> skirmisher = Map.of("mobility", 2f, "close_range", 1f);
        Map<String, Float> brawler = Map.of("mobility", -1f, "armour", 2f);

        assertEquals(Map.of("mobility", 2f * NpcMobility.FAST_HULL_FRACTION, "close_range", 1f), NpcMobility.dampedFocus(skirmisher));
        assertSame(brawler, NpcMobility.dampedFocus(brawler));
    }
}
