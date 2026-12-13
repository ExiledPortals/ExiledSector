package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.loading.WeaponSpecAPI;

@FunctionalInterface
public interface NpcPaletteBias {

    int NEUTRAL = 0;

    int preferenceFor(WeaponSpecAPI weapon);
}
