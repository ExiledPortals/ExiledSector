package exiledsector.charts.officer.scar;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScarDModOriginsTest {

    private static final String MISSILE_SCAR = "missile_scar";
    private static final String PLAIN_SCAR = "plain_scar";
    private static final Map<String, ScarRow> ROWS = Map.of(
            MISSILE_SCAR, new ScarRow(MISSILE_SCAR, null, 0f, List.of(), List.of("damaged_mounts"), 0),
            PLAIN_SCAR, new ScarRow(PLAIN_SCAR, null, 0f, List.of(), List.of(), 0),
            ScarTable.FALLBACK_SCAR_ID, ScarFixtures.fallback());

    private static Map<String, List<String>> dModsByScar(Map<String, Integer> scars, List<String> dModIds, Map<String, String> origins) {
        return ScarDModOrigins.byScar(scars, dModIds, origins, ROWS::get);
    }

    private static Map<String, Integer> scars(Object... scarsAndStacks) {
        Map<String, Integer> scars = new LinkedHashMap<>();
        for (int index = 0; index < scarsAndStacks.length; index += 2) {
            scars.put((String) scarsAndStacks[index], (Integer) scarsAndStacks[index + 1]);
        }
        return scars;
    }

    @Test
    void recordedOriginsPlaceEachDModUnderItsScar() {
        Map<String, List<String>> byScar = dModsByScar(scars(MISSILE_SCAR, 1, ScarTable.FALLBACK_SCAR_ID, 1),
                List.of("damaged_mounts", "faulty_grid"), Map.of("damaged_mounts", ScarTable.FALLBACK_SCAR_ID, "faulty_grid", MISSILE_SCAR));

        assertEquals(List.of("faulty_grid"), byScar.get(MISSILE_SCAR));
        assertEquals(List.of("damaged_mounts"), byScar.get(ScarTable.FALLBACK_SCAR_ID));
    }

    @Test
    void anUnrecordedDModGoesToTheScarNamingItThenToTheOnlyScarLeftWithoutOne() {
        Map<String, List<String>> byScar = dModsByScar(scars(ScarTable.FALLBACK_SCAR_ID, 1, MISSILE_SCAR, 1),
                List.of("faulty_grid", "damaged_mounts"), Map.of());

        assertEquals(List.of("damaged_mounts"), byScar.get(MISSILE_SCAR));
        assertEquals(List.of("faulty_grid"), byScar.get(ScarTable.FALLBACK_SCAR_ID));
    }

    @Test
    void anUnrecordedDModStaysUnplacedWhenSeveralScarsCouldHaveAddedIt() {
        Map<String, List<String>> byScar = dModsByScar(scars(ScarTable.FALLBACK_SCAR_ID, 1, PLAIN_SCAR, 1),
                List.of("faulty_grid"), Map.of());

        assertEquals(List.of(), byScar.get(ScarTable.FALLBACK_SCAR_ID));
        assertEquals(List.of(), byScar.get(PLAIN_SCAR));
    }

    @Test
    void aScarHoldsNoMoreUnrecordedDModsThanItHasStacks() {
        Map<String, List<String>> byScar = dModsByScar(scars(ScarTable.FALLBACK_SCAR_ID, 1),
                List.of("faulty_grid", "comp_armor"), Map.of());

        assertEquals(List.of("faulty_grid"), byScar.get(ScarTable.FALLBACK_SCAR_ID));
    }
}
