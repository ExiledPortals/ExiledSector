package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Random;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StardustPerMoteBonusTest {

    private static final int MOTES = 30;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private final FakeStardust stardust = new FakeStardust();

    private static CosmicShuntListener cosmicShunt(ShipAPI ship, FakeStardust stardust) {
        Random random = mock(Random.class);
        when(random.nextFloat()).thenReturn(0.99f);
        return new CosmicShuntListener(ship, stardust, random);
    }

    static Stream<Arguments> perMoteBonuses() {
        BiFunction<ShipAPI, FakeStardust, AdvanceableListener> cosmicShunt = StardustPerMoteBonusTest::cosmicShunt;
        BiFunction<ShipAPI, FakeStardust, AdvanceableListener> soulStealer = SoulStealerListener::new;
        Function<ShipAPI, MutableStat.StatMod> fluxDissipation =
                ship -> ship.getMutableStats().getFluxDissipation().getFlatStatMod("exiledSector_cosmicShunt_gazer");
        Function<ShipAPI, MutableStat.StatMod> energyDamage =
                ship -> ship.getMutableStats().getEnergyWeaponDamageMult().getPercentStatMod("exiledSector_soulStealer_gazer");
        Function<ShipAPI, MutableStat.StatMod> missileDamage =
                ship -> ship.getMutableStats().getMissileWeaponDamageMult().getPercentStatMod("exiledSector_soulStealer_gazer");
        return Stream.of(
                Arguments.of("Cosmic Shunt flux dissipation", cosmicShunt, CosmicShuntListener.DISSIPATION_PER_MOTE_KEY, 4f, fluxDissipation),
                Arguments.of("Soul Stealer energy damage", soulStealer, SoulStealerListener.DAMAGE_PERCENT_PER_MOTE_KEY, 0.5f, energyDamage),
                Arguments.of("Soul Stealer missile damage", soulStealer, SoulStealerListener.DAMAGE_PERCENT_PER_MOTE_KEY, 0.5f, missileDamage));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("perMoteBonuses")
    void eachActiveMoteAddsTheBonus(String name, BiFunction<ShipAPI, FakeStardust, AdvanceableListener> listenerFactory, String perMoteKey,
                                    float perMote, Function<ShipAPI, MutableStat.StatMod> bonus) {
        ShipAPI ship = TestShip.ship("gazer").dynamic(perMoteKey, perMote).build();
        stardust.give(ship, MOTES);

        listenerFactory.apply(ship, stardust).advance(0.1f);

        assertNotNull(bonus.apply(ship));
        assertEquals(perMote * MOTES, bonus.apply(ship).getValue(), 1e-4f);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("perMoteBonuses")
    void aShipWithoutASwarmGetsNoBonus(String name, BiFunction<ShipAPI, FakeStardust, AdvanceableListener> listenerFactory, String perMoteKey,
                                       float perMote, Function<ShipAPI, MutableStat.StatMod> bonus) {
        ShipAPI ship = TestShip.ship("gazer").dynamic(perMoteKey, perMote).build();

        listenerFactory.apply(ship, stardust).advance(0.1f);

        assertNull(bonus.apply(ship));
    }
}
