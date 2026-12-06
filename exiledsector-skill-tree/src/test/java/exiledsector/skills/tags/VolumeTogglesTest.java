package exiledsector.skills.tags;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import static exiledsector.skills.tags.VolumeToggles.AUTO;
import static exiledsector.skills.tags.VolumeToggles.OFF;
import static exiledsector.skills.tags.VolumeToggles.ON;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VolumeTogglesTest {

    private static final BiFunction<String, Boolean, Set<String>> LOST_SECTOR = VolumeToggles::disabledVolumes;
    private static final BiFunction<String, Boolean, Set<String>> RANDOM_ASSORTMENT = VolumeToggles::disabledRandomAssortmentVolumes;
    private static final BiFunction<String, Boolean, Set<String>> NIGHTCROSS = VolumeToggles::disabledNightcrossVolumes;
    private static final BiFunction<String, Boolean, Set<String>> TANIA = VolumeToggles::disabledTaniaVolumes;
    private static final BiFunction<String, Boolean, Set<String>> IX_BATTLEGROUP =
            (setting, installed) -> VolumeToggles.disabledRequiredModVolumes(VolumeToggles.IX_BATTLEGROUP_VOLUMES, setting, installed);
    private static final BiFunction<String, Boolean, Set<String>> SECRETS_OF_THE_FRONTIER =
            (setting, installed) -> VolumeToggles.disabledRequiredModVolumes(VolumeToggles.SECRETS_OF_THE_FRONTIER_VOLUMES, setting, installed);

    private static Arguments row(String toggleName, BiFunction<String, Boolean, Set<String>> disabled, String setting, boolean installed,
                                 Set<String> expected) {
        return Arguments.of(toggleName + ", setting " + setting + ", " + (installed ? "installed" : "not installed"), disabled, setting, installed,
                expected);
    }

    static Stream<Arguments> toggleCases() {
        Set<String> lostSector = VolumeToggles.LOST_SECTOR_VOLUMES;
        Set<String> randomAssortment = VolumeToggles.RANDOM_ASSORTMENT_VOLUMES;
        Set<String> nightcross = VolumeToggles.NIGHTCROSS_VOLUMES;
        Set<String> tania = VolumeToggles.TANIA_VOLUMES;
        Set<String> ixBattlegroup = VolumeToggles.IX_BATTLEGROUP_VOLUMES;
        Set<String> secretsOfTheFrontier = VolumeToggles.SECRETS_OF_THE_FRONTIER_VOLUMES;
        return Stream.of(
                row("Lost Sector", LOST_SECTOR, AUTO, true, Set.of()),
                row("Lost Sector", LOST_SECTOR, AUTO, false, lostSector),
                row("Lost Sector", LOST_SECTOR, ON, false, Set.of()),
                row("Lost Sector", LOST_SECTOR, OFF, true, lostSector),
                row("Lost Sector", LOST_SECTOR, null, false, lostSector),
                row("Lost Sector", LOST_SECTOR, "something else", true, Set.of()),
                row("Random Assortment", RANDOM_ASSORTMENT, AUTO, true, Set.of()),
                row("Random Assortment", RANDOM_ASSORTMENT, AUTO, false, randomAssortment),
                row("Random Assortment", RANDOM_ASSORTMENT, ON, false, randomAssortment),
                row("Random Assortment", RANDOM_ASSORTMENT, ON, true, Set.of()),
                row("Random Assortment", RANDOM_ASSORTMENT, OFF, true, randomAssortment),
                row("Random Assortment", RANDOM_ASSORTMENT, null, false, randomAssortment),
                row("Nightcross", NIGHTCROSS, AUTO, true, Set.of()),
                row("Nightcross", NIGHTCROSS, AUTO, false, nightcross),
                row("Nightcross", NIGHTCROSS, ON, false, Set.of()),
                row("Nightcross", NIGHTCROSS, OFF, true, nightcross),
                row("Nightcross", NIGHTCROSS, null, false, nightcross),
                row("Tania", TANIA, AUTO, true, Set.of()),
                row("Tania", TANIA, AUTO, false, tania),
                row("Tania", TANIA, ON, false, tania),
                row("Tania", TANIA, OFF, true, tania),
                row("Tania", TANIA, null, true, Set.of()),
                row("IX Battlegroup", IX_BATTLEGROUP, AUTO, true, Set.of()),
                row("IX Battlegroup", IX_BATTLEGROUP, AUTO, false, ixBattlegroup),
                row("IX Battlegroup", IX_BATTLEGROUP, ON, false, ixBattlegroup),
                row("IX Battlegroup", IX_BATTLEGROUP, OFF, true, ixBattlegroup),
                row("Secrets of the Frontier", SECRETS_OF_THE_FRONTIER, AUTO, true, Set.of()),
                row("Secrets of the Frontier", SECRETS_OF_THE_FRONTIER, AUTO, false, secretsOfTheFrontier),
                row("Secrets of the Frontier", SECRETS_OF_THE_FRONTIER, OFF, true, secretsOfTheFrontier));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("toggleCases")
    void volumesFollowTheSettingAndWhetherTheModIsInstalled(String caseName, BiFunction<String, Boolean, Set<String>> disabled, String setting,
                                                           boolean installed, Set<String> expected) {
        assertEquals(expected, disabled.apply(setting, installed));
    }

    @Test
    void everyToggledVolumeIsARealVolume() {
        for (Set<String> toggleGroup : VolumeToggles.TOGGLED_VOLUMES) {
            for (String volume : toggleGroup) {
                assertTrue(SkillTags.isVolume(volume), volume);
            }
        }
    }
}
