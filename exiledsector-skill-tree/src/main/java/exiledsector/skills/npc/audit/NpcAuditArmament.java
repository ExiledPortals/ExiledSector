package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.SpecTraits;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcLoadoutProfile;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public record NpcAuditArmament(NpcLoadoutProfile damage, NpcGunRange gunRange, float pointDefense, float flak, int interceptorWings) {

    public static final NpcAuditArmament NONE = new NpcAuditArmament(NpcLoadoutProfile.NONE, NpcGunRange.NONE, 0f, 0f, 0);

    public NpcAuditArmament {
        damage = damage == null ? NpcLoadoutProfile.NONE : damage;
        gunRange = gunRange == null ? NpcGunRange.NONE : gunRange;
    }

    public static NpcAuditArmament of(ShipVariantAPI variant) {
        List<WeaponSpecAPI> weapons = new ArrayList<>(NpcAuditWeapons.mainWeaponsBySlot(variant).values());
        weapons.addAll(NpcAuditWeapons.moduleWeapons(variant));
        return of(weapons, NpcAuditWeapons.interceptorWings(variant));
    }

    static NpcAuditArmament of(Collection<WeaponSpecAPI> weapons, int interceptorWings) {
        List<String> damageWeaponIds = new ArrayList<>();
        float pointDefense = 0f;
        float flak = 0f;
        for (WeaponSpecAPI weapon : weapons) {
            if (!SpecTraits.isPointDefense(weapon)) {
                damageWeaponIds.add(weapon.getWeaponId());
            }
            if (NpcAuditWeapons.countsAsPointDefense(weapon)) {
                pointDefense += NpcWeaponShare.mountWeight(weapon.getSize());
            } else if (NpcAuditWeapons.isFlak(weapon)) {
                flak += NpcWeaponShare.mountWeight(weapon.getSize());
            }
        }
        return new NpcAuditArmament(NpcWeaponProfiles.loadoutOf(damageWeaponIds, profile -> true), NpcGunRange.of(weapons), pointDefense, flak,
                interceptorWings);
    }

    public float damageMountWeight() {
        return damage.totalMountWeight();
    }

    public float weightedScore(NpcWeaponAxis axis) {
        return damage.mountWeightedScores().score(axis);
    }

    public float share(NpcWeaponAxis axis) {
        return damage.profile().score(axis);
    }
}
