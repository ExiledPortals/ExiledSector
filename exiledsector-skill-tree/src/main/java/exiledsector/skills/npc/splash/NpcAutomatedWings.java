package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;

import java.util.Set;

public final class NpcAutomatedWings {

    public static final String DATA_PATH = ExiledSector.configPath("npc_wing_splash_automated_allowed.csv");
    public static final String WING_COLUMN = "wing";
    private static final Logger LOG = Logger.getLogger(NpcAutomatedWings.class);
    private static final CsvTable<Set<String>> CREWED_SHIP_WING_IDS = CsvTable.idSet(DATA_PATH, WING_COLUMN, LOG);

    private NpcAutomatedWings() {
    }

    public static void load() {
        CREWED_SHIP_WING_IDS.load();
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
