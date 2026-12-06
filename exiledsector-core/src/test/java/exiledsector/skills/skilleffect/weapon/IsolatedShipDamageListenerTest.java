package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IsolatedShipDamageListenerTest {

    private static final int PLAYER = 0;
    private static final int ENEMY = 1;
    private static final String MOD_ID = "exiledSector_isolatedShipDamage_hunter";

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    @BeforeEach
    void setUp() {
        game.combat().shipGrid();
    }

    private ShipAPI ship(String id, int owner, float x) {
        return added(TestShip.ship(id).owner(owner).at(x, 0f));
    }

    private ShipAPI added(TestShip builder) {
        ShipAPI ship = builder.build();
        game.combat().add(ship);
        return ship;
    }

    private IsolatedShipDamageListener listener(float percent) {
        return new IsolatedShipDamageListener(added(TestShip.ship("hunter").at(-5000f, 0f).dynamic(IsolatedShipDamageListener.DAMAGE_PERCENT_KEY, percent)));
    }

    private static String hit(IsolatedShipDamageListener listener, ShipAPI target, DamageAPI damage) {
        return listener.modifyDamageDealt(null, target, damage, new Vector2f(), false);
    }

    @Test
    void hitsOnAnEnemyShipWithNoAllyNearbyDealTheBonusDamage() {
        IsolatedShipDamageListener listener = listener(10f);
        ShipAPI straggler = ship("straggler", ENEMY, 0f);
        ship("distant escort", ENEMY, 1500f);
        ship("hunter's wingman", PLAYER, 300f);
        DamageAPI damage = mock(DamageAPI.class, RETURNS_DEEP_STUBS);

        assertEquals(MOD_ID, hit(listener, straggler, damage));
        verify(damage.getModifier()).modifyPercent(MOD_ID, 10f);
    }

    @Test
    void anEscortWithinRangeProtectsItsShipButStrikecraftAndWrecksDont() {
        IsolatedShipDamageListener listener = listener(10f);
        ShipAPI escorted = ship("escorted", ENEMY, 0f);
        ship("escort", ENEMY, 900f);
        ShipAPI alone = ship("alone", ENEMY, 10000f);
        ShipAPI fighter = ship("fighter", ENEMY, 10200f);
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI wreck = ship("wreck", ENEMY, 9800f);
        when(wreck.isHulk()).thenReturn(true);

        assertNull(hit(listener, escorted, mock(DamageAPI.class, RETURNS_DEEP_STUBS)));
        assertEquals(MOD_ID, hit(listener, alone, mock(DamageAPI.class, RETURNS_DEEP_STUBS)));
    }

    @Test
    void strikecraftTargetsGetNoBonus() {
        IsolatedShipDamageListener listener = listener(10f);
        ShipAPI fighter = ship("fighter", ENEMY, 0f);
        when(fighter.isFighter()).thenReturn(true);

        assertNull(hit(listener, fighter, mock(DamageAPI.class, RETURNS_DEEP_STUBS)));
    }

    @Test
    void isolationIsRecheckedOnlyAfterAQuarterSecond() {
        IsolatedShipDamageListener listener = listener(10f);
        ShipAPI target = ship("target", ENEMY, 0f);
        assertEquals(MOD_ID, hit(listener, target, mock(DamageAPI.class, RETURNS_DEEP_STUBS)));

        ship("arriving escort", ENEMY, 500f);
        game.combat().elapsed(IsolatedShipDamageListener.RECHECK_SECONDS / 2f);
        assertEquals(MOD_ID, hit(listener, target, mock(DamageAPI.class, RETURNS_DEEP_STUBS)));

        game.combat().elapsed(IsolatedShipDamageListener.RECHECK_SECONDS);
        assertNull(hit(listener, target, mock(DamageAPI.class, RETURNS_DEEP_STUBS)));
    }

    @Test
    void checksOnTargetsNoLongerHitAreDroppedOnceStale() {
        IsolatedShipDamageListener listener = listener(10f);
        hit(listener, ship("first", ENEMY, 0f), mock(DamageAPI.class, RETURNS_DEEP_STUBS));
        hit(listener, ship("second", ENEMY, 20000f), mock(DamageAPI.class, RETURNS_DEEP_STUBS));
        assertEquals(2, listener.cachedChecks());

        game.combat().elapsed(IsolatedShipDamageListener.RECHECK_SECONDS);
        hit(listener, ship("third", ENEMY, 40000f), mock(DamageAPI.class, RETURNS_DEEP_STUBS));

        assertEquals(1, listener.cachedChecks());
    }
}
