package exiledsector.charts.effect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ChartFleetMembersTest {

    @AfterEach
    void finishLoading() {
        Global.LOADING_SAVE = false;
    }

    @Test
    void theSourceFleetsMemoryIsLeftUnreadWhileASaveLoadsBecauseItMayStillBeHalfRead() {
        MemoryAPI fleetMemory = mock(MemoryAPI.class);
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(fleetMemory);
        when(fleetData.getFleet()).thenReturn(fleet);
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getFleetData()).thenReturn(fleetData);

        assertSame(fleetMemory, ChartFleetMembers.sourceFleetMemoryOf(member));
        assertNull(ChartFleetMembers.sourceFleetMemoryOf(mock(FleetMemberAPI.class)));
        assertNull(ChartFleetMembers.sourceFleetMemoryOf(null));

        Global.LOADING_SAVE = true;
        assertNull(ChartFleetMembers.sourceFleetMemoryOf(member));
    }

    @Test
    void theSourceFleetPrefersTheFleetTheMembersStatsComeFrom() {
        CampaignFleetAPI statsFleet = mock(CampaignFleetAPI.class);
        CampaignFleetAPI ownFleet = mock(CampaignFleetAPI.class);
        FleetDataAPI statsData = mock(FleetDataAPI.class);
        FleetDataAPI ownData = mock(FleetDataAPI.class);
        when(statsData.getFleet()).thenReturn(statsFleet);
        when(ownData.getFleet()).thenReturn(ownFleet);
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getFleetData()).thenReturn(ownData);

        assertSame(ownFleet, ChartFleetMembers.sourceFleetOf(member));
        when(member.getFleetDataForStats()).thenReturn(statsData);
        assertSame(statsFleet, ChartFleetMembers.sourceFleetOf(member));
        assertNull(ChartFleetMembers.sourceFleetOf(mock(FleetMemberAPI.class)));
        assertNull(ChartFleetMembers.sourceFleetOf(null));
    }

    @Test
    void everyMemberWithoutTheSkillTreeHullModGetsItOnAVariantOfItsOwn() {
        ShipVariantAPI stockVariant = TestVariant.variant().source(VariantSource.STOCK).build();
        ShipVariantAPI ownedCopy = TestVariant.create();
        when(stockVariant.clone()).thenReturn(ownedCopy);
        FleetMemberAPI stockMember = TestMember.member().variant(stockVariant).build();
        ShipVariantAPI refitVariant = TestVariant.create();
        FleetMemberAPI refitMember = TestMember.member().variant(refitVariant).build();
        ShipVariantAPI installedVariant = TestVariant.variant().mods(SkillTreeHullMod.ID).build();
        FleetMemberAPI installedMember = TestMember.member().variant(installedVariant).build();
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleet.getFleetData()).thenReturn(fleetData);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(stockMember, refitMember, installedMember));

        ChartFleetMembers.installSkillTreeHullMod(fleet);
        ChartFleetMembers.installSkillTreeHullMod(mock(CampaignFleetAPI.class));
        ChartFleetMembers.installSkillTreeHullMod(null);

        verify(ownedCopy).setSource(VariantSource.REFIT);
        verify(stockMember).setVariant(ownedCopy, false, true);
        verify(ownedCopy).addMod(SkillTreeHullMod.ID);
        verify(stockVariant, never()).addMod(SkillTreeHullMod.ID);
        verify(refitVariant).addMod(SkillTreeHullMod.ID);
        verify(refitMember, never()).setVariant(refitVariant, false, true);
        verify(installedVariant, never()).addMod(SkillTreeHullMod.ID);
    }
}
