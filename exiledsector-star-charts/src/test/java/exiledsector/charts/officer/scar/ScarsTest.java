package exiledsector.charts.officer.scar;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.charts.officer.OfficerFleets;
import exiledsector.charts.officer.scar.ScarEvidence.FiredAs;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ScarsTest {

    private final FleetMemberAPI flagship = TestMember.member("flagship-id").build();
    private final FleetMemberAPI escort = TestMember.member("escort-id").build();
    private final ShipVariantAPI flagshipVariant = flagship.getVariant();
    private final ShipVariantAPI escortVariant = escort.getVariant();
    private final CampaignFleetAPI fleet = TestFleet.of(escort, flagship);
    private final MemoryAPI memory = fleet.getMemoryWithoutUpdate();

    @BeforeEach
    void setUp() throws Exception {
        ScarFixtures.loadShipped();
    }

    @Test
    void grantingScarsStoresThemAndInstallsTheTreeHullModOnEveryShip() {
        Scars.grant(fleet, "flagship-id", Map.of("rammed", 1));
        assertEquals(Map.of("rammed", 1), ScarMemory.scars(fleet.getMemoryWithoutUpdate()));
        assertEquals("flagship-id", Scars.flagshipIdOf(fleet));
        verify(flagshipVariant).addMod(SkillTreeHullMod.ID);
        verify(escortVariant).addMod(SkillTreeHullMod.ID);
        assertEquals(Map.of("rammed", 1), ScarEffectSource.scarsOf(memberOf(escort)));
    }

    @Test
    void grantingNoScarsTracksTheFlagshipWithoutAHullMod() {
        Scars.grant(fleet, "flagship-id", Map.of());
        assertEquals("flagship-id", Scars.flagshipIdOf(fleet));
        verify(flagshipVariant, never()).addMod(SkillTreeHullMod.ID);
    }

    @Test
    void withScarAddsOneStackWithoutChangingTheOriginal() {
        Map<String, Integer> original = Map.of("rammed", 1);
        assertEquals(Map.of("rammed", 2), Scars.withScar(original, "rammed"));
        assertEquals(Map.of("rammed", 1, "kited", 1), Scars.withScar(original, "kited"));
        assertEquals(Map.of("rammed", 1), original);
    }

    @Test
    void aBattleWithoutEvidenceGivesTheFallback() {
        assertEquals(ScarTable.FALLBACK_SCAR_ID, Scars.pickAfterBattle("never-fought", Map.of(), ScarFixtures.SHIELDED_WARSHIP));
    }

    @Test
    void publishedEvidenceIsTakenOnce() throws Exception {
        ScarFixtures.load(new JSONArray()
                .put(new JSONObject().put("id", "energy_scar").put("detector", "energy_share").put("threshold", "0.4"))
                .put(new JSONObject().put("id", ScarTable.FALLBACK_SCAR_ID)));
        ScarEvidence evidence = new ScarEvidence();
        evidence.addFired(1000f, EnumSet.of(FiredAs.PROJECTILE, FiredAs.ENERGY));
        ScarBattleResults.publish("flagship-id", evidence);
        assertEquals("energy_scar", Scars.pickAfterBattle("flagship-id", Map.of(), ScarFixtures.SHIELDED_WARSHIP));
        assertEquals(ScarTable.FALLBACK_SCAR_ID, Scars.pickAfterBattle("flagship-id", Map.of(), ScarFixtures.SHIELDED_WARSHIP));
    }

    @Test
    void aLaterEngagementAddsToTheEvidenceStillWaitingFromEarlierOnes() {
        ScarEvidence first = ScarBattleResults.pendingOrNew("flagship-id");
        first.addFired(600f, EnumSet.of(FiredAs.PROJECTILE, FiredAs.ENERGY));
        ScarBattleResults.publish("flagship-id", first);

        ScarEvidence later = ScarBattleResults.pendingOrNew("flagship-id");
        later.addFired(400f, EnumSet.of(FiredAs.PROJECTILE, FiredAs.ENERGY));

        assertSame(first, later);
        assertEquals(1f, later.share(FiredAs.ENERGY));
        assertSame(later, ScarBattleResults.take("flagship-id"));
        assertNotSame(later, ScarBattleResults.pendingOrNew("flagship-id"));
    }

    @Test
    void onlyTheNewestBattlesAreKept() {
        for (int battle = 0; battle <= ScarBattleResults.MAX_KEPT; battle++) {
            ScarBattleResults.publish("flagship-" + battle, new ScarEvidence());
        }
        assertNull(ScarBattleResults.of("flagship-0"));
        assertNotNull(ScarBattleResults.of("flagship-" + ScarBattleResults.MAX_KEPT));
    }

    @Test
    void runScarsJoinTheOfficersScarsOnTheirFleetWithoutEnteringTheirRecordOrLevel() {
        Scars.grant(fleet, "flagship-id", Map.of("rammed", 1));
        int officerLevels = OfficerFleets.flagshipExtraLevels(memory, flagship);

        Scars.grantRunScars(fleet, "flagship-id", Map.of("rammed", 1, "kited", 2));

        assertEquals("flagship-id", Scars.flagshipIdOf(fleet));
        assertEquals(Map.of("rammed", 1), ScarMemory.scars(fleet.getMemoryWithoutUpdate()));
        assertEquals(Map.of("rammed", 2, "kited", 2), ScarMemory.fleetScars(memory));
        assertEquals(officerLevels, OfficerFleets.flagshipExtraLevels(memory, flagship));
        assertEquals(Map.of("rammed", 2, "kited", 2), ScarEffectSource.scarsOf(memberOf(flagship)));
        assertEquals(Map.of("rammed", 2, "kited", 2), ScarEffectSource.scarsOf(memberOf(escort)));
    }

    @Test
    void runScarsOnAFleetWithoutAScarredFlagshipReachEveryShipAndRefreshTheirStats() {
        Scars.grantRunScars(fleet, "flagship-id", Map.of("kited", 1));

        assertNull(Scars.flagshipIdOf(fleet));
        assertEquals("flagship-id", ScarMemory.runFlagshipId(memory));
        assertEquals(Map.of(), ScarMemory.scars(fleet.getMemoryWithoutUpdate()));
        assertEquals(Map.of("kited", 1), ScarEffectSource.scarsOf(memberOf(flagship)));
        assertEquals(Map.of("kited", 1), ScarEffectSource.scarsOf(memberOf(escort)));
        assertEquals(0, OfficerFleets.flagshipExtraLevels(memory, flagship));
        verify(flagshipVariant).addMod(SkillTreeHullMod.ID);
        verify(escortVariant).addMod(SkillTreeHullMod.ID);
        verify(fleet.getFleetData()).setSyncNeeded();
        verify(fleet.getFleetData()).syncIfNeeded();
    }

    @Test
    void scarsWithEffectsLeaveOutTheFallbackAndThoseWithNothingForTheHull() throws Exception {
        ScarFixtures.load(new JSONArray()
                .put(new JSONObject().put("id", "fitting").put("effects", "shields:SCAR_SHIELD_DAMAGE_TAKEN_MULT:-3"))
                .put(new JSONObject().put("id", "effectless"))
                .put(new JSONObject().put("id", "unfitting").put("effects", "no_shields:SCAR_KINETIC_DAMAGE_TAKEN_MULT:-3"))
                .put(new JSONObject().put("id", ScarTable.FALLBACK_SCAR_ID).put("effects", "any:SCAR_HULL_PERCENT:1")));

        assertEquals(List.of("fitting"), Scars.withEffectsOn(ScarFixtures.SHIELDED_WARSHIP));
        assertEquals(List.of("fitting", "unfitting"), Scars.withEffectsOn(null));
    }

    private FleetMemberAPI memberOf(FleetMemberAPI member) {
        FleetDataAPI fleetData = fleet.getFleetData();
        when(member.getFleetDataForStats()).thenReturn(fleetData);
        return member;
    }
}
