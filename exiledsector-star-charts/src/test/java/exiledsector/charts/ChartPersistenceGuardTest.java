package exiledsector.charts;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.charts.anomaly.breach.BreachCorePlugin;
import exiledsector.charts.anomaly.breach.BreachSupplyBuff;
import exiledsector.charts.anomaly.breach.BreachTerrainPlugin;
import exiledsector.charts.anomaly.convoy.ConvoyIntel;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.objective.ChartObjectiveIntel;
import exiledsector.charts.run.ChartContentListener;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunState;
import exiledsector.charts.wormhole.ChartWormholePlugin;
import exiledsector.items.ItemSaveAliases;
import exiledsector.items.ItemTypes;
import exiledsector.testkit.SavedClassGuard;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class ChartPersistenceGuardTest {

    private static final List<Class<?>> RUN_RECORD_CLASSES = List.of(ChartRun.class, ChartRunState.class);
    private static final List<Class<?>> SECTOR_DATA_RECORDS = List.of(ChartRun.class, AtlasState.class);
    private static final Map<String, String> NEVER_SAVED = Map.of(
            "exiledsector.charts.run.ChartCampaignPlugin", "a transient campaign plugin",
            "exiledsector.charts.run.ChartRunScript", "added as a transient sector script",
            "exiledsector.charts.run.ChartContentListener", "registered as a transient listener",
            "exiledsector.charts.run.ChartTransverseJumpAbility", "swapped back to the vanilla ability before every save",
            "exiledsector.charts.run.diagnostics.ChartSoakScript", "added as a transient sector script",
            "exiledsector.charts.wormhole.GatewayUpgradeNotice", "added as a transient sector script",
            "exiledsector.charts.wormhole.LimboBlueprintCache$Watch", "added as a transient sector script");
    private static final SavedClassGuard GUARD = new SavedClassGuard(ChartSaveAliases.class, NEVER_SAVED);
    private static final Set<Class<?>> FORBIDDEN_TYPES = Set.of(StarSystemAPI.class, SectorEntityToken.class, CampaignFleetAPI.class,
            LocationAPI.class);

    @Test
    void theRunRecordStoresOnlyStringsNumbersAndItsStateNeverEngineObjects() {
        List<String> offending = new ArrayList<>();
        for (Class<?> recordClass : RUN_RECORD_CLASSES) {
            for (Field field : recordClass.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
                    continue;
                }
                Class<?> type = field.getType();
                boolean forbidden = FORBIDDEN_TYPES.stream().anyMatch(engineType -> engineType.isAssignableFrom(type) || type.isAssignableFrom(engineType));
                boolean allowed = type == String.class || type.isPrimitive() || type == ChartRunState.class
                        || recordClass.isEnum() && type == recordClass;
                if (forbidden || !allowed) {
                    offending.add(recordClass.getSimpleName() + "." + field.getName() + ": " + type.getName());
                }
            }
        }
        assertEquals(List.of(), offending);
    }

    @Test
    void everySavedClassOfTheModuleHasAStableAlias() {
        XStream xstream = configuredXStream();
        List<String> missing = GUARD.savedClasses(SavedClassGuard.withCoreRecords(SECTOR_DATA_RECORDS)).stream()
                .filter(savedClass -> !xstream.getMapper().serializedClass(savedClass).startsWith(SavedClassGuard.STABLE_ALIAS_PREFIX))
                .map(Class::getName).toList();
        assertEquals(List.of(), missing);
        ChartSaveAliases.ALIASES.keySet().forEach(alias -> assertTrue(alias.startsWith(SavedClassGuard.STABLE_ALIAS_PREFIX), alias));
    }

    @Test
    void everyClassTheChartsSaveStillLoadsUnderEveryNameAReleaseSavedItUnder() {
        assertEquals(List.of(), GUARD.problems(SavedClassGuard.withCoreRecords(SECTOR_DATA_RECORDS), configuredXStream()));
    }

    private static XStream configuredXStream() {
        StarChartsDomain domain = new StarChartsDomain();
        domain.itemTypes().forEach(ItemTypes::register);
        XStream xstream = TestSaves.plain();
        ItemSaveAliases.register(xstream);
        domain.configureXStream(xstream);
        return xstream;
    }

    @Test
    void theAtlasStateStoresOnlyJdkTypesSoItsAliasCoversEverythingItSaves() {
        List<String> offending = new ArrayList<>();
        for (Field field : AtlasState.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
                continue;
            }
            Class<?> type = field.getType();
            if (!type.isPrimitive() && !type.getName().startsWith("java.")) {
                offending.add(field.getName() + ": " + type.getName());
            }
        }
        assertEquals(List.of(), offending);
    }

    static Stream<Arguments> idOnlyIntel() {
        return Stream.of(
                arguments(ChartObjectiveIntel.class.getSimpleName(), ChartObjectiveIntel.class, List.of("runId: String")),
                arguments(ConvoyIntel.class.getSimpleName(), ConvoyIntel.class, List.of("runId: String", "convoyIndex: int")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("idOnlyIntel")
    void theIntelSavesOnlyItsIdsSoItNeverHoldsTheSystem(String name, Class<?> intelClass, List<String> expectedFields) {
        List<String> saved = new ArrayList<>();
        for (Class<?> declaring = intelClass; declaring.getName().startsWith("exiledsector."); declaring = declaring.getSuperclass()) {
            List<String> declared = new ArrayList<>();
            for (Field field : declaring.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && !Modifier.isTransient(field.getModifiers())) {
                    declared.add(field.getName() + ": " + field.getType().getSimpleName());
                }
            }
            saved.addAll(0, declared);
        }
        assertEquals(expectedFields, saved);
    }

    @Test
    void theContentListenerIsNeverSaved() {
        for (Field field : ChartContentListener.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                assertTrue(field.getType().isPrimitive(), field.getName());
            }
        }
    }

    @Test
    void theBreachSavesOnlyNumbersAndTextAndKeepsItsSpritesOutOfTheSave() {
        for (Field field : BreachSupplyBuff.class.getDeclaredFields()) {
            assertTrue(field.getType().isPrimitive() || field.getType() == String.class, field.getName() + ": " + field.getType().getName());
        }
        for (Field field : BreachTerrainPlugin.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
                continue;
            }
            Class<?> type = field.getType().isArray() ? field.getType().getComponentType() : field.getType();
            assertTrue(type.isPrimitive() || type == String.class, field.getName() + ": " + field.getType().getName());
        }
        for (Field field : BreachCorePlugin.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                assertTrue(Modifier.isTransient(field.getModifiers()), field.getName() + " would be written to the save");
            }
        }
    }

    @Test
    void theWormholePluginKeepsItsSpritesAndAnimationOutOfTheSave() {
        for (Field field : ChartWormholePlugin.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                assertTrue(Modifier.isTransient(field.getModifiers()), field.getName() + " would be written to the save");
            }
        }
    }
}
