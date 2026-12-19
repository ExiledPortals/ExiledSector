package exiledsector.skills.npc.splash;

import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcKindredWeaponsTest {

    private static NpcSplashPool.Candidate foreign(String weaponId, float fit) {
        return new NpcSplashPool.Candidate(TestWeaponSpec.weapon(weaponId).build(), null, fit);
    }

    @Test
    void theClosestQuarterOfForeignWeaponsAboveTheSplashFitAreKindred() {
        List<NpcSplashPool.Candidate> foreign = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            foreign.add(foreign("weapon" + index, 0.5f + 0.05f * index));
        }

        List<String> kindred = NpcKindredWeapons.closest(foreign).stream().map(NpcSplashPool.Candidate::weaponId).toList();

        assertEquals(List.of("weapon7", "weapon6"), kindred);
    }

    @Test
    void aWeaponInTheClosestQuarterBelowTheSplashFitIsNotKindred() {
        List<NpcSplashPool.Candidate> foreign = List.of(foreign("close", NpcSplashPool.MIN_FIT + 0.01f), foreign("loose", NpcSplashPool.MIN_FIT - 0.01f),
                foreign("far", 0.2f), foreign("farther", 0.1f), foreign("farthest", 0.05f));

        assertEquals(List.of("close"), NpcKindredWeapons.closest(foreign).stream().map(NpcSplashPool.Candidate::weaponId).toList());
    }

    @Test
    void kindredWeaponsTakeAtMostTheirShareOfAShipsPalette() {
        assertEquals(0, NpcKindredWeapons.roomBeside(2));
        assertEquals(3, NpcKindredWeapons.roomBeside(7));
        assertEquals(6, NpcKindredWeapons.roomBeside(14));
    }
}
