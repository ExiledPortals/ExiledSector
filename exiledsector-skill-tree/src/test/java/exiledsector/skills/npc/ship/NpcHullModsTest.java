package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class NpcHullModsTest {

    @Test
    void builtInPermaAndSModsArePermanentAndEverythingElseIsRemovable() {
        ShipVariantAPI variant = TestVariant.variant().builtInMods("hbi").mods("heavyarmor", "eccm").permaMods("degraded_engines")
                .sMods("hardenedshieldemitter").build();

        NpcHullMods hullMods = NpcHullMods.of(variant);

        assertEquals(Set.of("eccm", "heavyarmor"), hullMods.removable());
        assertEquals(Set.of("degraded_engines", "hardenedshieldemitter", "hbi"), hullMods.permanent());
        assertEquals(Set.of("degraded_engines", "eccm", "hardenedshieldemitter", "hbi", "heavyarmor"), hullMods.installed());
    }

    @Test
    void hullModsTheSkillTreePlacedItselfAreNeitherKeptNorStrippable() {
        ShipVariantAPI variant = TestVariant.variant().permaMods("safetyoverrides").mods("eccm").tags("exiledSector_installed_safetyoverrides")
                .build();

        NpcHullMods hullMods = NpcHullMods.of(variant);

        assertEquals(Set.of("eccm"), hullMods.removable());
        assertEquals(Set.of(), hullMods.permanent());
    }

    @Test
    void nullCollectionsAndANullVariantAreEmpty() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);

        assertEquals(NpcHullMods.NONE, NpcHullMods.of(variant));
        assertEquals(NpcHullMods.NONE, NpcHullMods.of(null));
    }

    @Test
    void installedIsAFreshCopyThatCanBeModified() {
        NpcHullMods hullMods = new NpcHullMods(Set.of("eccm"), Set.of("hbi"));

        hullMods.installed().remove("eccm");

        assertEquals(Set.of("eccm", "hbi"), hullMods.installed());
    }
}
