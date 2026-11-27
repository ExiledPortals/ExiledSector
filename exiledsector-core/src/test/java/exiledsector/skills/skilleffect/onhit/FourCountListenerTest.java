package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;

class FourCountListenerTest {

    @Test
    void everyFourthHitOfEachWeaponLandsOnTheBeat() {
        FourCountListener listener = new FourCountListener(mock(ShipAPI.class));
        WeaponAPI first = mock(WeaponAPI.class);
        WeaponAPI second = mock(WeaponAPI.class);
        List<Boolean> firstBeats = new ArrayList<>();
        for (int hit = 0; hit < 8; hit++) {
            firstBeats.add(listener.countHit(first));
        }

        assertEquals(List.of(false, false, false, true, false, false, false, true), firstBeats);
        assertFalse(listener.countHit(second));
    }
}
