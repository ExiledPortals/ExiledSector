package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashSet;
import java.util.List;

import static exiledsector.skills.npc.inflate.NpcTestWeapons.LONG_RANGE;
import static exiledsector.skills.npc.inflate.NpcTestWeapons.MIDDLE_RANGE;
import static exiledsector.skills.npc.inflate.NpcTestWeapons.SHORT_RANGE;
import static exiledsector.skills.npc.inflate.NpcTestWeapons.available;
import static exiledsector.skills.npc.inflate.NpcTestWeapons.weapon;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class NpcWeaponPaletteTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final AvailableWeapon shortGun = available(weapon("short_gun", SHORT_RANGE));
    private final AvailableWeapon middleGun = available(weapon("middle_gun", MIDDLE_RANGE));
    private final AvailableWeapon longGun = available(weapon("long_gun", LONG_RANGE));
    private final AvailableWeapon pointDefenseGun = available(weapon("pd_gun", MIDDLE_RANGE, AIHints.PD));
    private final AvailableWeapon strikeGun = available(weapon("strike_gun", MIDDLE_RANGE, AIHints.STRIKE));
    private final List<AvailableWeapon> palette = List.of(shortGun, middleGun, longGun, pointDefenseGun, strikeGun);

    private List<AvailableWeapon> orderedFor(String jobId, ShipVariantAPI template) {
        return NpcWeaponPalette.ordered(palette, NpcPaletteBiases.forShip(new NpcPaletteBiases.ShipToFit(TestMember.create(), template, jobId, NpcBuildQuality.FACTION, null)));
    }

    private List<AvailableWeapon> orderedFor(String jobId) {
        return orderedFor(jobId, TestVariant.create());
    }

    private static void assertFavouredFirstAndNothingAdded(AvailableWeapon favoured, List<AvailableWeapon> palette, List<AvailableWeapon> ordered) {
        assertSame(favoured, ordered.get(0));
        assertEquals(1 + NpcPaletteLean.FAVOURED, ordered.stream().filter(weapon -> weapon == favoured).count());
        assertEquals(new HashSet<>(palette), new HashSet<>(ordered));
        assertEquals(palette.size() + NpcPaletteLean.FAVOURED, ordered.size());
    }

    @Test
    void artilleryJobsListLongRangeWeaponsFirstAndMoreOften() {
        assertFavouredFirstAndNothingAdded(longGun, palette, orderedFor("artillery"));
    }

    @Test
    void safetyOverridesBuildsListShortRangeWeaponsFirstWhateverTheirJob() {
        ShipVariantAPI overridden = TestVariant.variant().mods(HullMods.SAFETYOVERRIDES).build();

        assertFavouredFirstAndNothingAdded(shortGun, palette, orderedFor("artillery", overridden));
    }

    @Test
    void escortAndSupportJobsListPointDefenseFirst() {
        assertFavouredFirstAndNothingAdded(pointDefenseGun, palette, orderedFor("escort"));
        assertFavouredFirstAndNothingAdded(pointDefenseGun, palette, orderedFor("support"));
    }

    @Test
    void strikeAndDistractionJobsListStrikeWeaponsFirst() {
        for (String strikeJob : List.of("strike", "distraction")) {
            assertFavouredFirstAndNothingAdded(strikeGun, palette, orderedFor(strikeJob));
        }
    }

    @Test
    void jobsWithoutALeanLeaveThePaletteAsVanillaBuiltIt() {
        for (String plainJob : List.of("line", "anchor", "pure_carrier")) {
            assertSame(palette, orderedFor(plainJob));
        }
        assertSame(palette, orderedFor(null));
    }

    @Test
    void unfavouredWeaponsKeepTheirVanillaOrder() {
        List<AvailableWeapon> ordered = orderedFor("artillery");

        assertEquals(List.of(longGun, longGun, shortGun, middleGun, pointDefenseGun, strikeGun), ordered);
    }

    @Test
    void stackedPreferencesAreCappedAtTwoExtraListings() {
        NpcPaletteBias strong = weapon -> weapon == longGun.getSpec() ? 5 : NpcPaletteBias.NEUTRAL;

        List<AvailableWeapon> ordered = NpcWeaponPalette.ordered(palette, List.of(strong));

        assertEquals(1 + NpcWeaponPalette.MAX_EXTRA_LISTINGS, ordered.stream().filter(weapon -> weapon == longGun).count());
    }

    @Test
    void aDislikedWeaponStaysInThePaletteButMovesLast() {
        NpcPaletteBias dislike = weapon -> weapon == shortGun.getSpec() ? -1 : NpcPaletteBias.NEUTRAL;

        List<AvailableWeapon> ordered = NpcWeaponPalette.ordered(palette, List.of(dislike));

        assertSame(shortGun, ordered.get(ordered.size() - 1));
        assertEquals(palette.size(), ordered.size());
    }
}
