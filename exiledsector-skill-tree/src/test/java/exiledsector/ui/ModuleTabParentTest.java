package exiledsector.ui;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

class ModuleTabParentTest {

    @Test
    void looksTheParentUpOncePerModuleTab() {
        FleetMemberAPI firstParent = mock(FleetMemberAPI.class);
        FleetMemberAPI secondParent = mock(FleetMemberAPI.class);
        Deque<FleetMemberAPI> shownMembers = new ArrayDeque<>(List.of(firstParent, secondParent));
        ModuleTabParent parents = new ModuleTabParent(shownMembers::poll);
        FleetMemberAPI firstTab = mock(FleetMemberAPI.class);
        FleetMemberAPI secondTab = mock(FleetMemberAPI.class);

        assertSame(firstParent, parents.of(firstTab));
        assertSame(firstParent, parents.of(firstTab));
        assertSame(secondParent, parents.of(secondTab));
    }
}
