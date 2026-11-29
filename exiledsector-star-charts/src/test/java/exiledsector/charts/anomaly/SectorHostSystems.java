package exiledsector.charts.anomaly;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.charts.MapMemory;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class SectorHostSystems {

    private SectorHostSystems() {
    }

    public static StarSystemAPI system(String systemId) {
        StarSystemAPI system = mock(StarSystemAPI.class);
        MemoryAPI memory = MapMemory.create();
        Set<String> tags = new LinkedHashSet<>();
        when(system.getId()).thenReturn(systemId);
        when(system.getMemoryWithoutUpdate()).thenReturn(memory);
        when(system.getTags()).thenReturn(tags);
        when(system.hasTag(anyString())).thenAnswer(invocation -> tags.contains((String) invocation.getArgument(0)));
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(system).addTag(anyString());
        doAnswer(invocation -> tags.remove((String) invocation.getArgument(0))).when(system).removeTag(anyString());
        return system;
    }

    public static StarSystemAPI hosting(String systemId, String... anomalyIds) {
        StarSystemAPI system = system(systemId);
        for (String anomalyId : anomalyIds) {
            SectorAnomalyHost.addAnomaly(system, anomalyId);
        }
        return system;
    }
}
