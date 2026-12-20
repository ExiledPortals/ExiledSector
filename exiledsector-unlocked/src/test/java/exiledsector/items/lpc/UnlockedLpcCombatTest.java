package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UnlockedLpcCombatTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private static ShipAPI strikecraftOfWing(String wingId) {
        ShipAPI strikecraft = TestShip.ship().stats(TestStats.create()).build();
        FighterWingAPI wing = mock(FighterWingAPI.class);
        when(wing.getWingId()).thenReturn(wingId);
        when(strikecraft.getWing()).thenReturn(wing);
        return strikecraft;
    }

    @Test
    void onlyStrikecraftOfAPrivateWingLookUpTheirLpcAndEachCarrierLooksItUpOnce() {
        List<String> lookedUp = new ArrayList<>();
        ShipAPI carrier = TestShip.ship().build();

        UnlockedLpcCombat.applyLines(strikecraftOfWing("talon_wing"), carrier, uid -> {
            lookedUp.add(uid);
            return null;
        });
        UnlockedLpcCombat.applyLines(strikecraftOfWing(UnlockedLpcSpecs.specId("aaa")), carrier, uid -> {
            lookedUp.add(uid);
            return null;
        });
        UnlockedLpcCombat.applyLines(strikecraftOfWing(UnlockedLpcSpecs.specId("aaa")), carrier, uid -> {
            lookedUp.add(uid);
            return null;
        });

        assertEquals(List.of("aaa"), lookedUp);
    }

    @Test
    void strikecraftStatLinesChangeOnlyThatStrikecraftsStats() {
        ShipAPI strikecraft = strikecraftOfWing(UnlockedLpcSpecs.specId("aaa"));
        ShipAPI wingmate = strikecraftOfWing("talon_wing");

        UnlockedLpcModifier.UNLOCKED_LPC_HULL_DAMAGE_PERCENT.strikecraftLine().apply(strikecraft, TestShip.ship().build(), "lpc", 10f);
        UnlockedLpcModifier.UNLOCKED_LPC_SHIELD_DAMAGE_TAKEN_MULT.strikecraftLine().apply(strikecraft, TestShip.ship().build(), "lpc", 10f);

        assertEquals(1.1f, strikecraft.getMutableStats().getDamageToTargetHullMult().getModifiedValue(), 1e-4f);
        assertEquals(0.9f, strikecraft.getMutableStats().getShieldDamageTakenMult().getModifiedValue(), 1e-4f);
        assertEquals(1f, wingmate.getMutableStats().getDamageToTargetHullMult().getModifiedValue(), 1e-4f);
    }

    @Test
    void lossesAndMarksAreCountedPerWingUpToTheirCaps() {
        assertEquals(15f, WingLossDamageListener.damagePercent(5f, 4));
        assertEquals(10f, WingLossDamageListener.damagePercent(5f, 2));

        WingMarkListener.WingMarks marks = new WingMarkListener.WingMarks();
        ShipAPI target = TestShip.ship().enemy().build();
        float applied = 0f;
        for (int hit = 0; hit < 8; hit++) {
            applied = marks.hit(target, 2f, hit * 0.1f);
        }
        assertEquals(10f, applied);
        assertEquals(0f, marks.hit(target, 2f, 10f));
        assertTrue(WingMarkListener.MAX_DAMAGE_PERCENT > 0f);
    }
}
