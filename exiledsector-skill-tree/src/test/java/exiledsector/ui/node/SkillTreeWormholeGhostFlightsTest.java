package exiledsector.ui.node;

import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.testkit.TestGame;
import exiledsector.ui.TreeViewport;
import exiledsector.ui.decoration.GhostFlight;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.opengl.GL11;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SkillTreeWormholeGhostFlightsTest {

    private static final int VERTICES_PER_FLIGHT = 12;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private MockedStatic<SkillTree> skillTreeMock;
    private MockedStatic<ShipTreeLinks> shipTreeLinksMock;
    private ShipSkillData data;

    private static SkillNode wormhole(String id, String pairedId, float x) {
        SkillType type = new SkillType.Builder("wormhole", "Wormhole", "", SkillTier.WORMHOLE).build();
        return new SkillNode(id, type, List.of(), x, 0f, new SkillNodeDecoration(null, null, null, null, pairedId), List.of());
    }

    @BeforeEach
    void setUp() {
        SkillNode a = wormhole("wormhole_a", "wormhole_b", 0f);
        SkillNode b = wormhole("wormhole_b", "wormhole_a", 5000f);
        Map<String, SkillNode> nodes = new LinkedHashMap<>();
        nodes.put(a.getId(), a);
        nodes.put(b.getId(), b);
        SkillTreeTopology topology = SkillTreeTopology.of(nodes.values());
        skillTreeMock = Mockito.mockStatic(SkillTree.class);
        shipTreeLinksMock = Mockito.mockStatic(ShipTreeLinks.class);
        skillTreeMock.when(SkillTree::topology).thenReturn(topology);
        skillTreeMock.when(() -> SkillTree.get("wormhole_a")).thenReturn(a);
        skillTreeMock.when(() -> SkillTree.get("wormhole_b")).thenReturn(b);
        data = mock(ShipSkillData.class);
        shipTreeLinksMock.when(() -> ShipTreeLinks.wormholePairs(data, topology)).thenReturn(topology.wormholePairs());
    }

    private int drawnFlights(SkillTreeWormholeGhostFlights flights) {
        when(game.settings().getSprite(GhostFlight.TEXTURE_PATH)).thenReturn(mock(SpriteAPI.class));
        int[] vertices = {0};
        try (MockedStatic<GL11> gl = Mockito.mockStatic(GL11.class, invocation -> {
            if (invocation.getMethod().getName().equals("glVertex2f")) {
                vertices[0]++;
            }
            return null;
        })) {
            flights.draw(new TreeViewport(0f, 0f, 1f, -10000f, -10000f, 10000f, 10000f), 1f);
        }
        return vertices[0] / VERTICES_PER_FLIGHT;
    }

    @AfterEach
    void tearDown() {
        skillTreeMock.close();
        shipTreeLinksMock.close();
    }

    @Test
    void launchesOneFlightPerPairAtMostEveryFewSecondsOnceBothEndsAreAllocated() {
        when(data.isAllocated("wormhole_a")).thenReturn(true);
        when(data.isAllocated("wormhole_b")).thenReturn(true);
        SkillTreeWormholeGhostFlights flights = new SkillTreeWormholeGhostFlights(new Random(1));

        flights.advance(SkillTreeWormholeGhostFlights.MAX_SECONDS_BETWEEN_FLIGHTS, data);
        assertEquals(1, drawnFlights(flights));

        flights.advance(1f, data);
        assertEquals(1, drawnFlights(flights));
    }

    @Test
    void launchFromStartsAFlightImmediatelyRegardlessOfTheSchedule() {
        SkillTreeWormholeGhostFlights flights = new SkillTreeWormholeGhostFlights(new Random(1));

        flights.launchFrom(SkillTree.get("wormhole_b"), SkillTree.get("wormhole_a"));

        assertEquals(1, drawnFlights(flights));
    }

    @Test
    void neverLaunchesWhileThePairIsUnallocated() {
        SkillTreeWormholeGhostFlights flights = new SkillTreeWormholeGhostFlights(new Random(1));

        for (int i = 0; i < 10; i++) {
            flights.advance(SkillTreeWormholeGhostFlights.MAX_SECONDS_BETWEEN_FLIGHTS, data);
        }

        assertEquals(0, drawnFlights(flights));
    }

    @Test
    void flightsExpireAfterCrossingToTheOtherNode() {
        when(data.isAllocated("wormhole_a")).thenReturn(true);
        when(data.isAllocated("wormhole_b")).thenReturn(true);
        SkillTreeWormholeGhostFlights flights = new SkillTreeWormholeGhostFlights(new Random(1));
        flights.advance(SkillTreeWormholeGhostFlights.MAX_SECONDS_BETWEEN_FLIGHTS, data);

        when(data.isAllocated("wormhole_a")).thenReturn(false);
        flights.advance(SkillTreeWormholeGhostFlights.MIN_SECONDS_BETWEEN_FLIGHTS, data);

        assertEquals(0, drawnFlights(flights));
    }
}
