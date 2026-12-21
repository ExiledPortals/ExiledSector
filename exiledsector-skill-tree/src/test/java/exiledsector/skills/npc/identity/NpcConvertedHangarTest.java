package exiledsector.skills.npc.identity;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.TestCsv;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NpcConvertedHangarTest {

    private static final int ROLLS = 200;
    private static final float NO_LEAN = 1f;
    private static final float CARRIER_THEME_LEAN = 2f;

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.load(NpcConvertedHangar.HULL_SIZE_COLUMN, NpcConvertedHangar.DATA_PATH, NpcCohesionData.rows(NpcConvertedHangar.DATA_PATH),
                NpcConvertedHangar::load);
    }

    private static FleetMemberAPI warship(ShipHullSpecAPI hullSpec, ShipVariantAPI template) {
        return TestMember.member("warship").hullSize(hullSpec.getHullSize()).hullSpec(hullSpec).variant(template).build();
    }

    private static ShipHullSpecAPI hull(HullSize hullSize) {
        return TestHullSpec.hullSpec().hullSize(hullSize).build();
    }

    private static boolean possibleOn(ShipHullSpecAPI hullSpec, ShipVariantAPI template) {
        return NpcConvertedHangar.possibleOn(warship(hullSpec, template), template);
    }

    private static boolean possibleOn(ShipHullSpecAPI hullSpec) {
        return possibleOn(hullSpec, TestVariant.variant().hullSpec(hullSpec).build());
    }

    @Test
    void theChanceFollowsTheFleetsStrikecraftLeanAndIsZeroWithoutOne() {
        assertEquals(0f, NpcConvertedHangar.chance(HullSize.DESTROYER, NO_LEAN));
        assertEquals(0.05f, NpcConvertedHangar.chance(HullSize.DESTROYER, 1.5f), 1e-6);
        assertEquals(0.15f, NpcConvertedHangar.chance(HullSize.CRUISER, CARRIER_THEME_LEAN), 1e-6);
        assertEquals(0f, NpcConvertedHangar.chance(HullSize.FRIGATE, CARRIER_THEME_LEAN));
        assertEquals(1.5f, NpcConvertedHangar.strikecraftLean(Map.of("strikecraft", 1.5f), Map.of()));
        assertEquals(CARRIER_THEME_LEAN, NpcConvertedHangar.strikecraftLean(Map.of("strikecraft", 1.5f), Map.of("strikecraft", CARRIER_THEME_LEAN)));
        assertEquals(NO_LEAN, NpcConvertedHangar.strikecraftLean(Map.of("ballistic", 2f), Map.of()));
    }

    @Test
    void onlyStrikecraftLeaningFleetsConvertAndOnlySomeOfTheirShips() {
        ShipHullSpecAPI destroyer = hull(HullSize.DESTROYER);
        ShipVariantAPI template = TestVariant.variant().hullSpec(destroyer).build();
        FleetMemberAPI member = warship(destroyer, template);
        Random random = new Random(1L);
        int leaningConversions = 0;
        for (int roll = 0; roll < ROLLS; roll++) {
            assertFalse(NpcConvertedHangar.rolls(member, template, NO_LEAN, random), "roll " + roll);
            leaningConversions += NpcConvertedHangar.rolls(member, template, CARRIER_THEME_LEAN, random) ? 1 : 0;
        }

        assertTrue(leaningConversions > 0 && leaningConversions < ROLLS / 4, "conversions " + leaningConversions);
    }

    @Test
    void aWarshipWithoutBaysMayConvertButVanillasForbiddenHullsNever() {
        ShipHullSpecAPI withBays = hull(HullSize.CRUISER);
        when(withBays.getFighterBays()).thenReturn(2);
        ShipHullSpecAPI highDeploymentCost = hull(HullSize.CRUISER);
        when(highDeploymentCost.getCRToDeploy()).thenReturn(80f);
        ShipHullSpecAPI phase = TestHullSpec.hullSpec().hullSize(HullSize.CRUISER).phase().build();
        ShipHullSpecAPI station = hull(HullSize.CAPITAL_SHIP);

        assertTrue(possibleOn(hull(HullSize.DESTROYER)));
        assertTrue(possibleOn(hull(HullSize.CAPITAL_SHIP)));
        assertFalse(possibleOn(hull(HullSize.FRIGATE)));
        assertFalse(possibleOn(withBays));
        assertFalse(possibleOn(highDeploymentCost));
        assertFalse(possibleOn(phase));
        assertFalse(NpcConvertedHangar.possibleOn(TestMember.member("station").hullSize(HullSize.CAPITAL_SHIP).hullSpec(station).station().build(),
                TestVariant.variant().hullSpec(station).build()));
        assertFalse(NpcConvertedHangar.possibleOn(TestMember.member("tanker").hullSize(HullSize.CRUISER).hullSpec(hull(HullSize.CRUISER))
                .civilian().build(), TestVariant.variant().hullSpec(hull(HullSize.CRUISER)).build()));
    }

    @Test
    void safetyOverridesBuildsModularShipsAndConvertedCargoBaysNeverConvert() {
        ShipHullSpecAPI cruiser = hull(HullSize.CRUISER);

        assertFalse(possibleOn(cruiser, TestVariant.variant().hullSpec(cruiser).mods(HullMods.SAFETYOVERRIDES).build()));
        assertFalse(possibleOn(cruiser, TestVariant.variant().hullSpec(cruiser).mods(HullMods.CONVERTED_BAY).build()));
        assertFalse(possibleOn(cruiser, TestVariant.variant().hullSpec(cruiser)
                .module("module_slot", TestVariant.variant().hullSize(HullSize.DESTROYER).build()).build()));
    }

    @Test
    void aConvertedHangarBayLeavesTheShipAGunshipWhoseStrikecraftNodesAreASupplement() {
        NpcWeaponShare cannon = NpcWeaponShare.of(List.of(new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false,
                DamageType.KINETIC)), NpcWeaponShare.WingShares.NONE);
        Map<WeaponType, Float> oneMediumMount = Map.of(WeaponType.BALLISTIC, 2f);
        NpcHullFrame convertedFrame = new NpcHullFrame(false, false, 1, false, oneMediumMount, 1);
        NpcHullFrame realBayFrame = new NpcHullFrame(false, false, 1, false, oneMediumMount, 0);
        SkillType strikecraftNode = type("hangar_strikecraft", SkillTier.SMALL).tags(List.of("strikecraft")).build();

        NpcBuildIdentity converted = NpcBuildIdentity.focusOf(cannon, convertedFrame).withRole(null,
                ShipProfileFixture.of(HullSize.DESTROYER, ShieldType.FRONT).fighterBays(1).build(), false, new Random(1L),
                NpcSupplements.Source.NO_GAPS);

        assertEquals(NpcBuildIdentity.Frame.BATTLECARRIER, NpcBuildIdentity.focusOf(cannon, realBayFrame).frame());
        assertEquals(NpcBuildIdentity.Frame.GUNSHIP, converted.frame());
        assertTrue(converted.convertedHangar());
        assertEquals(NpcBuildIdentity.FamilyFit.SUPPLEMENT, converted.familyFit(strikecraftNode));
    }
}
