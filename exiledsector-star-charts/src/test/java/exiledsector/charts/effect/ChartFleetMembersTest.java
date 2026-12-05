package exiledsector.charts.effect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.effects.SkillTreeHullMod;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChartFleetMembersTest {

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
        ShipVariantAPI stockVariant = mock(ShipVariantAPI.class);
        ShipVariantAPI ownedCopy = mock(ShipVariantAPI.class);
        when(stockVariant.getSource()).thenReturn(VariantSource.STOCK);
        when(stockVariant.clone()).thenReturn(ownedCopy);
        FleetMemberAPI stockMember = mock(FleetMemberAPI.class);
        when(stockMember.getVariant()).thenReturn(stockVariant);
        ShipVariantAPI refitVariant = mock(ShipVariantAPI.class);
        when(refitVariant.getSource()).thenReturn(VariantSource.REFIT);
        FleetMemberAPI refitMember = mock(FleetMemberAPI.class);
        when(refitMember.getVariant()).thenReturn(refitVariant);
        ShipVariantAPI installedVariant = mock(ShipVariantAPI.class);
        when(installedVariant.hasHullMod(SkillTreeHullMod.ID)).thenReturn(true);
        FleetMemberAPI installedMember = mock(FleetMemberAPI.class);
        when(installedMember.getVariant()).thenReturn(installedVariant);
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
