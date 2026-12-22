package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.GameSpecs;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.splash.NpcSplashStops;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

final class NpcPlanWeapons {

    static final NpcPlanWeapons NONE = new NpcPlanWeapons(Set.of(), List.of());

    private final Set<String> keptOutWeaponIds;
    private final List<WeaponSpecAPI> addedWeapons;

    private NpcPlanWeapons(Set<String> keptOutWeaponIds, List<WeaponSpecAPI> addedWeapons) {
        this.keptOutWeaponIds = Set.copyOf(keptOutWeaponIds);
        this.addedWeapons = List.copyOf(addedWeapons);
    }

    static NpcPlanWeapons of(NpcElitePlan plan, FactionAPI faction, DefaultFleetInflaterParams params, boolean splashesForbidden) {
        if (plan == null || plan.weaponWeights().isEmpty()) {
            return NONE;
        }
        Integer maxTier = NpcInflaterMaxTier.of(params);
        Set<String> keptOutWeaponIds = new HashSet<>();
        List<WeaponSpecAPI> addedWeapons = new ArrayList<>();
        new TreeMap<>(plan.weaponWeights()).forEach((weaponId, weight) -> {
            if (plan.keepsOut(weaponId)) {
                keptOutWeaponIds.add(weaponId);
                return;
            }
            boolean known = faction != null && faction.knowsWeapon(weaponId);
            WeaponSpecAPI weapon = known || splashesForbidden ? null : GameSpecs.weaponOrNull(weaponId);
            if (weapon != null && !NpcSplashStops.stops(weapon) && (maxTier == null || weapon.getTier() <= maxTier)) {
                addedWeapons.add(weapon);
            }
        });
        return new NpcPlanWeapons(keptOutWeaponIds, addedWeapons);
    }

    List<AvailableWeapon> applyTo(List<AvailableWeapon> palette) {
        if (palette == null || keptOutWeaponIds.isEmpty() && addedWeapons.isEmpty()) {
            return palette;
        }
        Set<String> listedWeaponIds = new HashSet<>();
        List<AvailableWeapon> planned = new ArrayList<>(palette.size() + addedWeapons.size());
        for (AvailableWeapon available : palette) {
            if (!keptOutWeaponIds.contains(available.getId())) {
                planned.add(available);
                listedWeaponIds.add(available.getId());
            }
        }
        for (WeaponSpecAPI weapon : addedWeapons) {
            if (listedWeaponIds.add(weapon.getWeaponId())) {
                planned.add(new DefaultFleetInflater.AvailableWeaponImpl(weapon, NpcWeaponStep.AVAILABLE_COUNT));
            }
        }
        return planned;
    }

    List<WeaponSpecAPI> added() {
        return addedWeapons;
    }

    boolean keepsOut(String weaponId) {
        return keptOutWeaponIds.contains(weaponId);
    }
}
