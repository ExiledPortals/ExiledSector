package exiledsector.charts.anomaly.relay;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.fleet.MutableFleetStatsAPI;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import com.fs.starfarer.campaign.rules.Memory;
import org.lwjgl.util.vector.Vector2f;

import java.util.HashSet;
import java.util.Set;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

final class RelayFixtures {

    private RelayFixtures() {
    }

    static CustomCampaignEntityAPI entity(Vector2f location) {
        Set<String> tags = new HashSet<>();
        CustomCampaignEntityAPI entity = mock(CustomCampaignEntityAPI.class);
        MemoryAPI memory = new Memory();
        when(entity.getMemoryWithoutUpdate()).thenReturn(memory);
        when(entity.getLocation()).thenReturn(location);
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(entity).addTag(anyString());
        when(entity.hasTag(anyString())).thenAnswer(invocation -> tags.contains((String) invocation.getArgument(0)));
        return entity;
    }

    static SectorEntityToken relay(RelayKind kind, Vector2f location) {
        SectorEntityToken relay = entity(location);
        relay.addTag(RelayNetwork.RELAY_TAG);
        relay.getMemoryWithoutUpdate().set(RelayNetwork.KIND_MEMORY_KEY, kind.key());
        return relay;
    }

    static CampaignFleetAPI fleet(boolean player, Vector2f location) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        MutableFleetStatsAPI stats = mock(MutableFleetStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        MutableStat detectedByPlayer = new MutableStat(1f);
        when(dynamic.getStat(anyString())).thenReturn(detectedByPlayer);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(fleet.getStats()).thenReturn(stats);
        when(fleet.isPlayerFleet()).thenReturn(player);
        when(fleet.getLocation()).thenReturn(location);
        when(fleet.getVelocity()).thenReturn(new Vector2f());
        return fleet;
    }
}
