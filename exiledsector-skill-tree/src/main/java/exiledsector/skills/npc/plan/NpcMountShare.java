package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.GameSpecs;
import exiledsector.SpecTraits;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.splash.NpcAutofitRules;
import exiledsector.skills.npc.weapon.NpcWeaponProperty;
import exiledsector.skills.npc.weapon.NpcWeaponRule;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class NpcMountShare {

    private NpcMountShare() {
    }

    static float reachable(NpcWeaponRule rule, ShipHullSpecAPI hullSpec, Collection<WeaponSpecAPI> palette) {
        List<WeaponSpecAPI> offered = palette.stream().filter(weapon -> rule.property().asksForPointDefense() || !SpecTraits.isPointDefense(weapon))
                .sorted(Comparator.comparingDouble(NpcWeaponRule::ordnanceOf)).toList();
        Map<String, String> builtInWeaponIds = hullSpec.getBuiltInWeapons() == null ? Map.of() : hullSpec.getBuiltInWeapons();
        List<WeaponSpecAPI> fitted = new ArrayList<>();
        for (WeaponSlotAPI slot : hullSpec.getAllWeaponSlotsCopy()) {
            if (!NpcHullFrame.isMount(slot)) {
                continue;
            }
            String builtInWeaponId = builtInWeaponIds.get(slot.getId());
            WeaponSpecAPI weapon = builtInWeaponId != null ? GameSpecs.weaponOrNull(builtInWeaponId) : bestFor(slot, rule, offered);
            if (weapon != null) {
                fitted.add(weapon);
            }
        }
        return rule.shareIn(fitted);
    }

    private static WeaponSpecAPI bestFor(WeaponSlotAPI slot, NpcWeaponRule rule, List<WeaponSpecAPI> cheapestFirst) {
        List<WeaponSpecAPI> fitting = cheapestFirst.stream().filter(weapon -> slot.weaponFits(weapon) && NpcAutofitRules.arcAllows(slot, weapon)).toList();
        WeaponSpecAPI best = null;
        float bestGain = 0f;
        for (WeaponSpecAPI weapon : fitting) {
            float gain = gainOf(weapon, rule.property(), rule.share());
            if (gain > bestGain) {
                best = weapon;
                bestGain = gain;
            }
        }
        return best != null || fitting.isEmpty() ? best : fitting.get(fitting.size() / 2);
    }

    private static float gainOf(WeaponSpecAPI weapon, NpcWeaponProperty property, float wantedShare) {
        return NpcWeaponRule.ordnanceOf(weapon) * (property.match(weapon) - wantedShare);
    }
}
