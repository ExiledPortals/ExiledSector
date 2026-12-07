package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.loading.ProjectileSpawnType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ShieldDeflectionListenerTest {

    private static DamagingProjectileAPI projectile(ProjectileSpawnType spawnType) {
        DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
        when(projectile.getSpawnType()).thenReturn(spawnType);
        return projectile;
    }

    @Test
    void onlyNonMissileProjectilesCanBeDeflected() {
        MissileAPI missile = mock(MissileAPI.class);
        when(missile.getSpawnType()).thenReturn(ProjectileSpawnType.MISSILE);

        assertTrue(ShieldDeflectionListener.isDeflectable(projectile(ProjectileSpawnType.BALLISTIC_AS_BEAM)));
        assertFalse(ShieldDeflectionListener.isDeflectable(missile));
        assertFalse(ShieldDeflectionListener.isDeflectable(projectile(ProjectileSpawnType.OTHER)));
        assertFalse(ShieldDeflectionListener.isDeflectable(mock(BeamAPI.class)));
    }
}
