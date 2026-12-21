package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcBurstLeanTest {

    private static final float BASE_BURST_WANT = 0.25f;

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

    private static FleetMemberAPI member(ShipHullSpecAPI hullSpec) {
        return TestMember.member().hullSpec(hullSpec).build();
    }

    @Test
    void aPhaseHullWantsBurstStronglyWhateverJobItRolls() {
        for (String jobId : List.of("escort", "support", "line", "anchor")) {
            assertEquals(NpcJobs.PHASE_BURST_WANT, NpcBurstLean.forShip(member(TestHullSpec.hullSpec().phase().build()), jobId).burstWant(), 0.0001f,
                    jobId);
        }
    }

    @Test
    void strikeAndDistractionJobsWantBurstStronglyOnAnyHull() {
        for (String jobId : List.of("strike", "distraction")) {
            assertEquals(NpcJobs.PHASE_BURST_WANT, NpcBurstLean.forShip(member(TestHullSpec.hullSpec().build()), jobId).burstWant(), 0.0001f, jobId);
        }
    }

    @Test
    void everyOtherJobWantsSomeBurst() {
        for (String jobId : List.of("line", "anchor", "escort", "support", "artillery", "pure_carrier")) {
            assertEquals(BASE_BURST_WANT, NpcBurstLean.forShip(member(TestHullSpec.hullSpec().build()), jobId).burstWant(), 0.0001f, jobId);
        }
    }

    @Test
    void aShipWithoutAJobHasNoBurstLean() {
        assertSame(NpcBurstLean.NONE, NpcBurstLean.forShip(member(TestHullSpec.hullSpec().build()), null));
    }

    @Test
    void withoutABurstWantEveryWeaponWeighsTheSame() {
        for (WeaponSpecAPI weapon : List.of(antimatterBlaster, heavyBlaster, pulseLaser, tacticalLaser, ionCannon, railgun)) {
            assertEquals(1f, NpcBurstLean.NONE.weightFor(weapon), 0.0001f, weapon.getWeaponId());
        }
    }

    @Test
    void burstWeaponsWeighMoreThanSteadyOnes() {
        NpcBurstLean lean = new NpcBurstLean(NpcJobs.PHASE_BURST_WANT);

        for (WeaponSpecAPI burstWeapon : List.of(antimatterBlaster, heavyBlaster)) {
            for (WeaponSpecAPI steadyWeapon : List.of(pulseLaser, tacticalLaser, ionCannon)) {
                assertTrue(lean.weightFor(burstWeapon) > lean.weightFor(steadyWeapon), burstWeapon.getWeaponId() + " over " + steadyWeapon.getWeaponId());
            }
        }
    }

    @Test
    void theBurstWeightGrowsWithTheWant() {
        float lowWantWeight = new NpcBurstLean(BASE_BURST_WANT).weightFor(antimatterBlaster);
        float highWantWeight = new NpcBurstLean(NpcJobs.PHASE_BURST_WANT).weightFor(antimatterBlaster);

        assertTrue(lowWantWeight > 1f, "a low want still favours burst");
        assertTrue(highWantWeight > lowWantWeight, highWantWeight + " over " + lowWantWeight);
    }

    @Test
    void aSlotsSpikeGroupsAloneCarryTheBurstWantAndASlotWithoutSpikesWantsNoBurst() {
        NpcBurstLean ballisticSpikes = new NpcBurstLean(NpcJobs.PHASE_BURST_WANT, Set.of(NpcWeaponFamily.BALLISTIC));
        FleetMemberAPI phaseShip = member(TestHullSpec.hullSpec().phase().build());

        assertEquals(1f, ballisticSpikes.weightFor(antimatterBlaster), 0.0001f);
        assertTrue(ballisticSpikes.weightFor(railgun) >= 1f);
        assertSame(NpcBurstLean.NONE, NpcBurstLean.forShip(phaseShip, "line", Set.of()));
        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC), NpcBurstLean.forShip(phaseShip, "line", Set.of(NpcWeaponFamily.BALLISTIC)).spikeGroups());
    }
}
