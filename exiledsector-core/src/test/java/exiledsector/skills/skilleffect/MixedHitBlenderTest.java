package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.DamageTypeMults.Mults;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static exiledsector.skills.skilleffect.MixedHitCombat.damage;
import static exiledsector.skills.skilleffect.MixedHitCombat.mix;
import static exiledsector.skills.skilleffect.MixedHitCombat.ship;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MixedHitBlenderTest {

    private static final float TOLERANCE = 1e-4f;
    private static final Mults SIXTY_FORTY_KINETIC_HIGH_EXPLOSIVE = new Mults(1.4f, 1.1f, 1f);

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    @RegisterExtension
    final DamageTypeMultsExtension typeMults = new DamageTypeMultsExtension();

    private MixedHitCombat mixedHits;
    private MixedHitBlender blender;

    @BeforeEach
    void setUp() {
        mixedHits = new MixedHitCombat(game.combat());
        blender = mixedHits.blender();
    }

    private HitMix.Hit recordMix(DamageAPI damage, CombatEntityAPI target, TypeShares shares) {
        HitMix.Hit hit = HitMix.Hit.inheriting(null, target, damage, null, false, shares);
        blender.record(hit);
        return hit;
    }

    private static void assertCarrier(Mults expected) {
        Mults carrier = DamageTypeMults.current(MixedHitBlender.CARRIER);
        assertEquals(expected.shield(), carrier.shield(), TOLERANCE);
        assertEquals(expected.armor(), carrier.armor(), TOLERANCE);
        assertEquals(expected.hull(), carrier.hull(), TOLERANCE);
    }

    private static void assertCarrierAtDefaults() {
        assertTrue(DamageTypeMults.atDefaults(MixedHitBlender.CARRIER), DamageTypeMults.current(MixedHitBlender.CARRIER).toString());
    }

    @Test
    void aMixedHitLandsAsTheCarrierWithBlendedMultipliersUntilItsReport() {
        ShipAPI target = ship();
        DamageAPI damage = damage(DamageType.KINETIC);
        recordMix(damage, target, mix(DamageType.KINETIC, DamageType.HIGH_EXPLOSIVE, 0.4f));

        blender.modifyDamageTaken(null, target, damage, null, false);

        assertEquals(MixedHitBlender.CARRIER, damage.getType());
        assertCarrier(SIXTY_FORTY_KINETIC_HIGH_EXPLOSIVE);

        mixedHits.report(target, MixedHitBlender.CARRIER);

        assertEquals(DamageType.KINETIC, damage.getType());
        assertCarrierAtDefaults();
    }

    @Test
    void theFrameResetUndoesOpenHitsAndStrayMultipliers() {
        ShipAPI target = ship();
        DamageAPI damage = damage(DamageType.KINETIC);
        recordMix(damage, target, mix(DamageType.KINETIC, DamageType.HIGH_EXPLOSIVE, 0.4f));
        blender.modifyDamageTaken(null, target, damage, null, false);
        DamageType.ENERGY.setHullMult(3f);

        new MixedHitBlender.FrameReset().advance(0.016f, List.of());

        assertEquals(DamageType.KINETIC, damage.getType());
        assertCarrierAtDefaults();
        assertTrue(DamageTypeMults.atDefaults(DamageType.ENERGY));
    }
}
