package exiledsector.skills.npc.weapon;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcRoleProfileTest {

    private static final float TOLERANCE = 1e-6f;

    @Test
    void gapIsWhatIsWantedAndNotProvided() {
        NpcRoleProfile wanted = new NpcRoleProfile(Map.of(NpcWeaponAxis.BURST, 0.8f, NpcWeaponAxis.ARMOUR_CRACKING, 0.7f,
                NpcWeaponAxis.SUSTAIN, 0.2f));
        NpcRoleProfile provided = new NpcRoleProfile(Map.of(NpcWeaponAxis.BURST, 0.3f, NpcWeaponAxis.SUSTAIN, 0.9f, NpcWeaponAxis.RANGE, 1f));

        NpcRoleProfile gap = wanted.gapLeftBy(provided);

        assertEquals(0.5f, gap.score(NpcWeaponAxis.BURST), TOLERANCE);
        assertEquals(0.7f, gap.score(NpcWeaponAxis.ARMOUR_CRACKING), TOLERANCE);
        assertEquals(0f, gap.score(NpcWeaponAxis.SUSTAIN));
        assertEquals(0f, gap.score(NpcWeaponAxis.RANGE));
        assertFalse(gap.scoreByAxis().containsKey(NpcWeaponAxis.SUSTAIN));
    }

    @Test
    void onlyThePartOfAWeaponThatFillsTheGapOverlapsIt() {
        NpcRoleProfile gap = new NpcRoleProfile(Map.of(NpcWeaponAxis.BURST, 0.5f, NpcWeaponAxis.ARMOUR_CRACKING, 0.7f));
        NpcRoleProfile harpoon = new NpcRoleProfile(Map.of(NpcWeaponAxis.BURST, 0.8f, NpcWeaponAxis.ARMOUR_CRACKING, 0.4f,
                NpcWeaponAxis.RANGE, 1f));

        NpcRoleProfile filled = gap.overlap(harpoon);

        assertEquals(0.5f, filled.score(NpcWeaponAxis.BURST), TOLERANCE);
        assertEquals(0.4f, filled.score(NpcWeaponAxis.ARMOUR_CRACKING), TOLERANCE);
        assertEquals(0f, filled.score(NpcWeaponAxis.RANGE));
        assertEquals(0.9f, filled.total(), TOLERANCE);
    }

    @Test
    void sumsAndScalesAxisByAxis() {
        NpcRoleProfile first = new NpcRoleProfile(Map.of(NpcWeaponAxis.BURST, 0.5f));
        NpcRoleProfile second = new NpcRoleProfile(Map.of(NpcWeaponAxis.BURST, 0.25f, NpcWeaponAxis.RANGE, 1f));

        NpcRoleProfile summed = first.plus(second).scaled(2f);

        assertEquals(1.5f, summed.score(NpcWeaponAxis.BURST), TOLERANCE);
        assertEquals(2f, summed.score(NpcWeaponAxis.RANGE), TOLERANCE);
        assertTrue(NpcRoleProfile.NONE.isEmpty());
        assertEquals(NpcRoleProfile.NONE, new NpcRoleProfile(Map.of(NpcWeaponAxis.BURST, 0f)));
    }
}
