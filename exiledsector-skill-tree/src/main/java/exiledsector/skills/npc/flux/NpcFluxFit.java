package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.skills.npc.inflate.NpcOrdnance;
import exiledsector.skills.npc.level.NpcBuildQuality;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public record NpcFluxFit(WeakReference<ShipVariantAPI> fittedVariant, List<WeaponSpecAPI> palette, boolean asymmetric, NpcFluxOrdnance ordnance,
                         NpcBuildQuality quality) {

    public NpcFluxFit {
        palette = List.copyOf(palette);
        quality = quality == null ? NpcBuildQuality.FACTION : quality;
    }

    public static NpcFluxFit of(ShipVariantAPI fittedVariant, List<AvailableWeapon> palette, boolean asymmetric, NpcOrdnance commanderOrdnance,
                                NpcBuildQuality quality) {
        List<WeaponSpecAPI> weapons = distinctWeapons(palette);
        return new NpcFluxFit(new WeakReference<>(fittedVariant), weapons, asymmetric, NpcFluxOrdnance.of(commanderOrdnance, fittedVariant, weapons),
                quality);
    }

    boolean fitted(ShipVariantAPI variant) {
        return variant != null && variant == fittedVariant.get();
    }

    private static List<WeaponSpecAPI> distinctWeapons(List<AvailableWeapon> palette) {
        Map<String, WeaponSpecAPI> weaponsById = new TreeMap<>();
        if (palette != null) {
            for (AvailableWeapon offered : palette) {
                WeaponSpecAPI spec = offered == null ? null : offered.getSpec();
                if (spec != null) {
                    weaponsById.putIfAbsent(spec.getWeaponId(), spec);
                }
            }
        }
        return new ArrayList<>(weaponsById.values());
    }
}
