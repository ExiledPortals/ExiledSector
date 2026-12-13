package exiledsector.skills.npc.officer;

import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import exiledsector.skills.npc.identity.NpcRangeBand;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.role.NpcRole;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcCaptainPersonalityTest {

    static final NpcRole ARTILLERY = role("artillery", Map.of("long_range", 2f, "close_range", -0.5f), "artillery");
    static final NpcRole SUPPORT = role("support", Map.of("fleet_support", 2f, "long_range", 1f), "support");
    static final NpcRole CARRIER = role("carrier", Map.of("strikecraft", 2f, "close_range", -0.8f), NpcShipJobs.PURE_CARRIER);
    static final NpcRole BASTION = role("bastion", Map.of("tank", 2f, "long_range", 1f), NpcShipJobs.ANCHOR);
    static final NpcRole BRAWLER = role("brawler", Map.of("close_range", 2f, "long_range", 0.75f), NpcShipJobs.LINE);
    static final NpcRole SKIRMISHER = role("skirmisher", Map.of("mobility", 2f, "long_range", 1f), "distraction");
    static final NpcRole MISSILE = role("missile", Map.of("missile", 2f), "strike");
    static final NpcRole PHASE_STRIKER = role("phase_striker", Map.of("phase", 2f), "strike");

    static NpcRole role(String id, Map<String, Float> focus, String jobId) {
        return new NpcRole(id, focus, Map.of(), List.of(), List.of(), List.of(), jobId);
    }

    @Test
    void artilleryAndBacklineRolesStayCautiousBehindTheLineAndSteadyOnIt() {
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(ARTILLERY, NpcShipJobs.ESCORT, NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(ARTILLERY, "artillery", NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(SUPPORT, "support", NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(CARRIER, NpcShipJobs.PURE_CARRIER, NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(ARTILLERY, NpcShipJobs.ANCHOR, NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(SUPPORT, NpcShipJobs.LINE, NpcRangeBand.LONG, false, false));
    }

    @Test
    void lineRolesHoldSteady() {
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(BASTION, NpcShipJobs.ANCHOR, NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(BASTION, NpcShipJobs.LINE, NpcRangeBand.LONG, false, false));
    }

    @Test
    void strikeAndDistractionRolesGoAggressive() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(SKIRMISHER, NpcShipJobs.ESCORT, NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(MISSILE, NpcShipJobs.LINE, NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(PHASE_STRIKER, "strike", NpcRangeBand.LONG, false, false));
    }

    @Test
    void safetyOverridesPacksGoRecklessAndOtherSafetyOverridesBuildsAggressive() {
        assertEquals(Personalities.RECKLESS, NpcCaptainPersonality.forBuild(BRAWLER, NpcShipJobs.LINE, NpcRangeBand.LONG, true, true));
        assertEquals(Personalities.RECKLESS, NpcCaptainPersonality.forBuild(BASTION, NpcShipJobs.ANCHOR, NpcRangeBand.LONG, true, true));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(BRAWLER, NpcShipJobs.LINE, NpcRangeBand.LONG, true, false));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(null, NpcShipJobs.ESCORT, NpcRangeBand.LONG, true, false));
    }

    @Test
    void aShipWithoutATreeRoleTakesItsPersonalityFromItsJob() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(null, "distraction", NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(null, "strike", NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(null, NpcShipJobs.PURE_CARRIER, NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(null, NpcShipJobs.LINE, NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(null, null, NpcRangeBand.LONG, false, false));
    }

    @Test
    void aCloseRangeBuildGoesAggressiveWhateverItsRole() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(BASTION, NpcShipJobs.ANCHOR, NpcRangeBand.CLOSE, false, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(BRAWLER, NpcShipJobs.LINE, NpcRangeBand.LONG, false, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(CARRIER, NpcShipJobs.PURE_CARRIER, NpcRangeBand.NONE, false, false));
    }

    @Test
    void anOfficerKeepsHisOwnPersonalityOutsideSafetyOverridesBuilds() {
        for (String personality : List.of(Personalities.TIMID, Personalities.CAUTIOUS, Personalities.STEADY, Personalities.AGGRESSIVE,
                Personalities.RECKLESS, "fearless")) {
            assertEquals(personality, NpcCaptainPersonality.officerPersonality(personality, false));
        }
    }

    @Test
    void aSafetyOverridesBuildLiftsOnlyATimidOrCautiousOfficerToAggressive() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.officerPersonality(Personalities.TIMID, true));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.officerPersonality(Personalities.CAUTIOUS, true));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.officerPersonality(Personalities.STEADY, true));
        assertEquals(Personalities.RECKLESS, NpcCaptainPersonality.officerPersonality(Personalities.RECKLESS, true));
        assertEquals("fearless", NpcCaptainPersonality.officerPersonality("fearless", true));
    }
}
