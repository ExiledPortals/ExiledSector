package exiledsector.skills.tags;

import com.fs.starfarer.api.ModSpecAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipSystemSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ShipProfileTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static FleetMemberAPI member(HullSize hullSize, ShieldType shieldType, int fighterBays,
                                         ShipVariantAPI variant, boolean flagship) {
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getHullSize()).thenReturn(hullSize);
        when(hullSpec.getShieldType()).thenReturn(shieldType);
        when(hullSpec.getFighterBays()).thenReturn(fighterBays);
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getHullSpec()).thenReturn(hullSpec);
        when(member.getVariant()).thenReturn(variant);
        when(member.isFlagship()).thenReturn(flagship);
        return member;
    }

    private static WeaponSpecAPI weapon(WeaponType type, boolean beam) {
        WeaponSpecAPI spec = mock(WeaponSpecAPI.class);
        when(spec.getType()).thenReturn(type);
        when(spec.isBeam()).thenReturn(beam);
        return spec;
    }

    private static WeaponSpecAPI beam(WeaponType type, AIHints first, AIHints... rest) {
        WeaponSpecAPI spec = weapon(type, true);
        when(spec.getAIHints()).thenReturn(EnumSet.of(first, rest));
        return spec;
    }

    private static ShipVariantAPI variant(WeaponSpecAPI... specs) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        List<String> slotIds = new ArrayList<>();
        for (int i = 0; i < specs.length; i++) {
            String slotId = "WS000" + i;
            slotIds.add(slotId);
            when(variant.getWeaponSpec(slotId)).thenReturn(specs[i]);
        }
        when(variant.getFittedWeaponSlots()).thenReturn(slotIds);
        return variant;
    }

    private static FleetMemberAPI withFlightDecks(FleetMemberAPI member, int flightDecks) {
        when(member.getStats()).thenReturn(mock(MutableShipStatsAPI.class));
        when(member.getNumFlightDecks()).thenReturn(flightDecks);
        return member;
    }

    private static Set<WeaponKind> kindsOf(ShipVariantAPI variant) {
        return ShipProfile.of(member(HullSize.CRUISER, ShieldType.FRONT, 0, variant, false)).weaponKinds();
    }

    @Test
    void aShipIsAutomatedByTheHullmodOrTheAutomatedTagOnItsVariantOrHull() {
        ShipVariantAPI crewed = variant();
        ShipVariantAPI hullmod = variant();
        when(hullmod.hasHullMod(HullMods.AUTOMATED)).thenReturn(true);
        ShipVariantAPI variantTag = variant();
        when(variantTag.hasTag(Tags.AUTOMATED)).thenReturn(true);
        ShipVariantAPI hullTag = variant();
        ShipHullSpecAPI taggedHull = mock(ShipHullSpecAPI.class);
        when(taggedHull.hasTag(Tags.AUTOMATED)).thenReturn(true);
        when(hullTag.getHullSpec()).thenReturn(taggedHull);

        assertFalse(ShipProfile.of(member(HullSize.CRUISER, ShieldType.FRONT, 0, crewed, false)).automated());
        assertTrue(ShipProfile.of(member(HullSize.CRUISER, ShieldType.FRONT, 0, hullmod, false)).automated());
        assertTrue(ShipProfile.automated(variantTag));
        assertTrue(ShipProfile.automated(hullTag));
        assertFalse(ShipProfile.automated(null));
    }

    @Test
    void onlyAConcordShiftSystemLetsANonPhaseHullTakePhaseNodes() {
        FleetMemberAPI concord = member(HullSize.DESTROYER, ShieldType.OMNI, 0, variant(), false);
        when(concord.getHullSpec().getShipSystemId()).thenReturn("sotf_concordshift");
        FleetMemberAPI otherSystem = member(HullSize.DESTROYER, ShieldType.OMNI, 0, variant(), false);
        when(otherSystem.getHullSpec().getShipSystemId()).thenReturn("phaseteleporter");

        ShipProfile concordProfile = ShipProfile.of(concord);
        assertTrue(concordProfile.concordShift());
        assertTrue(concordProfile.allowsPhaseNodes());
        assertFalse(concordProfile.phaseHull());
        assertFalse(ShipProfile.of(otherSystem).allowsPhaseNodes());
    }

    @Test
    void aFittedShieldShuntLeavesTheNpcShipWithoutShields() {
        ShipVariantAPI variant = variant();
        when(variant.hasHullMod(HullMods.SHIELD_SHUNT)).thenReturn(true);

        assertEquals(ShieldType.NONE, ShipProfile.of(member(HullSize.CRUISER, ShieldType.OMNI, 0, variant, false)).shieldType());
    }

    @Test
    void readsHullSizeAndShieldTypeFromTheHullSpecAndFighterBaysAndFlagshipFromTheMember() {
        ShipProfile profile = ShipProfile.of(withFlightDecks(member(HullSize.CAPITAL_SHIP, ShieldType.PHASE, 3, variant(), true), 3));

        assertEquals(HullSize.CAPITAL_SHIP, profile.hullSize());
        assertEquals(ShieldType.PHASE, profile.shieldType());
        assertEquals(3, profile.fighterBays());
        assertTrue(profile.flagship());
        assertTrue(profile.weaponKinds().isEmpty());
    }

    @Test
    void phaseAndBaseArmorComeFromTheHullSpecNotTheDefenceType() {
        FleetMemberAPI damperShip = member(HullSize.FRIGATE, ShieldType.PHASE, 0, variant(), false);
        when(damperShip.getHullSpec().getArmorRating()).thenReturn(600f);
        FleetMemberAPI phaseShip = member(HullSize.FRIGATE, ShieldType.PHASE, 0, variant(), false);
        when(phaseShip.getHullSpec().isPhase()).thenReturn(true);

        ShipProfile damper = ShipProfile.of(damperShip);

        assertFalse(damper.phaseHull());
        assertEquals(600f, damper.baseArmor());
        assertTrue(ShipProfile.of(phaseShip).phaseHull());
    }

    @Test
    void fighterBaysAddedByHullmodsCountEvenWhenTheHullHasNone() {
        ShipProfile profile = ShipProfile.of(withFlightDecks(member(HullSize.CRUISER, ShieldType.FRONT, 0, variant(), false), 1));

        assertEquals(1, profile.fighterBays());
        assertNull(NodeRequirements.firstUnmet(List.of("req_strikecraft_bays"), profile));
    }

    @Test
    void fighterBaysRemovedByHullmodsAreNotCounted() {
        ShipProfile profile = ShipProfile.of(withFlightDecks(member(HullSize.CRUISER, ShieldType.FRONT, 2, variant(), false), 0));

        assertEquals(0, profile.fighterBays());
    }

    @Test
    void fighterBaysFallBackToTheHullSpecWhenTheMemberHasNoStats() {
        assertEquals(2, ShipProfile.of(member(HullSize.CRUISER, ShieldType.FRONT, 2, variant(), false)).fighterBays());
    }

    static Stream<Arguments> fittedWeapons() {
        return Stream.of(
                Arguments.of("every fitted weapon kind", Arrays.asList(weapon(WeaponType.BALLISTIC, false), weapon(WeaponType.MISSILE, false),
                        weapon(WeaponType.ENERGY, true), weapon(WeaponType.ENERGY, false)), EnumSet.allOf(WeaponKind.class)),
                Arguments.of("an energy beam is energy and an offensive beam but not non-beam energy", List.of(weapon(WeaponType.ENERGY, true)),
                        EnumSet.of(WeaponKind.ENERGY, WeaponKind.BEAM, WeaponKind.OFFENSIVE_BEAM)),
                Arguments.of("point defense beams are beams but not offensive beams",
                        List.of(beam(WeaponType.ENERGY, AIHints.PD), beam(WeaponType.ENERGY, AIHints.PD_ONLY, AIHints.ANTI_FTR)),
                        EnumSet.of(WeaponKind.ENERGY, WeaponKind.BEAM)),
                Arguments.of("a beam that can also shoot missiles is still an offensive beam",
                        List.of(beam(WeaponType.ENERGY, AIHints.PD_ALSO, AIHints.USE_VS_FRIGATES)),
                        EnumSet.of(WeaponKind.ENERGY, WeaponKind.BEAM, WeaponKind.OFFENSIVE_BEAM)),
                Arguments.of("an offensive beam beside point defense beams makes an offensive beam ship",
                        List.of(beam(WeaponType.ENERGY, AIHints.PD), beam(WeaponType.ENERGY, AIHints.STRIKE)),
                        EnumSet.of(WeaponKind.ENERGY, WeaponKind.BEAM, WeaponKind.OFFENSIVE_BEAM)),
                Arguments.of("a non-beam energy weapon is energy and non-beam energy", List.of(weapon(WeaponType.ENERGY, false)),
                        EnumSet.of(WeaponKind.ENERGY, WeaponKind.NON_BEAM_ENERGY)),
                Arguments.of("a beam of another weapon type is still a beam", List.of(weapon(WeaponType.BALLISTIC, true)),
                        EnumSet.of(WeaponKind.BALLISTIC, WeaponKind.BEAM, WeaponKind.OFFENSIVE_BEAM)),
                Arguments.of("non-combat weapon types and slots without a spec are ignored",
                        Arrays.asList(weapon(WeaponType.DECORATIVE, false), weapon(WeaponType.SYSTEM, false),
                                weapon(WeaponType.DECORATIVE, true), weapon(WeaponType.SYSTEM, true), null),
                        EnumSet.noneOf(WeaponKind.class)),
                Arguments.of("a missing variant has no weapon kinds", null, EnumSet.noneOf(WeaponKind.class)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fittedWeapons")
    void weaponKindsFollowTheFittedWeapons(String scenario, List<WeaponSpecAPI> specs, Set<WeaponKind> expected) {
        ShipVariantAPI fitted = specs == null ? null : variant(specs.toArray(new WeaponSpecAPI[0]));

        assertEquals(expected, kindsOf(fitted));
    }

    @Test
    void aHullIsScriptedWhenABuiltInHullModOrItsSystemComesFromAMod() {
        game.hullMod("vanilla_mod");
        when(game.hullMod("modded_mod").getSourceMod()).thenReturn(mock(ModSpecAPI.class));
        ShipSystemSpecAPI moddedSystem = mock(ShipSystemSpecAPI.class);
        when(moddedSystem.getSourceMod()).thenReturn(mock(ModSpecAPI.class));
        when(game.settings().getShipSystemSpec("vanilla_system")).thenReturn(mock(ShipSystemSpecAPI.class));
        when(game.settings().getShipSystemSpec("modded_system")).thenReturn(moddedSystem);

        assertFalse(ShipProfile.scriptedHull(hull(List.of("vanilla_mod"), "vanilla_system")));
        assertTrue(ShipProfile.scriptedHull(hull(List.of("vanilla_mod", "modded_mod"), "vanilla_system")));
        assertTrue(ShipProfile.scriptedHull(hull(List.of(), "modded_system")));
        assertFalse(ShipProfile.scriptedHull(hull(null, null)));
    }

    private static ShipHullSpecAPI hull(List<String> builtInMods, String systemId) {
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getBuiltInMods()).thenReturn(builtInMods);
        when(hullSpec.getShipSystemId()).thenReturn(systemId);
        return hullSpec;
    }

    @Test
    void weaponKindsAreNeverNullAndCannotBeModified() {
        ShipProfile profile = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.NONE).weaponKinds(null).build();

        assertTrue(profile.weaponKinds().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> profile.weaponKinds().add(WeaponKind.MISSILE));
    }
}
