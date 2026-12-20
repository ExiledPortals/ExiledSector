package exiledsector.items.subroutine;

import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SubroutineKindTest {

    @Test
    void aDefinitionMatchesOnlyItsOwnKind() {
        ItemDefinition bypass = mock(ItemDefinition.class);
        doReturn(SubroutineKind.BYPASS).when(bypass).subtype();

        assertTrue(SubroutineKind.BYPASS.matches(bypass));
        assertFalse(SubroutineKind.UNIQUE.matches(bypass));
        assertFalse(SubroutineKind.BYPASS.matches((ItemDefinition) null));
    }

    @Test
    void anItemIsTheKindsSubroutineOnlyWhenItIsASubroutineOfThatKind() {
        Subroutine conduit = mock(Subroutine.class);
        when(conduit.subroutineKind()).thenReturn(SubroutineKind.ROOT_CONDUIT);

        assertSame(conduit, SubroutineKind.ROOT_CONDUIT.subroutineOf(conduit));
        assertTrue(SubroutineKind.ROOT_CONDUIT.matches(conduit));
        assertNull(SubroutineKind.BYPASS.subroutineOf(conduit));
        assertNull(SubroutineKind.ROOT_CONDUIT.subroutineOf(mock(Item.class)));
        assertFalse(SubroutineKind.ROOT_CONDUIT.matches((Item) null));
    }
}
