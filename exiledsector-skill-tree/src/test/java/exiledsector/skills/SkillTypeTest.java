package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.skilleffect.SkillEffect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class SkillTypeTest {

    private static SkillType withEffects(List<SkillTypeEffect> effects, List<HullSizeSkillEffect> hullSizeEffects) {
        return type("id", "Name", SkillTier.SMALL)
                .effects(effects)
                .hullSizeEffects(hullSizeEffects)
                .build();
    }

    @Test
    void listsEachRegularEffectWithItsMagnitude() {
        SkillEffect a = mock(SkillEffect.class);
        SkillEffect b = mock(SkillEffect.class);
        SkillType type = withEffects(List.of(new SkillTypeEffect(a, 1f), new SkillTypeEffect(b, 2f)), List.of());

        assertEquals(List.of(new SkillTypeEffect(a, 1f), new SkillTypeEffect(b, 2f)), type.effectsFor(HullSize.FRIGATE));
    }

    @Test
    void listsEachHullSizeEffectResolvedForTheGivenHullSize() {
        SkillEffect effect = mock(SkillEffect.class);
        SkillType type = withEffects(List.of(), List.of(new HullSizeSkillEffect(effect, 1f, 2f, 3f, 4f)));

        assertEquals(List.of(new SkillTypeEffect(effect, 3f)), type.effectsFor(HullSize.CRUISER));
    }

    @Test
    void listsRegularEffectsBeforeHullSizeEffects() {
        SkillEffect regular = mock(SkillEffect.class);
        SkillEffect sized = mock(SkillEffect.class);
        SkillType type = withEffects(List.of(new SkillTypeEffect(regular, 1f)),
                List.of(new HullSizeSkillEffect(sized, 1f, 1f, 1f, 1f)));

        assertEquals(List.of(new SkillTypeEffect(regular, 1f), new SkillTypeEffect(sized, 1f)), type.effectsFor(HullSize.FRIGATE));
    }

    @Test
    void anExclusivityListedOnEitherSideCountsBothWays() {
        SkillType lister = type("a", "A", SkillTier.NOTABLE).exclusiveSkillTypeIds(List.of("b")).build();
        SkillType listed = type("b", "B", SkillTier.NOTABLE).build();
        SkillType unrelated = type("c", "C", SkillTier.NOTABLE).build();

        assertTrue(lister.isExclusiveWith(listed));
        assertTrue(listed.isExclusiveWith(lister));
        assertFalse(listed.isExclusiveWith(unrelated));
    }

    @Test
    void phantomHullModsAreAlsoExclusiveWithoutBeingListedTwice() {
        SkillType type = type("t", "T", SkillTier.NOTABLE)
                .exclusiveHullModIds(List.of("frontshield", "militarized_subsystems"))
                .phantomHullModIds(List.of("militarized_subsystems"))
                .build();

        assertEquals(List.of("frontshield", "militarized_subsystems"), type.getExclusiveAndOwnHullModIds());
        assertEquals(List.of("militarized_subsystems"), type.getPhantomHullModIds());
    }

    @Test
    void tagsDefaultToAnEmptyListWhenNotSetOrSetToNull() {
        SkillType unset = type("t", "T", SkillTier.SMALL).build();
        SkillType nulled = type("t", "T", SkillTier.SMALL).tags(null).build();

        assertEquals(List.of(), unset.getTags());
        assertEquals(List.of(), nulled.getTags());
    }

    @Test
    void keepsTagsInTheGivenOrder() {
        SkillType type = type("t", "T", SkillTier.SMALL)
                .tags(List.of("shield", "req_shields"))
                .build();

        assertEquals(List.of("shield", "req_shields"), type.getTags());
    }

    @Test
    void listsNothingWhenBothListsAreEmpty() {
        assertTrue(withEffects(List.of(), List.of()).effectsFor(HullSize.FRIGATE).isEmpty());
    }

    @Test
    void theEquivalentHullmodIsTheVanillaHullmodWhenSet() {
        SkillType type = type("t", "T", SkillTier.KEYSTONE)
                .vanillaHullModId("ballistic_rangefinder")
                .exclusiveHullModIds(List.of("other"))
                .build();

        assertEquals("ballistic_rangefinder", type.getEquivalentHullModId());
    }

    @Test
    void theEquivalentHullmodIsOtherwiseTheFirstExclusiveHullmod() {
        SkillType type = type("t", "T", SkillTier.NOTABLE)
                .exclusiveHullModIds(List.of("dedicated_targeting_core", "targetingunit"))
                .build();

        assertEquals("dedicated_targeting_core", type.getEquivalentHullModId());
    }

    @Test
    void theEquivalentHullmodIsThePhantomBeforeAnyExclusiveHullmod() {
        SkillType type = type("t", "T", SkillTier.KEYSTONE)
                .exclusiveHullModIds(List.of("nskr_volatile"))
                .phantomHullModIds(List.of("safetyoverrides"))
                .build();

        assertEquals("safetyoverrides", type.getEquivalentHullModId());
    }

    @Test
    void aTypeWithoutHullmodLinksHasNoEquivalentHullmod() {
        SkillType type = type("t", "T", SkillTier.SMALL).build();

        assertNull(type.getEquivalentHullModId());
    }

    @Test
    void aTypeThatExcludesAnotherTypesOwnHullModIsExclusiveWithThatTypeBothWays() {
        SkillType optics = type("advancedoptics", "Advanced Optics", SkillTier.NOTABLE)
                .exclusiveHullModIds(List.of("high_scatter_amp"))
                .phantomHullModIds(List.of("advancedoptics"))
                .build();
        SkillType scatter = type("high_scatter_amp", "High Scatter Amplifier", SkillTier.NOTABLE)
                .phantomHullModIds(List.of("high_scatter_amp"))
                .build();
        SkillType rangefinder = type("ballistic_rangefinder", "Ballistic Rangefinder", SkillTier.KEYSTONE)
                .vanillaHullModId("ballistic_rangefinder")
                .build();
        SkillType rangeHater = type("t", "T", SkillTier.SMALL)
                .exclusiveHullModIds(List.of("ballistic_rangefinder"))
                .build();

        assertTrue(optics.isExclusiveWith(scatter));
        assertTrue(scatter.isExclusiveWith(optics));
        assertTrue(rangeHater.isExclusiveWith(rangefinder));
        assertTrue(rangefinder.isExclusiveWith(rangeHater));
        assertFalse(optics.isExclusiveWith(rangefinder));
    }

    @Test
    void aTypeIsNeverExclusiveWithItselfThroughItsOwnHullMod() {
        SkillType armor = type("heavyarmor", "Heavy Armor", SkillTier.NOTABLE)
                .exclusiveHullModIds(List.of("heavyarmor"))
                .phantomHullModIds(List.of("heavyarmor"))
                .build();
        SkillType sameTypeElsewhere = type("heavyarmor", "Heavy Armor", SkillTier.NOTABLE)
                .exclusiveHullModIds(List.of("heavyarmor"))
                .phantomHullModIds(List.of("heavyarmor"))
                .build();

        assertFalse(armor.isExclusiveWith(armor));
        assertFalse(armor.isExclusiveWith(sameTypeElsewhere));
    }
}
