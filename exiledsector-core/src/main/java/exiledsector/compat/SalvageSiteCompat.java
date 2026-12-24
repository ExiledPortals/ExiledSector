package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.procgen.SalvageEntityGenDataSpec;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.ModSettings;
import exiledsector.data.CsvRows;
import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class SalvageSiteCompat {

    public static final String DROPS_FIELD_ID = "exiledSector_socketableOtherModDrops";
    public static final boolean DEFAULT_DROPS = true;
    static final String FOLDER = ExiledSector.configPath("compat/salvage/");

    public record Source(String modName, String modId, List<String> testedVersions) {

        public String file() {
            return FOLDER + modId + ".csv";
        }

        public CompatTarget target() {
            return new CompatTarget(modName + " salvage sites", List.of(modId), testedVersions, () -> missingSites(this));
        }
    }

    public static final List<Source> SOURCES = List.of(
            new Source("Random Assortment of Things", RandomAssortmentCompat.MOD_ID, List.of("3.3.1", "3.4.1")),
            new Source("Industrial Evolution", IndustrialEvolutionCompat.MOD_ID, List.of("4.1.b")),
            new Source("Knights of Ludd", "knights_of_ludd", List.of("1.4.0")),
            new Source("Secrets of the Frontier", "secretsofthefrontier", List.of("0.15.1", "0.15.3a")),
            new Source("Arthr's Ships n Shit", "arthrships", List.of("0.100-dev")),
            new Source("What We Left Behind", "niko_morePlanetaryConditions", List.of("4.5.3")),
            new Source("Ship Mastery System", "shipmasterysystem", List.of("2.0.8")),
            new Source("Unthemed Weapons Collection", "unthemedweapons", List.of("0.7.4", "0.7.6")),
            new Source("DIY Planets", "diyplanets", List.of("1.0.30")),
            new Source("Ashes of the Domain: Vaults of Knowledge", "aotd_vok", List.of("5.0.7", "6.0.0")));

    private SalvageSiteCompat() {
    }

    public static boolean dropsEnabled() {
        return ModSettings.booleanOr(DROPS_FIELD_ID, DEFAULT_DROPS);
    }

    public static List<CompatTarget> targets() {
        return SOURCES.stream().map(Source::target).toList();
    }

    public static List<Source> enabledSources() {
        return SOURCES.stream().filter(source -> source.target().isEnabled()).toList();
    }

    public static JSONArray rows(Source source) throws IOException, JSONException {
        return ModCsv.rows("site", source.file());
    }

    private static List<String> missingSites(Source source) {
        List<String> missing = new ArrayList<>();
        try {
            CsvRows.forEachIdRow(rows(source), "site", (site, row) -> {
                if (!hasEntitySpec(site)) {
                    missing.add("the salvage site " + site);
                }
            });
        } catch (IOException | JSONException e) {
            missing.add("a readable " + source.file() + " (" + e.getMessage() + ")");
        }
        return missing;
    }

    private static boolean hasEntitySpec(String site) {
        return CompatTarget.specExists(() -> Global.getSettings().getCustomEntitySpec(site))
                || CompatTarget.specExists(() -> Global.getSettings().getSpec(SalvageEntityGenDataSpec.class, site, true));
    }
}
