package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import exiledsector.skills.skilleffect.damage.DamageTypeMults.Mults;
import exiledsector.skills.skilleffect.damage.DamageTypeMults;
import exiledsector.skills.skilleffect.damage.DamageTypeMultsExtension;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.damage.MixedHitBlender;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DamageTypeListenerTest {

    private static final float TOLERANCE = 1e-4f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    @RegisterExtension
    final DamageTypeMultsExtension typeMults = new DamageTypeMultsExtension();

    private CombatListenerManagerAPI listeners;

    @BeforeEach
    void setUp() {
        listeners = game.combat().listeners();
    }

    private static ShipAPI ship() {
        return TestShip.ship("ship")
                .dynamic(DamageTypeListener.KINETIC_PERCENT_KEY, 15f)
                .dynamic(DamageTypeListener.FRAGMENTATION_PERCENT_KEY, 30f)
                .dynamic(DamageTypeListener.FRAGMENTATION_MORE_PERCENT_KEY, -40f)
                .build();
    }

    private static ShipAPI shipConverting(DamageType from, DamageType to, float share) {
        ShipAPI ship = ship();
        HitMix.Resolver converter = hit -> hit.convert(from, to, share);
        ship.addListener(converter);
        return ship;
    }

    private static ShipAPI target() {
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat neutral = mock(MutableStat.class);
        when(neutral.getModifiedValue()).thenReturn(1f);
        when(stats.getKineticDamageTakenMult()).thenReturn(neutral);
        when(stats.getHighExplosiveDamageTakenMult()).thenReturn(neutral);
        when(stats.getFragmentationDamageTakenMult()).thenReturn(neutral);
        when(stats.getEnergyDamageTakenMult()).thenReturn(neutral);
        when(stats.getKineticShieldDamageTakenMult()).thenReturn(neutral);
        when(stats.getHighExplosiveShieldDamageTakenMult()).thenReturn(neutral);
        when(stats.getFragmentationShieldDamageTakenMult()).thenReturn(neutral);
        when(stats.getEnergyShieldDamageTakenMult()).thenReturn(neutral);
        when(stats.getKineticArmorDamageTakenMult()).thenReturn(neutral);
        when(target.getMutableStats()).thenReturn(stats);
        return target;
    }

    private static DamageAPI damage(DamageType type, float baseDamage, float emp) {
        DamageAPI damage = mock(DamageAPI.class);
        AtomicReference<DamageType> currentType = new AtomicReference<>(type);
        float[] amounts = {baseDamage, emp};
        MutableStat modifier = new MutableStat(1f);
        when(damage.getModifier()).thenReturn(modifier);
        when(damage.getType()).thenAnswer(call -> currentType.get());
        doAnswer(call -> {
            currentType.set(call.getArgument(0));
            return null;
        }).when(damage).setType(any());
        when(damage.getBaseDamage()).thenAnswer(call -> amounts[0]);
        doAnswer(call -> amounts[0] = call.getArgument(0)).when(damage).setDamage(anyFloat());
        when(damage.getFluxComponent()).thenAnswer(call -> amounts[1]);
        doAnswer(call -> amounts[1] = call.getArgument(0)).when(damage).setFluxComponent(anyFloat());
        return damage;
    }

    private String land(DamageTypeListener listener, CombatEntityAPI target, DamageAPI damage) {
        assertNull(listener.modifyDamageDealt(null, target, damage, null, false));
        MixedHitBlender blender = listeners.getListeners(MixedHitBlender.class).get(0);
        return blender.modifyDamageTaken(null, target, damage, null, false);
    }

    @Test
    void eachDamageTypeGetsItsOwnIncrease() {
        DamageTypeListener listener = new DamageTypeListener(ship());
        DamageAPI kinetic = damage(DamageType.KINETIC, 100f, 0f);
        DamageAPI energy = damage(DamageType.ENERGY, 100f, 0f);

        assertNull(land(listener, target(), kinetic));
        assertNull(land(listener, target(), energy));

        assertEquals(115f, kinetic.getBaseDamage(), TOLERANCE);
        assertEquals(100f, energy.getBaseDamage(), TOLERANCE);
    }

    @Test
    void aTypeIncreaseAddsToTheHitsOtherPercentBonusesAndLeavesTheHitsModifierAlone() {
        DamageTypeListener listener = new DamageTypeListener(ship());
        DamageAPI kinetic = damage(DamageType.KINETIC, 100f, 0f);
        kinetic.getModifier().modifyPercent("otherBonus", 50f);

        land(listener, target(), kinetic);

        assertEquals(110f, kinetic.getBaseDamage(), TOLERANCE);
        assertEquals(1, kinetic.getModifier().getPercentMods().size());
        assertTrue(kinetic.getModifier().getMultMods().isEmpty());
    }

    @Test
    void lessFragmentationDamageMultipliesTheIncreasedFragmentationDamage() {
        DamageTypeListener listener = new DamageTypeListener(ship());
        DamageAPI fragmentation = damage(DamageType.FRAGMENTATION, 100f, 0f);

        land(listener, target(), fragmentation);

        assertEquals(78f, fragmentation.getBaseDamage(), TOLERANCE);
    }

    @Test
    void aTypeIncreaseAppliesOnlyToItsOwnShareOfAPartlyConvertedHit() {
        DamageTypeListener listener = new DamageTypeListener(shipConverting(DamageType.KINETIC, DamageType.HIGH_EXPLOSIVE, 0.4f));
        DamageAPI kinetic = damage(DamageType.KINETIC, 100f, 0f);

        land(listener, target(), kinetic);

        Mults carrier = DamageTypeMults.current(DamageType.OTHER);
        assertEquals(DamageType.OTHER, kinetic.getType());
        assertEquals(100f, kinetic.getBaseDamage(), TOLERANCE);
        assertEquals(0.6f * 1.15f * 2f + 0.4f * 0.5f, carrier.shield(), TOLERANCE);
        assertEquals(0.6f * 1.15f * 0.5f + 0.4f * 2f, carrier.armor(), TOLERANCE);
        assertEquals(0.6f * 1.15f + 0.4f, carrier.hull(), TOLERANCE);
    }

    @Test
    void aPartlyConvertedHitOnSomethingOtherThanAShipScalesItsModifierByEachTypesShare() {
        DamageTypeListener listener = new DamageTypeListener(shipConverting(DamageType.FRAGMENTATION, DamageType.ENERGY, 0.5f));
        DamageAPI fragmentation = damage(DamageType.FRAGMENTATION, 100f, 0f);

        String modId = land(listener, mock(CombatEntityAPI.class), fragmentation);

        assertNotNull(modId);
        assertEquals(0.5f * 1.3f * 0.6f + 0.5f, fragmentation.getModifier().getMultStatMod(modId).getValue(), TOLERANCE);
        assertEquals(100f, fragmentation.getBaseDamage(), TOLERANCE);
    }

    @Test
    void aFullyConvertedHitLosesTheIncreaseOfTheTypeItLeft() {
        DamageTypeListener listener = new DamageTypeListener(shipConverting(DamageType.KINETIC, DamageType.HIGH_EXPLOSIVE, 1f));
        DamageAPI kinetic = damage(DamageType.KINETIC, 100f, 0f);

        land(listener, target(), kinetic);

        assertEquals(DamageType.HIGH_EXPLOSIVE, kinetic.getType());
        assertEquals(100f, kinetic.getBaseDamage(), TOLERANCE);
    }

    @Test
    void typeBonusesDoNotScaleEmp() {
        DamageTypeListener listener = new DamageTypeListener(ship());
        DamageAPI kinetic = damage(DamageType.KINETIC, 100f, 40f);

        land(listener, target(), kinetic);

        assertEquals(115f, kinetic.getBaseDamage(), TOLERANCE);
        assertEquals(40f, kinetic.getFluxComponent(), TOLERANCE);
    }
}
