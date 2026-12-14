package exiledsector.testkit;

import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import org.lwjgl.util.vector.Vector2f;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class TestWeaponSlot {

    private final String slotId;
    private WeaponType weaponType = WeaponType.BALLISTIC;
    private WeaponSize slotSize = WeaponSize.SMALL;
    private float lengthwise;
    private float sideways;
    private float angle;
    private float arc;
    private boolean hardpoint;
    private boolean builtIn;

    private TestWeaponSlot(String slotId) {
        this.slotId = slotId;
    }

    public static TestWeaponSlot slot(String slotId) {
        return new TestWeaponSlot(slotId);
    }

    public TestWeaponSlot type(WeaponType weaponType) {
        this.weaponType = weaponType;
        return this;
    }

    public TestWeaponSlot size(WeaponSize slotSize) {
        this.slotSize = slotSize;
        return this;
    }

    public TestWeaponSlot at(float lengthwise, float sideways) {
        this.lengthwise = lengthwise;
        this.sideways = sideways;
        return this;
    }

    public TestWeaponSlot angle(float angle) {
        this.angle = angle;
        return this;
    }

    public TestWeaponSlot arc(float arc) {
        this.arc = arc;
        return this;
    }

    public TestWeaponSlot hardpoint() {
        this.hardpoint = true;
        return this;
    }

    public TestWeaponSlot builtIn() {
        this.builtIn = true;
        return this;
    }

    public WeaponSlotAPI build() {
        WeaponSlotAPI slot = mock(WeaponSlotAPI.class);
        when(slot.getId()).thenReturn(slotId);
        when(slot.getWeaponType()).thenReturn(weaponType);
        when(slot.getSlotSize()).thenReturn(slotSize);
        when(slot.getLocation()).thenReturn(new Vector2f(lengthwise, sideways));
        when(slot.getAngle()).thenReturn(angle);
        when(slot.getArc()).thenReturn(arc);
        when(slot.isHardpoint()).thenReturn(hardpoint);
        when(slot.isTurret()).thenReturn(!hardpoint);
        when(slot.isBuiltIn()).thenReturn(builtIn);
        return slot;
    }
}
