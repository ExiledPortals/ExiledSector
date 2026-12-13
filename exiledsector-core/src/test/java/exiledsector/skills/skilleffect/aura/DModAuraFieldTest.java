package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DModAuraFieldTest {

    private static final float EPSILON = 1e-4f;
    private static final int MOST_DMODS = 8;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() {
        game.dMods(IntStream.range(0, MOST_DMODS).mapToObj(i -> "dmod_" + i).toArray(String[]::new));
    }

    private static ShipAPI ship(int owner, Vector2f location, int dMods, float armorPercentPerDMod) {
        return ship(owner, location, dMods, armorPercentPerDMod, 0f);
    }

    private static ShipAPI ship(int owner, Vector2f location, int dMods, float armorPercentPerDMod, float topSpeedPercentPerDMod) {
        String[] dModIds = IntStream.range(0, dMods).mapToObj(i -> "dmod_" + i).toArray(String[]::new);
        return TestShip.ship().owner(owner).at(location)
                .dynamic(DModAuraListener.ARMOR_PERCENT_PER_DMOD_KEY, armorPercentPerDMod)
                .dynamic(DModAuraListener.TOP_SPEED_PERCENT_PER_DMOD_KEY, topSpeedPercentPerDMod)
                .variant(TestVariant.variant().mods(dModIds).build())
                .build();
    }

    private static DModAuraListener auraSource(ShipAPI ship) {
        return new DModAuraListener(ship);
    }

    @Test
    void eachDModOnTheSourceCountsUpToTheCap() {
        assertEquals(3f, auraSource(ship(0, new Vector2f(), 3, 1f)).armorDamageTakenReductionPercent(), EPSILON);
        assertEquals(SkillEffectSupport.MAX_COUNTED_DMODS * 2f, auraSource(ship(0, new Vector2f(), 8, 2f)).armorDamageTakenReductionPercent(), EPSILON);
        assertEquals(0f, auraSource(ship(0, new Vector2f(), 0, 1f)).armorDamageTakenReductionPercent(), EPSILON);
        assertEquals(SkillEffectSupport.MAX_COUNTED_DMODS * 2f, auraSource(ship(0, new Vector2f(), 8, 1f, 2f)).topSpeedPercent(), EPSILON);
    }

    @Test
    void theReductionIsALessMultiplierThatCompoundsWithTheAllysOtherArmorDamageTakenAndClearsAgain() {
        ShipAPI ally = TestShip.create();
        MutableStat armorDamageTaken = ally.getMutableStats().getArmorDamageTakenMult();
        armorDamageTaken.modifyMult("other", 0.85f);

        DModAuraField.applyArmor(ally, 15f);

        assertEquals(0.7225f, armorDamageTaken.getModifiedValue(), EPSILON);
        assertNull(armorDamageTaken.getPercentStatMod(DModAuraField.ARMOR_MOD_ID));

        DModAuraField.removeArmor(ally);

        assertEquals(0.85f, armorDamageTaken.getModifiedValue(), EPSILON);
    }

    @Test
    void theTopSpeedBonusAddsToTheAllysOtherTopSpeedPercentsAndClearsAgain() {
        ShipAPI ally = TestShip.ship().stat(MutableShipStatsAPI::getMaxSpeed, 100f).build();
        MutableStat topSpeed = ally.getMutableStats().getMaxSpeed();
        topSpeed.modifyPercent("other", 10f);

        DModAuraField.applyTopSpeed(ally, 6f);

        assertEquals(116f, topSpeed.getModifiedValue(), EPSILON);

        DModAuraField.removeTopSpeed(ally);

        assertEquals(110f, topSpeed.getModifiedValue(), EPSILON);
    }
}
