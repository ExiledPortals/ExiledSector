package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.MissileSpecAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

class MissileGuidanceTest {

    enum FakeMissileType { ROCKET, MISSILE, BOMB }

    public abstract static class FakeMissile implements MissileSpecAPI {

        FakeMissileType missileType = FakeMissileType.ROCKET;
    }

    private static FakeMissile missileOfType(FakeMissileType missileType) {
        FakeMissile missile = mock(FakeMissile.class, withSettings().useConstructor().defaultAnswer(CALLS_REAL_METHODS));
        missile.missileType = missileType;
        return missile;
    }

    @Test
    void anUnguidedTorpedoBecomesAGuidedMissile() {
        FakeMissile torpedo = missileOfType(FakeMissileType.ROCKET);

        assertTrue(MissileGuidance.guide(torpedo));
        assertEquals(FakeMissileType.MISSILE, torpedo.missileType);
    }

    @Test
    void aMissileThatIsNotAnUnguidedRocketKeepsItsType() {
        FakeMissile bomb = missileOfType(FakeMissileType.BOMB);

        assertFalse(MissileGuidance.guide(bomb));
        assertEquals(FakeMissileType.BOMB, bomb.missileType);
    }
}
