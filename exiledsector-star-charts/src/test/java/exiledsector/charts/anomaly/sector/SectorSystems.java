package exiledsector.charts.anomaly.sector;

import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import exiledsector.charts.anomaly.SectorHostSystems;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class SectorSystems {

    private SectorSystems() {
    }

    public static StarSystemAPI eligible(String systemId) {
        return eligible(systemId, new ArrayList<>(), new ArrayList<>());
    }

    public static StarSystemAPI eligible(String systemId, List<PlanetAPI> planets, List<CustomCampaignEntityAPI> customEntities) {
        StarSystemAPI system = SectorHostSystems.system(systemId);
        List<SectorEntityToken> entities = new ArrayList<>();
        when(system.isProcgen()).thenReturn(true);
        when(system.getHyperspaceAnchor()).thenReturn(mock(SectorEntityToken.class));
        when(system.getPlanets()).thenReturn(planets);
        when(system.getCustomEntities()).thenAnswer(invocation -> new ArrayList<>(customEntities));
        when(system.getJumpPoints()).thenReturn(new ArrayList<>());
        when(system.getAllEntities()).thenAnswer(invocation -> new ArrayList<>(entities));
        when(system.getEntitiesWithTag(anyString())).thenAnswer(invocation -> entities.stream()
                .filter(entity -> entity.hasTag(invocation.getArgument(0))).toList());
        doAnswer(invocation -> entities.add(invocation.getArgument(0))).when(system).addEntity(any(SectorEntityToken.class));
        doAnswer(invocation -> entities.remove((SectorEntityToken) invocation.getArgument(0))).when(system).removeEntity(any(SectorEntityToken.class));
        return system;
    }

    public static SectorEntityToken taggedEntity(String... tags) {
        SectorEntityToken entity = mock(SectorEntityToken.class);
        Set<String> entityTags = new LinkedHashSet<>(List.of(tags));
        when(entity.hasTag(anyString())).thenAnswer(invocation -> entityTags.contains((String) invocation.getArgument(0)));
        when(entity.getTags()).thenReturn(entityTags);
        doAnswer(invocation -> entityTags.add(invocation.getArgument(0))).when(entity).addTag(anyString());
        return entity;
    }

    public static PlanetAPI planet(String... conditions) {
        PlanetAPI planet = mock(PlanetAPI.class);
        MarketAPI market = mock(MarketAPI.class);
        Set<String> conditionIds = Set.of(conditions);
        when(market.isPlanetConditionMarketOnly()).thenReturn(true);
        when(market.hasCondition(anyString())).thenAnswer(invocation -> conditionIds.contains((String) invocation.getArgument(0)));
        when(planet.getMarket()).thenReturn(market);
        return planet;
    }

    public static CustomCampaignEntityAPI customEntity(String entityType) {
        CustomCampaignEntityAPI entity = mock(CustomCampaignEntityAPI.class);
        when(entity.getCustomEntityType()).thenReturn(entityType);
        return entity;
    }
}
