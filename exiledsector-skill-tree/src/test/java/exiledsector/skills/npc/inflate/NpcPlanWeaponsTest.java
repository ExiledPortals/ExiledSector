package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcPlanWeaponsTest {

    private static final String KNOWN = "known_cannon";
    private static final String UNKNOWN = "unknown_lance";
    private static final String HIGH_TIER = "high_tier_beam";
    private static final String RESTRICTED = "restricted_gun";
    private static final String SYSTEM_WEAPON = "system_weapon";
    private static final String KEPT_OUT = "kept_out_mg";
    private static final String MISSING = "missing_weapon";

    @RegisterExtension
    final TestGame game = new TestGame();

    private final WeaponSpecAPI knownCannon = TestWeaponSpec.weapon(KNOWN).tier(1).build();
    private final WeaponSpecAPI unknownLance = TestWeaponSpec.weapon(UNKNOWN).tier(1).build();
    private final WeaponSpecAPI highTierBeam = TestWeaponSpec.weapon(HIGH_TIER).tier(3).build();
    private final WeaponSpecAPI restrictedGun = TestWeaponSpec.weapon(RESTRICTED).tier(1).tags("restricted").build();
    private final WeaponSpecAPI systemWeapon = TestWeaponSpec.weapon(SYSTEM_WEAPON).tier(1).hints(AIHints.SYSTEM).build();
    private final WeaponSpecAPI keptOutMg = TestWeaponSpec.weapon(KEPT_OUT).tier(0).build();
    private final FactionAPI faction = mock(FactionAPI.class);

    @BeforeEach
    void setUp() {
        game.weapons(knownCannon, unknownLance, highTierBeam, restrictedGun, systemWeapon, keptOutMg);
        when(faction.knowsWeapon(KNOWN)).thenReturn(true);
        when(faction.knowsWeapon(KEPT_OUT)).thenReturn(true);
    }

    private static NpcElitePlan planWeighing(Map<String, Float> weaponWeights) {
        return new NpcElitePlan("plan", Map.of(), Map.of(), null, weaponWeights, Map.of(), Map.of(), Map.of(), Map.of(), null);
    }

    private static NpcElitePlan everyTestWeapon() {
        return planWeighing(Map.of(KNOWN, 2f, UNKNOWN, 2f, HIGH_TIER, 1f, RESTRICTED, 1f, SYSTEM_WEAPON, 1f, KEPT_OUT, 0f, MISSING, 1f));
    }

    private static DefaultFleetInflaterParams maxTier(Integer tier) {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.maxTier = tier;
        return params;
    }

    @Test
    void aPlanAddsTheWeaponsItWeighsThatTheFactionDoesNotKnowWithinTheFleetsTierAndSplashStops() {
        NpcPlanWeapons planWeapons = NpcPlanWeapons.of(everyTestWeapon(), faction, maxTier(2), false);

        assertEquals(List.of(UNKNOWN), planWeapons.added().stream().map(WeaponSpecAPI::getWeaponId).toList());
        assertEquals(List.of(HIGH_TIER, UNKNOWN), NpcPlanWeapons.of(everyTestWeapon(), faction, maxTier(null), false).added().stream()
                .map(WeaponSpecAPI::getWeaponId).sorted().toList());
    }

    @Test
    void aFleetThatMayNotSplashAddsNoWeaponsButStillKeepsOutItsZeroWeights() {
        NpcPlanWeapons planWeapons = NpcPlanWeapons.of(everyTestWeapon(), faction, maxTier(null), true);

        assertEquals(List.of(), planWeapons.added());
        assertTrue(planWeapons.keepsOut(KEPT_OUT));
        assertFalse(planWeapons.keepsOut(KNOWN));
    }

    @Test
    void thePaletteLosesKeptOutWeaponsAndGainsAddedOnesOnce() {
        NpcPlanWeapons planWeapons = NpcPlanWeapons.of(everyTestWeapon(), faction, maxTier(2), false);
        List<AvailableWeapon> palette = List.of(NpcTestWeapons.available(knownCannon), NpcTestWeapons.available(keptOutMg),
                NpcTestWeapons.available(unknownLance));

        List<String> plannedIds = planWeapons.applyTo(palette).stream().map(AvailableWeapon::getId).toList();

        assertEquals(List.of(KNOWN, UNKNOWN), plannedIds);
    }

    @Test
    void noPlanOrAPlanWithoutWeaponWeightsLeavesThePaletteAlone() {
        List<AvailableWeapon> palette = List.of(NpcTestWeapons.available(knownCannon));

        assertSame(NpcPlanWeapons.NONE, NpcPlanWeapons.of(null, faction, null, false));
        assertSame(NpcPlanWeapons.NONE, NpcPlanWeapons.of(planWeighing(Map.of()), faction, null, false));
        assertSame(palette, NpcPlanWeapons.NONE.applyTo(palette));
    }

    @Test
    void theWeaponLeanPrefersWeaponsByTheirWholeWeight() {
        NpcPlanWeaponLean lean = NpcPlanWeaponLean.of(everyTestWeapon());

        assertEquals(2, lean.preferenceFor(knownCannon));
        assertEquals(1, lean.preferenceFor(highTierBeam));
        assertEquals(NpcPaletteBias.NEUTRAL, lean.preferenceFor(TestWeaponSpec.weapon("unweighed").build()));
        assertNull(NpcPlanWeaponLean.of(planWeighing(Map.of())));
        assertNull(NpcPlanWeaponLean.of(null));
    }
}
