package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class NpcWeaponPalette {

    static final int MAX_EXTRA_LISTINGS = 2;

    private NpcWeaponPalette() {
    }

    public static List<AvailableWeapon> ordered(List<AvailableWeapon> palette, List<NpcPaletteBias> biases) {
        if (palette == null || biases.isEmpty()) {
            return palette;
        }
        List<PreferredWeapon> preferred = new ArrayList<>(palette.size());
        for (AvailableWeapon weapon : palette) {
            preferred.add(new PreferredWeapon(weapon, preferenceFor(weapon.getSpec(), biases)));
        }
        preferred.sort(Comparator.comparingInt(PreferredWeapon::preference).reversed());
        List<AvailableWeapon> ordered = new ArrayList<>(palette.size());
        for (PreferredWeapon weapon : preferred) {
            int listings = 1 + Math.min(MAX_EXTRA_LISTINGS, Math.max(0, weapon.preference()));
            for (int listing = 0; listing < listings; listing++) {
                ordered.add(weapon.weapon());
            }
        }
        return ordered;
    }

    static int preferenceFor(WeaponSpecAPI weapon, List<NpcPaletteBias> biases) {
        int preference = NpcPaletteBias.NEUTRAL;
        for (NpcPaletteBias bias : biases) {
            preference += bias.preferenceFor(weapon);
        }
        return preference;
    }

    private record PreferredWeapon(AvailableWeapon weapon, int preference) {
    }
}
