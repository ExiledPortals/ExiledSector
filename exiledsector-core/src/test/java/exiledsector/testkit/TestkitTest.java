package exiledsector.testkit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.ModSettings;
import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TestkitTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void statsHoldRealStatsThatKeepTheirModifiers() {
        MutableShipStatsAPI stats = TestStats.create();

        stats.getVentRateMult().modifyPercent("a", 50f);
        stats.getMaxSpeed().setBaseValue(100f);
        stats.getMaxSpeed().modifyFlat("b", 20f);
        stats.getArmorBonus().modifyPercent("c", 10f);
        stats.getDynamic().getMod("key").modifyFlat("d", 5f);

        assertEquals(1.5f, stats.getVentRateMult().getModifiedValue(), 1e-6f);
        assertEquals(120f, stats.getMaxSpeed().getModifiedValue(), 1e-6f);
        assertEquals(110f, stats.getArmorBonus().computeEffective(100f), 1e-4f);
        assertEquals(5f, stats.getDynamic().getValue("key", 0f), 1e-6f);
    }

    @Test
    void weaponsCostWhatTheShipsOrdnanceModsLeaveOfTheirPointsLikeTheGame() {
        WeaponSpecAPI mediumBallistic = TestWeaponSpec.weapon("medium_ballistic").size(WeaponSize.MEDIUM).ordnancePoints(10f).build();
        WeaponSpecAPI smallPointDefenseBeam = TestWeaponSpec.weapon("small_pd_beam").type(WeaponType.ENERGY).beam().hints(AIHints.PD)
                .ordnancePoints(5f).build();
        MutableShipStatsAPI shipStats = TestStats.create();

        shipStats.getDynamic().getMod("medium_ballistic_mod").modifyFlat("integration", -4f);
        shipStats.getDynamic().getMod("small_energy_mod").modifyFlat("integration", -1f);
        shipStats.getDynamic().getMod("small_beam_mod").modifyFlat("integration", -1f);
        shipStats.getDynamic().getMod("small_pd_mod").modifyFlat("integration", -5f);

        assertEquals(10f, mediumBallistic.getOrdnancePointCost(null), 1e-6f);
        assertEquals(6f, mediumBallistic.getOrdnancePointCost(null, shipStats), 1e-6f);
        assertEquals(0f, smallPointDefenseBeam.getOrdnancePointCost(null, shipStats), 1e-6f);
    }

    @Test
    void variantsKeepBuiltInAndPermanentModsLikeTheGame() {
        ShipVariantAPI variant = TestVariant.variant().builtInMods("built_in").mods("fitted").build();

        variant.addPermaMod("perma", true);
        variant.removeMod("built_in");
        variant.removeMod("perma");
        variant.removeMod("fitted");

        assertTrue(variant.hasHullMod("built_in"));
        assertTrue(variant.hasHullMod("perma"));
        assertFalse(variant.hasHullMod("fitted"));
        assertTrue(variant.getSMods().contains("perma"));
        assertEquals(java.util.List.of(), variant.getNonBuiltInHullmods());
    }

    @Test
    void registeredWeaponsKeepEarlierSpecificWeaponStubs() {
        WeaponSpecAPI earlier = mock(WeaponSpecAPI.class);
        when(game.settings().getWeaponSpec("earlier")).thenReturn(earlier);
        WeaponSpecAPI registered = TestWeaponSpec.weapon("registered").build();

        game.weapons(registered);

        assertSame(earlier, Global.getSettings().getWeaponSpec("earlier"));
        assertSame(registered, Global.getSettings().getWeaponSpec("registered"));
        assertEquals(java.util.List.of(registered), Global.getSettings().getAllWeaponSpecs());
    }

    @Test
    void variantsFitAndClearWeaponsThroughTheApi() {
        WeaponSpecAPI vulcan = TestWeaponSpec.weapon("vulcan").build();
        WeaponSpecAPI mauler = TestWeaponSpec.weapon("heavymauler").build();
        game.weapons(vulcan, mauler);
        ShipVariantAPI variant = TestVariant.variant().weapon("pd", vulcan).build();

        variant.addWeapon("main", "heavymauler");
        variant.clearSlot("pd");

        assertEquals(java.util.List.of("main"), variant.getFittedWeaponSlots());
        assertEquals("heavymauler", variant.getWeaponId("main"));
        assertSame(mauler, variant.getWeaponSpec("main"));
        assertNull(variant.getWeaponId("pd"));
        assertNull(variant.getWeaponSpec("pd"));

        variant.clearWeapons();
        assertTrue(variant.getFittedWeaponSlots().isEmpty());
    }

    @Test
    void shipsLinkTheirStatsVariantAndMemberAndHoldListeners() {
        FleetMemberAPI member = TestMember.member("m1").hullSize(HullSize.CRUISER).build();
        ShipAPI ship = TestShip.ship("s1").member(member).dynamic("key", 3f).build();

        ship.addListener("listener");

        assertSame(ship, ship.getMutableStats().getEntity());
        assertSame(member.getVariant(), ship.getVariant());
        assertEquals(HullSize.CRUISER, ship.getHullSize());
        assertEquals("m1", ship.getFleetMemberId());
        assertEquals(3f, ship.getMutableStats().getDynamic().getValue("key", 0f), 1e-6f);
        assertEquals(java.util.List.of("listener"), ship.getListeners(String.class));
        assertTrue(ship.isAlive());
    }

    @Test
    void theGameStubsOnlyWhatATestTouches() {
        assertNull(Global.getSector());
        assertNull(Global.getCombatEngine());

        game.memory().set("$flag", true);
        game.combat().add(TestShip.create());

        assertTrue(Global.getSector().getMemoryWithoutUpdate().getBoolean("$flag"));
        assertEquals(1, Global.getCombatEngine().getShips().size());
    }

    @Test
    void lunaSettingsAnswerFromTheirSetValues() {
        game.luna().set("someField", 7);

        assertEquals(7, LunaSettings.getInt(ExiledSector.MOD_ID, "someField"));
        assertNull(LunaSettings.getInt(ExiledSector.MOD_ID, "otherField"));
        assertEquals(7, ModSettings.intOr("someField", 3));
    }

    @Test
    void variantsListBuiltInWingsBeforeFittedOnes() {
        ShipVariantAPI variant = TestVariant.variant().hullSpec(TestHullSpec.hullSpec().builtInWings("built_wing").build()).wings("fitted_wing").build();

        assertEquals(java.util.List.of("built_wing", "fitted_wing"), variant.getWings());
        assertEquals(java.util.List.of("fitted_wing"), variant.getNonBuiltInWings());
        assertEquals(java.util.List.of("built_wing", "fitted_wing"), variant.clone().getWings());
    }

    @Test
    void fleetsHoldTheirMembers() {
        FleetMemberAPI member = TestMember.create();
        CampaignFleetAPI fleet = TestFleet.of(member);

        assertEquals(java.util.List.of(member), fleet.getFleetData().getMembersListCopy());
        assertSame(fleet.getFleetData(), member.getFleetData());
    }
}
