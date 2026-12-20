package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater.AvailableWeaponImpl;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class NpcBurstLeanTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final WeaponSpecAPI antimatterBlaster = TestWeaponSpec.weapon("burst_antimatter").type(WeaponType.ENERGY).damagePerShot(1200f).dps(300f)
            .build();
    private final WeaponSpecAPI heavyBlaster = TestWeaponSpec.weapon("burst_heavyblaster").type(WeaponType.ENERGY).damagePerShot(500f).dps(400f)
            .build();
    private final WeaponSpecAPI pulseLaser = TestWeaponSpec.weapon("burst_pulse").type(WeaponType.ENERGY).damagePerShot(50f).dps(300f).build();
    private final WeaponSpecAPI tacticalLaser = TestWeaponSpec.weapon("burst_beam").type(WeaponType.ENERGY).beam().dps(75f).build();
    private final WeaponSpecAPI ionCannon = TestWeaponSpec.weapon("burst_ion").type(WeaponType.ENERGY).damagePerShot(25f).dps(50f).build();
    private final WeaponSpecAPI railgun = TestWeaponSpec.weapon("burst_railgun").damagePerShot(70f).dps(100f).build();

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        NpcJobs.load();
        game.weapons(antimatterBlaster, heavyBlaster, pulseLaser, tacticalLaser, ionCannon, railgun);
    }

    private static NpcPaletteBiases.ShipToFit shipToFit(ShipHullSpecAPI hullSpec, String jobId) {
        FleetMemberAPI member = TestMember.member().hullSpec(hullSpec).build();
        return new NpcPaletteBiases.ShipToFit(member, TestVariant.create(), jobId, NpcBuildQuality.FACTION, null);
    }

    @Test
    void aPhaseHullLeansOnBurstWhateverJobItRolls() {
        for (String jobId : List.of("escort", "support", "line", "anchor")) {
            NpcBurstLean lean = NpcBurstLean.forShip(shipToFit(TestHullSpec.hullSpec().phase().build(), jobId));

            assertNotNull(lean, jobId);
            assertEquals(NpcJobs.PHASE_BURST_WANT, lean.burstWant(), 0.0001f);
        }
    }

    @Test
    void strikeAndDistractionJobsLeanOnBurstOnAnyHull() {
        for (String jobId : List.of("strike", "distraction")) {
            assertNotNull(NpcBurstLean.forShip(shipToFit(TestHullSpec.hullSpec().build(), jobId)), jobId);
        }
    }

    @Test
    void lineAndAnchorJobsLeanLightlyOnTheBurstTheirJobWants() {
        for (String jobId : List.of("line", "anchor")) {
            NpcBurstLean lean = NpcBurstLean.forShip(shipToFit(TestHullSpec.hullSpec().build(), jobId));

            assertNotNull(lean, jobId);
            assertEquals(NpcJobs.wantedBy(jobId).score(NpcWeaponAxis.BURST), lean.burstWant(), 0.0001f);
            assertEquals(NpcBurstLean.FAVOURED, lean.preferenceFor(railgun), jobId);
        }
    }

    @Test
    void jobsThatWantNoBurstDoNotLeanOnIt() {
        for (String jobId : List.of("escort", "support", "artillery", "pure_carrier")) {
            assertNull(NpcBurstLean.forShip(shipToFit(TestHullSpec.hullSpec().build(), jobId)), jobId);
        }
        assertNull(NpcBurstLean.forShip(shipToFit(TestHullSpec.hullSpec().build(), null)));
    }

    @Test
    void onlyWeaponsWhoseVolleyReachesTheWantedBurstAreFavoured() {
        NpcBurstLean lean = new NpcBurstLean(NpcJobs.PHASE_BURST_WANT);

        for (WeaponSpecAPI burstWeapon : List.of(antimatterBlaster, heavyBlaster)) {
            assertEquals(NpcBurstLean.FAVOURED, lean.preferenceFor(burstWeapon), burstWeapon.getWeaponId());
        }
        for (WeaponSpecAPI steadyWeapon : List.of(pulseLaser, tacticalLaser, ionCannon, railgun)) {
            assertEquals(NpcPaletteBias.NEUTRAL, lean.preferenceFor(steadyWeapon), steadyWeapon.getWeaponId());
        }
    }

    @Test
    void aPhaseEscortListsItsBurstWeaponFirstAmongWeaponsItsJobLeavesEven() {
        List<AvailableWeapon> palette = List.of(available(pulseLaser), available(tacticalLaser), available(antimatterBlaster));

        List<AvailableWeapon> ordered = NpcWeaponPalette.ordered(palette,
                NpcPaletteBiases.forShip(shipToFit(TestHullSpec.hullSpec().phase().build(), "escort")));

        assertSame(antimatterBlaster, ordered.get(0).getSpec());
        assertEquals(1 + NpcBurstLean.FAVOURED, ordered.stream().filter(weapon -> weapon.getSpec() == antimatterBlaster).count());
    }

    private static AvailableWeapon available(WeaponSpecAPI weapon) {
        return new AvailableWeaponImpl(weapon, 1000);
    }
}
