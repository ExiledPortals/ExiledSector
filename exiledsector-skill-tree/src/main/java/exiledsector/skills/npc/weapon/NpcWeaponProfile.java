package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import exiledsector.skills.npc.identity.NpcWeaponFamily;

public record NpcWeaponProfile(String weaponId, WeaponSize size, NpcWeaponFamily family, NpcRoleProfile scores, boolean missileLike,
                               boolean guided, boolean limitedAmmo) {

    public NpcWeaponProfile {
        scores = scores == null ? NpcRoleProfile.NONE : scores;
    }

    public float score(NpcWeaponAxis axis) {
        return scores.score(axis);
    }
}
