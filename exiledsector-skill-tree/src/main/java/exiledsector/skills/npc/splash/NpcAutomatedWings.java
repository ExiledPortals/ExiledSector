package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class NpcAutomatedWings {

    public static final String DATA_PATH = ExiledSector.configPath("npc_wing_splash_automated_allowed.csv");
    public static final String WING_COLUMN = "wing";
    private static final Logger LOG = Logger.getLogger(NpcAutomatedWings.class);
    private static final CsvTable<Set<String>> CREWED_SHIP_WING_IDS = new CsvTable<>(DATA_PATH, WING_COLUMN, LOG, Set.of(),
            (csv, rows) -> parseTable(rows));

    private NpcAutomatedWings() {
    }

    public static void load() {
        CREWED_SHIP_WING_IDS.load();
    }

    private static Set<String> parseTable(JSONArray rows) throws JSONException {
        Set<String> allowedWingIds = new HashSet<>();
        CsvRows.forEachIdRow(rows, WING_COLUMN, (allowedWingId, row) -> allowedWingIds.add(allowedWingId));
        return Collections.unmodifiableSet(allowedWingIds);
    }

    public static boolean automated(FighterWingSpecAPI wing) {
        return wing.hasTag(Tags.AUTOMATED_FIGHTER) || crewless(wing);
    }

    public static boolean fitsShip(FighterWingSpecAPI wing, boolean automatedShip) {
        return automatedShip || !automated(wing) || CREWED_SHIP_WING_IDS.get().contains(wing.getId());
    }

    private static boolean crewless(FighterWingSpecAPI wing) {
        ShipVariantAPI fighterVariant = wing.getVariant();
        ShipHullSpecAPI fighterHull = fighterVariant == null ? null : fighterVariant.getHullSpec();
        return fighterHull != null && fighterHull.getMinCrew() <= 0f;
    }
}
