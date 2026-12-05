package exiledsector.ui.node;

import exiledsector.items.anchor.WormholeAnchor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AnchorFanTypesTest {

    private static WormholeAnchor anchor(String definitionId, String name) {
        WormholeAnchor anchor = mock(WormholeAnchor.class);
        when(anchor.definitionId()).thenReturn(definitionId);
        when(anchor.name()).thenReturn(name);
        return anchor;
    }

    private static List<String> names(List<WormholeAnchor> anchors) {
        return anchors.stream().map(WormholeAnchor::name).toList();
    }

    @Test
    void eachTypeShowsOnceWhateverTheNumberOfCopies() {
        WormholeAnchor firstTania = anchor("tania", "Tania Anchor");
        List<WormholeAnchor> types = AnchorFan.distinctTypes(List.of(firstTania, anchor("tania", "Tania Anchor"), anchor("sierra", "Sierra Anchor")),
                null, anchor -> true);

        assertEquals(List.of("Sierra Anchor", "Tania Anchor"), names(types));
        assertEquals(firstTania, types.get(1));
    }

    @Test
    void theTypeAlreadyInTheSocketIsLeftOut() {
        List<WormholeAnchor> types = AnchorFan.distinctTypes(List.of(anchor("tania", "Tania Anchor"), anchor("sierra", "Sierra Anchor")),
                "tania", anchor -> true);

        assertEquals(List.of("Sierra Anchor"), names(types));
    }

    @Test
    void typesTheSocketRefusesAreHidden() {
        List<WormholeAnchor> types = AnchorFan.distinctTypes(List.of(anchor("tania", "Tania Anchor"), anchor("sierra", "Sierra Anchor")),
                null, anchor -> !anchor.definitionId().equals("sierra"));

        assertEquals(List.of("Tania Anchor"), names(types));
    }

    @Test
    void typesAreSortedByNameIgnoringCase() {
        List<WormholeAnchor> types = AnchorFan.distinctTypes(List.of(anchor("c", "charlie"), anchor("a", "Alpha"), anchor("b", "bravo")),
                null, anchor -> true);

        assertEquals(List.of("Alpha", "bravo", "charlie"), names(types));
    }
}
