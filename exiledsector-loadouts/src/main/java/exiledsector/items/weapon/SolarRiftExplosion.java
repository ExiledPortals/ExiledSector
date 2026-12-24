package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ProximityExplosionEffect;
import com.fs.starfarer.api.impl.combat.NegativeExplosionVisual;
import com.fs.starfarer.api.impl.combat.RiftCascadeMineExplosion;

import java.awt.Color;

public final class SolarRiftExplosion implements ProximityExplosionEffect {

    static final String MINELAYER_WEAPON_ID = "exiledsector_solar_minelayer";
    private static final Color SOLAR_EDGE = new Color(255, 190, 60, 255);
    private static final Color SOLAR_UNDERGLOW = new Color(150, 80, 0, 100);
    private static final float RIFT_RADIUS = 10f;
    private static final float RIFT_THICKNESS = 50f;

    @Override
    public void onExplosion(DamagingProjectileAPI explosion, DamagingProjectileAPI originalProjectile) {
        NegativeExplosionVisual.NEParams riftParams = RiftCascadeMineExplosion.createStandardRiftParams(SOLAR_EDGE, RIFT_RADIUS);
        riftParams.thickness = RIFT_THICKNESS;
        riftParams.underglow = SOLAR_UNDERGLOW;
        RiftCascadeMineExplosion.spawnStandardRift(explosion, riftParams);
    }
}
