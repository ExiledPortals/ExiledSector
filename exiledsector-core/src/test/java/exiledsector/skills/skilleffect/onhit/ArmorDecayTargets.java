package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

final class ArmorDecayTargets {

    private ArmorDecayTargets() {
    }

    static ShipAPI armoredTarget(ArmorGridAPI grid, Vector2f point, int owner) {
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat armorTaken = mock(MutableStat.class);
        when(armorTaken.getModifiedValue()).thenReturn(1f);
        when(stats.getArmorDamageTakenMult()).thenReturn(armorTaken);
        when(target.getMutableStats()).thenReturn(stats);
        when(target.getOwner()).thenReturn(owner);
        when(target.getArmorGrid()).thenReturn(grid);
        when(grid.getGrid()).thenReturn(new float[5][5]);
        when(grid.getCellAtLocation(point)).thenReturn(new int[]{2, 2});
        when(grid.getArmorValue(anyInt(), anyInt())).thenReturn(100f);
        return target;
    }

    static ArmorDecay decay(ShipAPI target) {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(target).addListener(captor.capture());
        ArmorDecay armorDecay = (ArmorDecay) captor.getValue();
        when(target.getListeners(ArmorDecay.class)).thenReturn(List.of(armorDecay));
        return armorDecay;
    }
}
