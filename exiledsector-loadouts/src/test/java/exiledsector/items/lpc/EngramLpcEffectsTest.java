package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class EngramLpcEffectsTest {

    private static final float TOLERANCE = 0.0001f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private ShipAPI strikecraft;
    private FighterWingAPI wing;

    @BeforeEach
    void setUp() {
        game.combat().elapsed(0f);
        game.combat().listeners();
        strikecraft = TestShip.ship("strikecraft").at(0f, 0f).build();
        wing = mock(FighterWingAPI.class);
        when(wing.getCustomData()).thenReturn(new HashMap<>());
        when(wing.getWingMembers()).thenReturn(List.of(strikecraft));
        when(strikecraft.getWing()).thenReturn(wing);
    }

    private static DamageAPI damage() {
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getModifier()).thenReturn(new MutableStat(1f));
        return damage;
    }

    private static DamagingProjectileAPI shotFrom(boolean pointDefense) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.hasAIHint(AIHints.PD)).thenReturn(pointDefense);
        DamagingProjectileAPI shot = mock(DamagingProjectileAPI.class);
        when(shot.getWeapon()).thenReturn(weapon);
        return shot;
    }

    @Test
    void pointDefenseHitsDealLessDamageToTheStrikecraft() {
        PointDefenseWard ward = new PointDefenseWard(15f);
        DamageAPI pointDefenseHit = damage();
        DamageAPI mainGunHit = damage();

        assertNull(ward.modifyDamageTaken(shotFrom(false), strikecraft, mainGunHit, new Vector2f(), false));
        ward.modifyDamageTaken(shotFrom(true), strikecraft, pointDefenseHit, new Vector2f(), false);

        assertEquals(1f, mainGunHit.getModifier().getModifiedValue(), TOLERANCE);
        assertEquals(0.85f, pointDefenseHit.getModifier().getModifiedValue(), TOLERANCE);
    }

    @Test
    void aShipDestroyedNearTheWingWardsItsStrikecraftForAWhile() {
        WingDeathWard.line().apply(strikecraft, null, "test", 30f);
        WingDeathWard ward = strikecraft.getListeners(WingDeathWard.class).get(0);
        WingDeathWatch deathWatch = game.combat().listeners().getListeners(WingDeathWatch.class).get(0);
        ShipAPI farWreck = TestShip.ship("far").enemy().at(WingDeathWard.WARD_RANGE + 500f, 0f).hitpoints(0f, 1000f).build();
        ShipAPI nearWreck = TestShip.ship("near").enemy().at(500f, 0f).hitpoints(0f, 1000f).build();

        deathWatch.reportDamageApplied(null, farWreck, null);
        assertFalse(WingDeathWard.warded(wing, 0f));
        deathWatch.reportDamageApplied(null, nearWreck, null);
        assertTrue(WingDeathWard.warded(wing, 0f));

        DamageAPI wardedHit = damage();
        ward.modifyDamageTaken(null, strikecraft, wardedHit, new Vector2f(), false);
        assertEquals(0.7f, wardedHit.getModifier().getModifiedValue(), TOLERANCE);

        game.combat().advance(WingDeathWard.WARD_SECONDS + 0.01f);
        DamageAPI laterHit = damage();
        assertNull(ward.modifyDamageTaken(null, strikecraft, laterHit, new Vector2f(), false));
        assertEquals(1f, laterHit.getModifier().getModifiedValue(), TOLERANCE);
    }
}
