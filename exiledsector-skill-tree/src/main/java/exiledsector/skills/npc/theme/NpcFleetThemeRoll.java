package exiledsector.skills.npc.theme;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.Seeds;
import exiledsector.data.WeightedPick;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.skills.npc.faction.NpcFactionVolumes;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

public final class NpcFleetThemeRoll {

    public static final String THEMED_SECTOR_MEMORY_KEY = "$exiledSector_npcFleetThemesFromStart";
    static final float THEME_CHANCE = 0.25f;
    public static final String NAME_KEY_PREFIX = "npcTheme.name.";
    private static final String FLEET_SEED_SALT = "|npcFleet";
    private static final String ROUTE_SEED_PREFIX = "route|";

    private NpcFleetThemeRoll() {
    }

    public static void rollAndName(CampaignFleetAPI fleet) {
        if (!mayRoll(fleet)) {
            return;
        }
        String factionId = NpcFleetIdentity.themeFactionIdOf(fleet);
        String fleetType = fleet.getMemoryWithoutUpdate().getString(MemFlags.MEMORY_KEY_FLEET_TYPE);
        long seed = seedFor(fleet);
        NpcFleetTheme theme = pick(factionId, fleetType, Seeds.random(seed));
        NpcFleetThemeRecord.write(fleet.getMemoryWithoutUpdate(), seed, theme);
        String themedName = theme == null ? null : nameFor(factionId, theme.id());
        if (themedName != null) {
            fleet.setName(themedName);
        }
    }

    public static void markThemedFromStart(SectorAPI sector) {
        sector.getMemoryWithoutUpdate().set(THEMED_SECTOR_MEMORY_KEY, true);
    }

    public static void markOlderFleetsUnthemed(SectorAPI sector) {
        MemoryAPI sectorMemory = sector.getMemoryWithoutUpdate();
        if (sectorMemory.contains(THEMED_SECTOR_MEMORY_KEY)) {
            return;
        }
        for (LocationAPI location : sector.getAllLocations()) {
            for (CampaignFleetAPI fleet : location.getFleets()) {
                if (mayRoll(fleet)) {
                    NpcFleetThemeRecord.write(fleet.getMemoryWithoutUpdate(), seedFor(fleet), null);
                }
            }
        }
        markThemedFromStart(sector);
    }

    public static NpcFleetTheme pick(String factionId, String fleetType, Random random) {
        if (random.nextFloat() >= THEME_CHANCE) {
            return null;
        }
        String factionVolume = NpcFactionVolumes.volumeFor(factionId);
        Map<NpcFleetTheme, Float> weightByTheme = new LinkedHashMap<>();
        for (NpcFleetTheme theme : NpcFleetThemes.all()) {
            weightByTheme.put(theme, theme.weightFor(factionId, factionVolume, fleetType));
        }
        return WeightedPick.pick(weightByTheme, random);
    }

    public static boolean mayRoll(CampaignFleetAPI fleet) {
        if (fleet == null || fleet.isPlayerFleet() || fleet.isStationMode() || fleet.getFaction() == null) {
            return false;
        }
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        return memory != null && !NpcFleetThemeRecord.isRolled(memory) && NpcFleetIdentity.hasVanillaName(fleet, memory)
                && !NpcFleetIdentity.hasOwnIdentity(fleet, memory);
    }

    static long seedFor(CampaignFleetAPI fleet) {
        Long routeSeed = NpcFleetRoutes.seedOf(fleet);
        String fleetKey = routeSeed != null ? ROUTE_SEED_PREFIX + routeSeed : fleet.getId();
        return Seeds.random(Global.getSector().getSeedString() + "|" + fleetKey + FLEET_SEED_SALT).nextLong();
    }

    public static String nameFor(String factionId, String themeId) {
        return I18n.forGameText(() -> {
            String factionKey = NAME_KEY_PREFIX + themeId + "." + factionId;
            if (Translation.has(factionKey)) {
                return Translation.text(factionKey);
            }
            String themeKey = NAME_KEY_PREFIX + themeId;
            boolean mayUseThemeName = !NpcFleetIdentity.FACTIONS_NAMED_IN_FULL.contains(factionId);
            return mayUseThemeName && Translation.has(themeKey) ? Translation.text(themeKey) : null;
        });
    }
}
