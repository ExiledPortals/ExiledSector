package exiledsector.skills.npc.weapon;

import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcSupplements;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.level.NpcBuildQuality;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record NpcFittedSupplements(List<String> fittedWeaponIds, NpcBuildQuality quality, String jobId) implements NpcSupplements.Source {

    public NpcFittedSupplements {
        fittedWeaponIds = fittedWeaponIds == null ? List.of() : List.copyOf(fittedWeaponIds);
        quality = quality == null ? NpcBuildQuality.FACTION : quality;
    }

    @Override
    public NpcSupplements supplementsFor(NpcBuildIdentity identity, String roleId) {
        Set<NpcWeaponFamily> focusFamilies = identity.focusFamilies();
        if (fittedWeaponIds.isEmpty() || focusFamilies.isEmpty()) {
            return NpcSupplements.NONE;
        }
        boolean onlyGapFillers = quality.followsFocus();
        NpcJobGap jobGap = onlyGapFillers ? NpcJobGap.of(jobId != null ? jobId : NpcJobs.ofRole(roleId), fittedWeaponIds, focusFamilies) : NpcJobGap.NONE;
        if (onlyGapFillers && jobGap.isEmpty()) {
            return NpcSupplements.NONE;
        }
        Map<NpcWeaponFamily, Set<String>> weaponIdsByFamily = new EnumMap<>(NpcWeaponFamily.class);
        Map<NpcWeaponFamily, Set<NpcWeaponAxis>> rolesByFamily = new EnumMap<>(NpcWeaponFamily.class);
        for (String weaponId : fittedWeaponIds) {
            NpcWeaponProfile weapon = NpcWeaponProfiles.of(weaponId);
            if (weapon == null || weapon.family() == null || focusFamilies.contains(weapon.family())) {
                continue;
            }
            Set<NpcWeaponAxis> filledRoles = onlyGapFillers ? jobGap.filledBy(weapon) : NpcJobGap.strongAxesOf(weapon);
            if (!filledRoles.isEmpty()) {
                weaponIdsByFamily.computeIfAbsent(weapon.family(), family -> new LinkedHashSet<>()).add(weaponId);
                rolesByFamily.computeIfAbsent(weapon.family(), family -> EnumSet.noneOf(NpcWeaponAxis.class)).addAll(filledRoles);
            }
        }
        List<NpcSupplements.Supplement> supplements = new ArrayList<>();
        rolesByFamily.forEach((family, roles) -> {
            Set<String> roleIds = new LinkedHashSet<>();
            Set<String> tags = new LinkedHashSet<>();
            for (NpcWeaponAxis role : roles) {
                roleIds.add(role.id());
                tags.addAll(NpcAxisTags.tagsFor(role).keySet());
            }
            if (!tags.isEmpty()) {
                supplements.add(new NpcSupplements.Supplement(family, weaponIdsByFamily.get(family), roleIds, tags));
            }
        });
        return supplements.isEmpty() ? NpcSupplements.NONE : new NpcSupplements(supplements, NpcSupplements.SHARE_CAP);
    }
}
