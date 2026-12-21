package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FactionSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class NpcWingSplashPool {

    private static List<FighterWingSpecAPI> cachedEligible;

    private NpcWingSplashPool() {
    }

    public static List<FighterWingSpecAPI> forFaction(FactionAPI faction, Long timestamp) {
        if (faction == null) {
            return List.of();
        }
        Set<String> knownWingIds = faction.getKnownFighters() == null ? Set.of() : faction.getKnownFighters();
        List<FighterWingSpecAPI> candidates = new ArrayList<>();
        for (FighterWingSpecAPI wing : eligible()) {
            if (!knownWingIds.contains(wing.getId()) || !faction.isFighterKnownAt(wing.getId(), timestamp)) {
                candidates.add(wing);
            }
        }
        return List.copyOf(candidates);
    }

    public static void clearCache() {
        cachedEligible = null;
    }

    private static List<FighterWingSpecAPI> eligible() {
        if (cachedEligible == null) {
            SettingsAPI settings = Global.getSettings();
            Set<String> knownByAnyFaction = knownByAnyFactionSpec(settings);
            Collection<FighterWingSpecAPI> wingSpecs = settings.getAllFighterWingSpecs();
            List<FighterWingSpecAPI> eligible = new ArrayList<>();
            for (FighterWingSpecAPI wing : wingSpecs == null ? List.<FighterWingSpecAPI>of() : wingSpecs) {
                if (!NpcSplashStops.stops(wing) && knownByAnyFaction.contains(wing.getId()) && wing.getRole() != null) {
                    eligible.add(wing);
                }
            }
            eligible.sort(Comparator.comparing(FighterWingSpecAPI::getId));
            cachedEligible = List.copyOf(eligible);
        }
        return cachedEligible;
    }

    private static Set<String> knownByAnyFactionSpec(SettingsAPI settings) {
        Set<String> known = new HashSet<>();
        List<FactionSpecAPI> factionSpecs = settings.getAllFactionSpecs();
        for (FactionSpecAPI factionSpec : factionSpecs == null ? List.<FactionSpecAPI>of() : factionSpecs) {
            if (factionSpec != null && !Factions.PLAYER.equals(factionSpec.getId()) && factionSpec.getKnownFighters() != null) {
                known.addAll(factionSpec.getKnownFighters());
            }
        }
        return known;
    }
}
