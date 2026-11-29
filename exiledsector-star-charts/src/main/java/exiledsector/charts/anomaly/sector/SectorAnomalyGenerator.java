package exiledsector.charts.anomaly.sector;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.impl.campaign.procgen.themes.SectorThemeGenerator;
import com.fs.starfarer.api.impl.campaign.procgen.themes.ThemeGenContext;
import com.fs.starfarer.api.impl.campaign.procgen.themes.ThemeGenerator;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.Random;

public final class SectorAnomalyGenerator implements ThemeGenerator {

    public static final String THEME_ID = "exiledSector_sectorAnomalies";
    static final int ORDER = 2_000_000;
    static final long SEED_SALT = 0x534543414e4f4dL;
    private static final Logger LOG = Logger.getLogger(SectorAnomalyGenerator.class);

    private Random random = new Random();

    public static boolean addTo(List<ThemeGenerator> generators) {
        if (generators.stream().anyMatch(generator -> THEME_ID.equals(generator.getThemeId()))) {
            return false;
        }
        generators.add(new SectorAnomalyGenerator());
        return true;
    }

    public static void register() {
        addTo(SectorThemeGenerator.generators);
    }

    static long seedOf(SectorAPI sector) {
        String seedText = sector == null ? null : sector.getSeedString();
        return (seedText == null ? 0L : seedText.hashCode()) ^ SEED_SALT;
    }

    @Override
    public String getThemeId() {
        return THEME_ID;
    }

    @Override
    public void generateForSector(ThemeGenContext context, float allowedUnusedFraction) {
        SectorAPI sector = Global.getSector();
        if (sector == null) {
            return;
        }
        try {
            SectorAnomalies.generate(sector.getStarSystems(), seedOf(sector));
        } catch (RuntimeException | LinkageError e) {
            LOG.error("[ExiledSector] Placing the sector anomalies failed; this game starts without some of them", e);
        }
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public float getWeight() {
        return 0f;
    }

    @Override
    public Random getRandom() {
        return random;
    }

    @Override
    public void setRandom(Random random) {
        this.random = random;
    }
}
