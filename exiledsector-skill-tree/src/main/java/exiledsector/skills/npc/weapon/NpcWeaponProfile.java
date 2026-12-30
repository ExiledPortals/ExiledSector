package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import exiledsector.skills.npc.identity.NpcWeaponFamily;

public record NpcWeaponProfile(String weaponId, WeaponSize size, NpcWeaponFamily family, NpcRoleProfile scores, boolean missileLike,
                               boolean guided, boolean limitedAmmo, NpcFireTraits fire, float shieldSpike) {

    public NpcWeaponProfile {
        scores = scores == null ? NpcRoleProfile.NONE : scores;
        fire = fire == null ? NpcFireTraits.NONE : fire;
    }

    public NpcWeaponProfile(String weaponId, WeaponSize size, NpcWeaponFamily family, NpcRoleProfile scores, boolean missileLike,
                            boolean guided, boolean limitedAmmo) {
        this(weaponId, size, family, scores, missileLike, guided, limitedAmmo, NpcFireTraits.NONE, 0f);
    }

    public float score(NpcWeaponAxis axis) {
        return scores.score(axis);
    }
}
