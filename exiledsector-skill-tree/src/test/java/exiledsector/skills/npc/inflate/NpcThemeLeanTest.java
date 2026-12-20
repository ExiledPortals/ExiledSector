package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.theme.NpcFleetTheme;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcThemeLeanTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final WeaponSpecAPI pulseLaser = TestWeaponSpec.weapon("theme_pulse").type(WeaponType.ENERGY).build();
    private final WeaponSpecAPI strikeTorpedo = TestWeaponSpec.weapon("theme_torpedo").type(WeaponType.MISSILE).hints(AIHints.STRIKE).build();
    private final WeaponSpecAPI autocannon = TestWeaponSpec.weapon("theme_autocannon").type(WeaponType.BALLISTIC).build();

    @BeforeEach
    void setUp() {
        game.weapons(pulseLaser, strikeTorpedo, autocannon);
    }

    private static NpcFleetTheme themeLeaningOn(Map<String, Float> weaponBias) {
        return new NpcFleetTheme("theme", Map.of(), Map.of(), Map.of(), Map.of(), weaponBias, Map.of(), Map.of(), false);
    }

    @Test
    void aThemeFavoursWeaponsCarryingItsStrongestWeaponTags() {
        NpcThemeLean lean = NpcThemeLean.of(themeLeaningOn(Map.of("energy", 2f, "strike", 2f, "ballistic", 1f)));

        assertEquals(Set.of("energy", "strike"), lean.leanedTags());
        assertEquals(NpcThemeLean.FAVOURED, lean.preferenceFor(pulseLaser));
        assertEquals(NpcThemeLean.FAVOURED, lean.preferenceFor(strikeTorpedo));
        assertEquals(NpcPaletteBias.NEUTRAL, lean.preferenceFor(autocannon));
    }

    @Test
    void noThemeOrAThemeWithoutAWeaponLeanAddsNoBias() {
        assertNull(NpcThemeLean.of(null));
        assertNull(NpcThemeLean.of(themeLeaningOn(Map.of())));
    }
}
