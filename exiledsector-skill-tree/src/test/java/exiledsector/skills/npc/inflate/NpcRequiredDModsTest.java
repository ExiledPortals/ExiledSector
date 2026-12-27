package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.DModManager;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import exiledsector.skills.npc.plan.NpcBuildaround;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

class NpcRequiredDModsTest {

    private static final String COMPROMISED_ARMOR = "comp_armor";
    private static final String COMPROMISED_HULL = "comp_hull";
    private static final String FAULTY_GRID = "faulty_grid";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void aShipShortOfTheCountIsToppedUpWithTheMissingDMods() {
        game.dMods(COMPROMISED_ARMOR);
        ShipVariantAPI variant = TestVariant.variant().permaMods(COMPROMISED_ARMOR).build();
        FleetMemberAPI member = TestMember.member().variant(variant).build();
        Random random = new Random(1L);
        try (MockedStatic<DModManager> dModManager = Mockito.mockStatic(DModManager.class, Mockito.CALLS_REAL_METHODS)) {
            dModManager.when(() -> DModManager.setDHull(variant)).thenReturn(true);
            dModManager.when(() -> DModManager.addDMods(any(FleetMemberAPI.class), anyBoolean(), anyInt(), any(Random.class))).thenAnswer(invocation -> null);

            NpcRequiredDMods.install(member, 5, random);

            dModManager.verify(() -> DModManager.setDHull(variant));
            dModManager.verify(() -> DModManager.addDMods(member, true, 4, random));
        }
    }

    @Test
    void vanillaDModRollingFillsTheCountFromTheDamageDModsWhenNoModReplacesIt() {
        game.dMods(COMPROMISED_ARMOR, COMPROMISED_HULL, FAULTY_GRID);
        for (String dModId : List.of(COMPROMISED_ARMOR, COMPROMISED_HULL, FAULTY_GRID)) {
            when(game.hullMod(dModId).getTags()).thenReturn(Set.of(Tags.HULLMOD_DMOD, Tags.HULLMOD_DAMAGE));
        }
        ShipHullSpecAPI cruiser = TestHullSpec.of(HullSize.CRUISER);
        when(game.settings().getHullSpec(anyString())).thenReturn(cruiser);
        ShipVariantAPI variant = TestVariant.of(cruiser);
        FleetMemberAPI member = TestMember.member().variant(variant).build();

        NpcRequiredDMods.install(member, 2, new Random(1L));

        assertEquals(2, DModManager.getNumDMods(variant));
    }

    @Test
    void aShipOverTheCountLosesItsExtraDModsButKeepsBuiltInOnes() {
        game.dMods(COMPROMISED_ARMOR, COMPROMISED_HULL, FAULTY_GRID);
        ShipVariantAPI variant = TestVariant.variant().builtInMods(FAULTY_GRID).permaMods(COMPROMISED_ARMOR, COMPROMISED_HULL).build();
        FleetMemberAPI member = TestMember.member().variant(variant).build();
        try (MockedStatic<DModManager> dModManager = Mockito.mockStatic(DModManager.class, Mockito.CALLS_REAL_METHODS)) {
            dModManager.when(() -> DModManager.removeDMod(any(ShipVariantAPI.class), ArgumentMatchers.anyString()))
                    .thenAnswer(invocation -> {
                        variant.removePermaMod(invocation.getArgument(1));
                        return null;
                    });

            NpcRequiredDMods.install(member, 1, new Random(1L));

            assertEquals(1, DModManager.getNumDMods(variant));
            assertTrue(variant.getHullMods().contains(FAULTY_GRID));
        }
    }

    @Test
    void aShipWithoutADModCountOrAStationIsLeftAlone() {
        game.dMods(COMPROMISED_ARMOR);
        ShipVariantAPI variant = TestVariant.variant().permaMods(COMPROMISED_ARMOR).build();
        FleetMemberAPI member = TestMember.member().variant(variant).build();
        FleetMemberAPI station = TestMember.member().variant(TestVariant.create()).station().build();
        try (MockedStatic<DModManager> dModManager = Mockito.mockStatic(DModManager.class, Mockito.CALLS_REAL_METHODS)) {
            NpcRequiredDMods.install(member, NpcBuildaround.ANY_D_MODS, new Random(1L));
            NpcRequiredDMods.install(station, 5, new Random(1L));

            dModManager.verify(() -> DModManager.addDMods(any(FleetMemberAPI.class), anyBoolean(), anyInt(), any(Random.class)), never());
            dModManager.verify(() -> DModManager.removeDMod(any(ShipVariantAPI.class), ArgumentMatchers.anyString()), never());
        }
    }
}
