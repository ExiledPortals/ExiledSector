package exiledsector.items.drop;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

public final class UniqueSourceCheck {

    private static final Logger LOG = Logger.getLogger(UniqueSourceCheck.class);

    private UniqueSourceCheck() {
    }

    public static void logUnreachableSources() {
        try {
            Set<String> knownFactionIds = new HashSet<>();
            for (FactionSpecAPI factionSpec : Global.getSettings().getAllFactionSpecs()) {
                knownFactionIds.add(factionSpec.getId());
            }
            for (String warning : unreachableSources(ItemDefinitions.all(), knownFactionIds, SalvageSiteDrops::hasUniqueRoll)) {
                LOG.warn(ExiledSector.LOG_PREFIX + warning);
            }
        } catch (RuntimeException e) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Could not check where the unique items drop", e);
        }
    }

    static List<String> unreachableSources(Collection<ItemDefinition> definitions, Set<String> knownFactionIds, BiPredicate<ItemDefinition, String> siteRollsUniques) {
        List<String> warnings = new ArrayList<>();
        for (ItemDefinition definition : definitions) {
            for (UniqueSource source : definition.uniqueSources()) {
                if (source.kind() == UniqueSource.Kind.FACTION && !knownFactionIds.isEmpty() && !knownFactionIds.contains(source.sourceId())) {
                    warnings.add(definition.id() + " favours " + source.text() + ", but no faction with that id is loaded, so that bonus never applies");
                } else if (source.kind() == UniqueSource.Kind.SITE && !siteRollsUniques.test(definition, source.sourceId())) {
                    warnings.add(definition.id() + " drops from " + source.text() + ", but " + SalvageSiteDrops.DATA_PATH
                            + " has no row for that site with a " + SalvageSiteDrops.uniqueChanceColumn(definition)
                            + " above zero, so it can never drop there");
                }
            }
        }
        return warnings;
    }
}
