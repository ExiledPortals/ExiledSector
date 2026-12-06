package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.AdditionalMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ArmorEnergizerListenerTest {

    private static final float MAX_CHARGE = ArmorEnergizerListener.MAX_CHARGE.of(HullSize.FRIGATE);

    private final FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
    private final ShieldAPI shield = mock(ShieldAPI.class);

    private ShipAPI ship() {
        ShipAPI ship = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS);
        when(ship.getMutableStats()).thenReturn(stats);
        when(stats.getDynamic().getValue(ArmorEnergizerListener.ARMOR_FLAT_KEY, 0f)).thenReturn(300f);
        when(stats.getDynamic().getValue(ArmorEnergizerListener.DAMAGE_TAKEN_PERCENT_KEY, 0f)).thenReturn(50f);
        when(ship.isAlive()).thenReturn(true);
        when(ship.getId()).thenReturn("energizer");
        when(ship.getHullSize()).thenReturn(HullSize.FRIGATE);
        when(ship.getFluxTracker()).thenReturn(flux);
        when(ship.getShield()).thenReturn(shield);
        when(shield.isOn()).thenReturn(true);
        return ship;
    }

    private static float grantedArmor(ShipAPI ship) {
        ArgumentCaptor<Float> armor = ArgumentCaptor.forClass(Float.class);
        verify(ship.getMutableStats().getEffectiveArmorBonus(), atLeastOnce()).modifyFlat(anyString(), armor.capture());
        return armor.getValue();
    }

    private static float armorAtCharge(float charge) {
        return 300f * (float) Math.sqrt(charge / MAX_CHARGE);
    }

    private static DamageAPI damage(float amount) {
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(amount);
        return damage;
    }

    @Test
    void hardFluxGainedChargesTheMatrixUpToItsLimit() {
        ShipAPI ship = ship();
        ArmorEnergizerListener listener = new ArmorEnergizerListener(ship);
        when(flux.getHardFlux()).thenReturn(0f, MAX_CHARGE * 0.4f, MAX_CHARGE * 0.3f, MAX_CHARGE * 2f);

        listener.advance(0.1f);
        listener.advance(0.1f);
        assertEquals(armorAtCharge(MAX_CHARGE * 0.4f), grantedArmor(ship), 1e-3f);
        listener.advance(0.1f);
        assertEquals(armorAtCharge(MAX_CHARGE * 0.4f), grantedArmor(ship), 1e-3f);
        listener.advance(0.1f);
        assertEquals(armorAtCharge(MAX_CHARGE), grantedArmor(ship), 1e-3f);
    }

    @Test
    void aFullChargeGrantsTheWholeArmorAndDamageReduction() {
        ShipAPI ship = ship();
        ArmorEnergizerListener listener = new ArmorEnergizerListener(ship);
        when(flux.getHardFlux()).thenReturn(0f, MAX_CHARGE);

        listener.advance(0.1f);
        listener.advance(0.1f);

        verify(ship.getMutableStats().getEffectiveArmorBonus()).modifyFlat(anyString(), eq(300f, 1e-3f));
        verify(ship.getMutableStats().getHullDamageTakenMult()).modifyPercent(anyString(), eq(-50f, 1e-3f));
    }

    @Test
    void aQuarterChargeGrantsHalfThroughTheSquareRoot() {
        ShipAPI ship = ship();
        ArmorEnergizerListener listener = new ArmorEnergizerListener(ship);
        when(flux.getHardFlux()).thenReturn(0f, MAX_CHARGE / 4f);

        listener.advance(0.1f);
        listener.advance(0.1f);

        verify(ship.getMutableStats().getEffectiveArmorBonus()).modifyFlat(anyString(), eq(150f, 1e-3f));
    }

    @Test
    void theChargeDecaysWhileShieldsAreDown() {
        ShipAPI ship = ship();
        ArmorEnergizerListener listener = new ArmorEnergizerListener(ship);
        when(flux.getHardFlux()).thenReturn(0f, MAX_CHARGE / 2f, MAX_CHARGE / 2f);
        listener.advance(0.1f);
        listener.advance(0.1f);

        when(shield.isOn()).thenReturn(false);
        listener.advance(2f);

        assertEquals(armorAtCharge(MAX_CHARGE / 2f - 2f * ArmorEnergizerListener.DECAY_PER_SECOND), grantedArmor(ship), 1e-3f);
    }

    @Test
    void hitsNotTakenByShieldsDrainTheCharge() {
        ShipAPI ship = ship();
        ArmorEnergizerListener listener = new ArmorEnergizerListener(ship);
        when(flux.getHardFlux()).thenReturn(0f, MAX_CHARGE / 2f);
        listener.advance(0.1f);
        listener.advance(0.1f);

        listener.modifyDamageTaken(null, ship, damage(100f), new Vector2f(), true);
        listener.advance(0f);
        assertEquals(armorAtCharge(MAX_CHARGE / 2f), grantedArmor(ship), 1e-3f);
        listener.modifyDamageTaken(null, ship, damage(100f), new Vector2f(), false);
        listener.advance(0f);
        assertEquals(armorAtCharge(MAX_CHARGE / 2f - 100f * ArmorEnergizerListener.HIT_DRAIN_PERCENT / 100f), grantedArmor(ship), 1e-3f);
    }
}
