package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.SpecTraits;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;

import java.util.Collection;

public record NpcGunRange(float range, float mountWeight) {

    public static final NpcGunRange NONE = new NpcGunRange(0f, 0f);

    public static NpcGunRange of(Collection<WeaponSpecAPI> fittedWeapons) {
        float weightedRange = 0f;
        float gunMountWeight = 0f;
        for (WeaponSpecAPI weapon : fittedWeapons) {
            if (!isGun(weapon)) {
                continue;
            }
            float mountWeight = NpcWeaponShare.mountWeight(weapon.getSize());
            weightedRange += mountWeight * weapon.getMaxRange();
            gunMountWeight += mountWeight;
        }
        return gunMountWeight <= 0f ? NONE : new NpcGunRange(weightedRange / gunMountWeight, gunMountWeight);
    }

    static boolean isGun(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = weapon == null ? null : NpcWeaponProfiles.of(weapon.getWeaponId());
        return profile != null && !profile.missileLike() && !SpecTraits.isPointDefense(weapon);
    }

    public boolean hasGuns() {
        return mountWeight > 0f && range > 0f;
    }
}
