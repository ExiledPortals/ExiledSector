package exiledsector.skills.npc.theme;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;

import java.util.Map;

public final class NpcFleetThemeRecord {

    public static final String THEME_MEMORY_KEY = "$exiledSector_npcTheme";
    public static final String SEED_MEMORY_KEY = "$exiledSector_npcFleetSeed";
    private static final int SEED_RADIX = Character.MAX_RADIX;

    private NpcFleetThemeRecord() {
    }

    public static NpcFleetTheme themeOf(CampaignFleetAPI fleet) {
        return fleet == null ? null : themeOf(fleet.getMemoryWithoutUpdate());
    }

    public static NpcFleetTheme themeOf(MemoryAPI fleetMemory) {
        String themeId = themeIdOf(fleetMemory);
        return themeId == null ? null : NpcFleetThemes.byId(themeId);
    }

    public static String themeIdOf(MemoryAPI fleetMemory) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(THEME_MEMORY_KEY);
        return stored instanceof String themeId && !themeId.isEmpty() ? themeId : null;
    }

    public static Long seedOf(MemoryAPI fleetMemory) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(SEED_MEMORY_KEY);
        if (!(stored instanceof String seedText) || seedText.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(seedText, SEED_RADIX);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static boolean isRolled(MemoryAPI fleetMemory) {
        return seedOf(fleetMemory) != null;
    }

    public static Map<String, Float> roleWeightsOf(CampaignFleetAPI fleet) {
        NpcFleetTheme theme = themeOf(fleet);
        return theme == null ? Map.of() : theme.roleWeights();
    }

    public static Map<String, Float> treeFocusOf(MemoryAPI fleetMemory) {
        NpcFleetTheme theme = themeOf(fleetMemory);
        return theme == null ? Map.of() : theme.treeFocus();
    }

    static void write(MemoryAPI fleetMemory, long seed, NpcFleetTheme theme) {
        fleetMemory.set(SEED_MEMORY_KEY, Long.toString(seed, SEED_RADIX));
        if (theme != null) {
            fleetMemory.set(THEME_MEMORY_KEY, theme.id());
        }
    }
}
