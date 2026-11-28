package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SystemActivationTest {

    @Test
    void onlyTheFrameTheSystemTurnsOnCountsAsAnActivation() {
        ShipAPI ship = mock(ShipAPI.class);
        ShipSystemAPI system = mock(ShipSystemAPI.class);
        SystemActivation activation = new SystemActivation();
        List<Boolean> activations = new ArrayList<>();

        activations.add(activation.justActivated(ship));
        when(ship.getSystem()).thenReturn(system);
        activations.add(activation.justActivated(ship));
        when(system.isActive()).thenReturn(true);
        activations.add(activation.justActivated(ship));
        activations.add(activation.justActivated(ship));
        when(system.isActive()).thenReturn(false);
        activations.add(activation.justActivated(ship));
        when(system.isActive()).thenReturn(true);
        activations.add(activation.justActivated(ship));

        assertEquals(List.of(false, false, true, false, false, true), activations);
    }
}
