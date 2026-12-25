package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.MutableFleetStatsAPI;
import com.fs.starfarer.api.impl.hullmods.PhaseField;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.skilleffect.logistics.FleetWideEffects;
import exiledsector.skills.skilleffect.logistics.LogisticsSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FleetWideEffectsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private CampaignFleetAPI playerFleet;
    private StatBonus detectedRange;
    private FleetDataAPI fleetData;

    @BeforeEach
    void setUp() {
        playerFleet = game.playerFleet();
        fleetData = game.playerFleetData();
        MutableFleetStatsAPI fleetStats = mock(MutableFleetStatsAPI.class);
        detectedRange = mock(StatBonus.class);
        when(playerFleet.getStats()).thenReturn(fleetStats);
        when(playerFleet.isTransponderOn()).thenReturn(true);
        when(fleetStats.getDetectedRangeMod()).thenReturn(detectedRange);
        when(fleetStats.getSensorStrengthMod()).thenReturn(new com.fs.starfarer.api.combat.StatBonus());
        when(fleetData.getMembersListCopy()).thenReturn(List.of());
        when(game.settings().getInt("maxSensorShips")).thenReturn(6);

        FleetWideEffects.markPhaseFieldStale();
        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();
        clearInvocations(detectedRange);
    }

    @Test
    void doesNotRecomputeWhileNothingHasChanged() {
        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();
        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();

        verify(detectedRange, never()).unmodifyMult(PhaseField.MOD_KEY);
    }

    @Test
    void recomputesOnceAfterBeingMarkedStale() {
        FleetWideEffects.markPhaseFieldStale();

        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();
        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();

        verify(detectedRange, times(1)).unmodifyMult(PhaseField.MOD_KEY);
    }

    @Test
    void recomputesWhenTheTransponderIsToggled() {
        when(playerFleet.isTransponderOn()).thenReturn(false);

        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();

        verify(detectedRange, times(1)).unmodifyMult(PhaseField.MOD_KEY);
    }

    @Test
    void recomputesWhenVanillaPutsItsOwnPhaseFieldModifierBack() {
        MutableStat.StatMod vanillaModifier = mock(MutableStat.StatMod.class);
        when(detectedRange.getMultBonus(PhaseField.MOD_KEY)).thenReturn(vanillaModifier);

        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();

        verify(detectedRange, times(1)).unmodifyMult(PhaseField.MOD_KEY);
    }

    @Test
    void onlyAPlayerFleetSyncMarksThePhaseFieldStale() {
        CampaignFleetAPI npcFleet = mock(CampaignFleetAPI.class);
        SkillTreeHullMod hullMod = new SkillTreeHullMod();

        hullMod.onFleetSync(npcFleet);
        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();
        verify(detectedRange, never()).unmodifyMult(PhaseField.MOD_KEY);

        hullMod.onFleetSync(playerFleet);
        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();
        verify(detectedRange, times(1)).unmodifyMult(PhaseField.MOD_KEY);
    }

    @Test
    void aShipWithAPhaseFieldContributionNodeMarksTheFieldStaleWhenCreated() {
        LogisticsSkillEffect.PHASE_FIELD_CONTRIBUTION_PERCENT.applyAfterShipCreation(mock(ShipAPI.class), "mod_id", 50f);
        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();

        verify(detectedRange, times(1)).unmodifyMult(PhaseField.MOD_KEY);
    }

    private static FleetMemberAPI member(float sensorProfile, float sensorStrength, float contributionPercent, float cr) {
        FleetMemberAPI member = TestMember.member().cr(cr).build();
        MutableShipStatsAPI stats = member.getStats();
        stats.getSensorProfile().setBaseValue(sensorProfile);
        stats.getSensorStrength().setBaseValue(sensorStrength);
        stats.getDynamic().getMod("exiledSector_phaseFieldContributionPercent").modifyFlat("test", contributionPercent);
        return member;
    }

    private void recomputeWithTransponderOff(FleetMemberAPI... members) {
        when(playerFleet.isTransponderOn()).thenReturn(false);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(members));
        FleetWideEffects.markPhaseFieldStale();
        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();
    }

    @Test
    void theFieldShrinksDetectionByTheFleetsProfileShareOfProfilePlusPhaseSensors() {
        recomputeWithTransponderOff(member(100f, 200f, 50f, 0.7f), member(300f, 400f, 0f, 0.7f));

        verify(detectedRange).modifyMult(eq("exiledSector_extendedPhaseField"), eq(0.8f), anyString());
    }

    @Test
    void mothballedShipsAndShipsBelowTheMinimumCrContributeNoPhaseSensors() {
        FleetMemberAPI mothballed = member(100f, 200f, 50f, 0.7f);
        when(mothballed.isMothballed()).thenReturn(true);

        recomputeWithTransponderOff(mothballed, member(100f, 200f, 50f, 0.05f), member(300f, 400f, 0f, 0.7f));

        verify(detectedRange).unmodifyMult("exiledSector_extendedPhaseField");
        verify(detectedRange, never()).modifyMult(eq("exiledSector_extendedPhaseField"), anyFloat(), anyString());
    }

    @Test
    void aShipWithTheRealPhaseFieldHullModContributesItsWholeSensorStrength() {
        FleetMemberAPI phaseShip = member(300f, 100f, 0f, 0.7f);
        when(phaseShip.getVariant().hasHullMod("phasefield")).thenReturn(true);

        recomputeWithTransponderOff(phaseShip);

        verify(detectedRange).modifyMult(eq("exiledSector_extendedPhaseField"), eq(0.75f), anyString());
    }

    @Test
    void theFieldNeverShrinksDetectionBelowVanillasFloor() {
        recomputeWithTransponderOff(member(100f, 10000f, 100f, 0.7f));

        verify(detectedRange).modifyMult(eq("exiledSector_extendedPhaseField"), eq(PhaseField.MIN_FIELD_MULT), anyString());
    }

    @Test
    void aShipsTransponderTurnsTheFieldOff() {
        FleetMemberAPI contributor = member(100f, 200f, 50f, 0.7f);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(contributor));
        FleetWideEffects.markPhaseFieldStale();
        FleetWideEffects.recomputeExtendedPhaseFieldIfStale();

        verify(detectedRange).unmodifyMult("exiledSector_extendedPhaseField");
        verify(detectedRange, never()).modifyMult(eq("exiledSector_extendedPhaseField"), anyFloat(), anyString());
    }
}
