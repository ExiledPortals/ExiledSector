package exiledsector.charts.atlas;

import exiledsector.charts.ChartTables;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AtlasFingerprintTest {

    private static final long SEED = 0x41544c4153L;
    private static final int RADIUS = 36;
    private static final String FINGERPRINT = "4eaf12d8c2f2abb4089ea55aa150d41c4174824bcf77315e35ccbb8ae63d6228";

    private static String nodeLine(AtlasGenerator generator, AtlasCell cell) {
        AtlasNode node = generator.node(cell);
        return "AtlasNode[cell=" + cell + ", mapX=" + generator.mapX(cell) + ", mapY=" + generator.mapY(cell) + ", isVoid=" + node.isVoid()
                + ", regionId=" + node.regionId() + ", factionId=" + generator.factionAt(cell) + ", layoutId=" + node.layoutId() + ", anomalyIds="
                + node.anomalyIds() + ", specialId=" + node.specialId() + ", infestationId=" + node.infestationId() + ", lanes=" + generator.lanes(cell)
                + "]";
    }

    @Test
    void theShippedAtlasBuildsTheSameMapFromTheSameSeed() throws Exception {
        ChartTables.loadShipped();
        ChartTables.loadFeatures();
        ChartTables.loadAnomalies();
        TestAtlasData.loadShipped();
        AtlasRules rules = AtlasData.rules();
        Set<String> flags = new HashSet<>();
        rules.regions().forEach(region -> flags.add(region.unlock()));
        rules.specials().forEach(special -> flags.add(special.unlock()));
        AtlasGenerator generator = new AtlasGenerator(SEED, rules, new AtlasUnlocks(modId -> true, flags), AtlasEffects.NONE, TestAtlasRules.NO_MEMORY);

        StringBuilder map = new StringBuilder();
        for (AtlasCell cell : AtlasCell.ORIGIN.around(RADIUS)) {
            map.append(nodeLine(generator, cell)).append(generator.factionAt(cell)).append(generator.biomeOf(cell))
                    .append(generator.infestationSource(cell)).append('\n');
            float x = generator.displayX(cell);
            float y = generator.displayY(cell);
            for (int step = 0; step < 4; step++) {
                map.append(generator.cloudAt(x + step * 0.25f, y + step * 0.125f) ? '#' : '.');
            }
            map.append('\n');
        }
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(map.toString().getBytes(StandardCharsets.UTF_8));

        assertEquals(FINGERPRINT, HexFormat.of().formatHex(digest));
    }
}
