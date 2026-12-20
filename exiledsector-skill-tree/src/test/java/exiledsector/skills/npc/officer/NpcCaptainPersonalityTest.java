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
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(Personalities.STEADY, ARTILLERY, NpcShipJobs.ESCORT, NpcRangeBand.LONG, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(Personalities.STEADY, ARTILLERY, "artillery", NpcRangeBand.LONG, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(Personalities.STEADY, SUPPORT, "support", NpcRangeBand.LONG, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(Personalities.STEADY, CARRIER, NpcShipJobs.PURE_CARRIER, NpcRangeBand.LONG, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.STEADY, ARTILLERY, NpcShipJobs.ANCHOR, NpcRangeBand.LONG, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.STEADY, SUPPORT, NpcShipJobs.LINE, NpcRangeBand.LONG, false));
    }

    @Test
    void lineRolesHoldSteady() {
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.STEADY, BASTION, NpcShipJobs.ANCHOR, NpcRangeBand.LONG, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.STEADY, BASTION, NpcShipJobs.LINE, NpcRangeBand.LONG, false));
    }

    @Test
    void strikeAndDistractionRolesGoAggressive() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.STEADY, SKIRMISHER, NpcShipJobs.ESCORT, NpcRangeBand.LONG, false));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.STEADY, MISSILE, NpcShipJobs.LINE, NpcRangeBand.LONG, false));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.STEADY, PHASE_STRIKER, "strike", NpcRangeBand.LONG, false));
    }

    @Test
    void aSteadyFactionLeansOneStepEitherWay() {
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(Personalities.STEADY, ARTILLERY, "artillery", NpcRangeBand.LONG, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.STEADY, BASTION, NpcShipJobs.LINE, NpcRangeBand.LONG, false));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.STEADY, MISSILE, "strike", NpcRangeBand.LONG, false));
    }

    @Test
    void anAggressiveFactionKeepsItsLineAggressiveAndItsStrikeShipsGoReckless() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.AGGRESSIVE, BASTION, NpcShipJobs.LINE, NpcRangeBand.LONG, false));
        assertEquals(Personalities.RECKLESS, NpcCaptainPersonality.forBuild(Personalities.AGGRESSIVE, MISSILE, "strike", NpcRangeBand.LONG, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.AGGRESSIVE, ARTILLERY, "artillery", NpcRangeBand.LONG, false));
    }

    @Test
    void aRecklessFactionStaysRecklessEvenOnBacklineJobs() {
        assertEquals(Personalities.RECKLESS, NpcCaptainPersonality.forBuild(Personalities.RECKLESS, ARTILLERY, "artillery", NpcRangeBand.LONG, false));
        assertEquals(Personalities.RECKLESS, NpcCaptainPersonality.forBuild(Personalities.RECKLESS, CARRIER, NpcShipJobs.PURE_CARRIER, NpcRangeBand.NONE, false));
        assertEquals(Personalities.RECKLESS, NpcCaptainPersonality.forBuild(Personalities.RECKLESS, null, NpcShipJobs.LINE, NpcRangeBand.LONG, false));
    }

    @Test
    void aCautiousFactionsStrikeShipsGoNoFurtherThanSteady() {
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.CAUTIOUS, MISSILE, "strike", NpcRangeBand.LONG, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.CAUTIOUS, BASTION, NpcShipJobs.ANCHOR, NpcRangeBand.CLOSE, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(Personalities.CAUTIOUS, BASTION, NpcShipJobs.LINE, NpcRangeBand.LONG, false));
        assertEquals(Personalities.TIMID, NpcCaptainPersonality.forBuild(Personalities.CAUTIOUS, ARTILLERY, "artillery", NpcRangeBand.LONG, false));
        assertEquals(Personalities.TIMID, NpcCaptainPersonality.forBuild(Personalities.TIMID, ARTILLERY, "artillery", NpcRangeBand.LONG, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(Personalities.TIMID, SKIRMISHER, "distraction", NpcRangeBand.LONG, false));
    }

    @Test
    void safetyOverridesShipsAreAtLeastAggressiveButOnlyBolderFactionsMakeThemReckless() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.TIMID, BRAWLER, NpcShipJobs.LINE, NpcRangeBand.CLOSE, true));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.CAUTIOUS, BRAWLER, NpcShipJobs.LINE, NpcRangeBand.CLOSE, true));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.STEADY, BRAWLER, NpcShipJobs.LINE, NpcRangeBand.CLOSE, true));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.STEADY, null, NpcShipJobs.ESCORT, NpcRangeBand.LONG, true));
        assertEquals(Personalities.RECKLESS, NpcCaptainPersonality.forBuild(Personalities.AGGRESSIVE, BRAWLER, NpcShipJobs.LINE, NpcRangeBand.CLOSE, true));
        assertEquals(Personalities.RECKLESS, NpcCaptainPersonality.forBuild(Personalities.RECKLESS, BASTION, NpcShipJobs.ANCHOR, NpcRangeBand.CLOSE, true));
    }

    @Test
    void aBoldBuildIsAtLeastAggressiveEvenAtLongRange() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.STEADY, ARTILLERY, "artillery", NpcRangeBand.LONG, true));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.TIMID, BASTION, NpcShipJobs.LINE, NpcRangeBand.LONG, true));
    }

    @Test
    void aMissingOrUnknownBaseCountsAsSteady() {
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(null, ARTILLERY, "artillery", NpcRangeBand.LONG, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(null, BASTION, NpcShipJobs.LINE, NpcRangeBand.LONG, false));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild("fearless", MISSILE, "strike", NpcRangeBand.LONG, false));
    }

    @Test
    void aShipWithoutATreeRoleTakesItsPersonalityFromItsJob() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.STEADY, null, "distraction", NpcRangeBand.LONG, false));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.STEADY, null, "strike", NpcRangeBand.LONG, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(Personalities.STEADY, null, NpcShipJobs.PURE_CARRIER, NpcRangeBand.LONG, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.STEADY, null, NpcShipJobs.LINE, NpcRangeBand.LONG, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.STEADY, null, null, NpcRangeBand.LONG, false));
    }

    @Test
    void aCloseRangeBuildGoesAggressiveWhateverItsRole() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.forBuild(Personalities.STEADY, BASTION, NpcShipJobs.ANCHOR, NpcRangeBand.CLOSE, false));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.forBuild(Personalities.STEADY, BRAWLER, NpcShipJobs.LINE, NpcRangeBand.LONG, false));
        assertEquals(Personalities.CAUTIOUS, NpcCaptainPersonality.forBuild(Personalities.STEADY, CARRIER, NpcShipJobs.PURE_CARRIER, NpcRangeBand.NONE, false));
    }

    @Test
    void anOfficerKeepsHisOwnPersonalityOutsideBoldBuilds() {
        for (String personality : List.of(Personalities.TIMID, Personalities.CAUTIOUS, Personalities.STEADY, Personalities.AGGRESSIVE,
                Personalities.RECKLESS, "fearless")) {
            assertEquals(personality, NpcCaptainPersonality.officerPersonality(personality, false));
        }
    }

    @Test
    void aBoldBuildLiftsOnlyATimidOrCautiousOfficerToAggressive() {
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.officerPersonality(Personalities.TIMID, true));
        assertEquals(Personalities.AGGRESSIVE, NpcCaptainPersonality.officerPersonality(Personalities.CAUTIOUS, true));
        assertEquals(Personalities.STEADY, NpcCaptainPersonality.officerPersonality(Personalities.STEADY, true));
        assertEquals(Personalities.RECKLESS, NpcCaptainPersonality.officerPersonality(Personalities.RECKLESS, true));
        assertEquals("fearless", NpcCaptainPersonality.officerPersonality("fearless", true));
    }
}
