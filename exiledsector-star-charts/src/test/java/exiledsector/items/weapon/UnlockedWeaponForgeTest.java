package exiledsector.items.weapon;

import exiledsector.ProjectFiles;
import exiledsector.charts.anomaly.forge.ForgePrograms;
import exiledsector.items.ItemData;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.ForgeChoice;
import exiledsector.items.crafting.ForgeOperation;
import exiledsector.items.crafting.ForgeResult;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.json.CDL;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Random;

import static exiledsector.items.weapon.UnlockedWeaponPools.BASE_WEAPON;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedWeaponForgeTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void installWeapons() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon(BASE_WEAPON).build());
        UnlockedWeaponPools.install();
        String programsCsv = Files.readString(ProjectFiles.projectRoot().resolve(ForgePrograms.PATH), StandardCharsets.UTF_8).replace("\r\n", "\n");
        assertTrue(ForgePrograms.register(CDL.toJSONArray(programsCsv)).isEmpty());
    }

    private static UnlockedWeapon storedWeapon(String weaponUid) {
        UnlockedWeapon weapon = (UnlockedWeapon) ItemStore.get().add(new ItemData(UnlockedWeaponDefinitions.COMMON_ID, 1L));
        weapon.bind(BASE_WEAPON, weaponUid);
        weapon.replaceExplicits(List.of(UnlockedWeaponPools.prefix(0)));
        return weapon;
    }

    @Test
    void excisePerfectAndTwiceCorruptionTakeWeaponsAndTheOthersDoNot() {
        UnlockedWeapon weapon = storedWeapon("aaa");

        for (ForgeOperation operation : ForgeOperation.values()) {
            boolean takesWeapons = operation == ForgeOperation.EXCISE || operation == ForgeOperation.PERFECT || operation == ForgeOperation.TWICE_CORRUPT;
            assertEquals(takesWeapons, ForgePrograms.of(operation).takes(weapon), operation.id());
        }
    }

    @Test
    void theForgeCorruptsACorruptedWeaponASecondTime() {
        UnlockedWeapon weapon = storedWeapon("aaa");
        weapon.corrupt(CorruptionOutcome.NOTHING);

        ForgeResult result = ForgeOperation.TWICE_CORRUPT.forge(weapon, ForgeChoice.WHOLE_ITEM, null, new Random(3L));

        assertNotNull(result);
        assertTrue(CorruptionOutcome.TWICE_CORRUPTION_OUTCOMES.contains(result.twiceCorruption()));
        assertEquals(result.destroyed(), ItemStore.get().find(weapon.id()) == null);
    }

    @Test
    void theForgeRefusesAMountedWeapon() {
        UnlockedWeapon weapon = storedWeapon("aaa");
        weapon.corrupt(CorruptionOutcome.NOTHING);
        weapon.mountOn("ship");

        assertFalse(ForgeOperation.TWICE_CORRUPT.verdict(weapon, null).allowed());
    }
}
