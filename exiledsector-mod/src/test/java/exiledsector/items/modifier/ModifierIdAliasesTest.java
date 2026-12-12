package exiledsector.items.modifier;

import exiledsector.ExiledSector;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.items.ItemCodec;
import exiledsector.items.ItemFixtures;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModifierIdAliasesTest {

    private static final Path ALIASES = Path.of("data/config/exiledSector/modifier_id_aliases.csv");
    private static final Path MODIFIERS = Path.of("data/config/exiledSector/item_modifiers.csv");

    @Test
    void anAliasedIdResolvesToItsCurrentId() throws Exception {
        TestCsv.load("alias", ExiledSector.configPath(ModifierIdAliases.DATA_FILE),
                new JSONArray().put(new JSONObject().put("alias", "OLD_MOUNT_MODIFIER").put("id", "NEW_MOUNT_MODIFIER")), ModifierIdAliases::load);

        assertEquals("NEW_MOUNT_MODIFIER", ModifierIdAliases.currentId("OLD_MOUNT_MODIFIER"));
        assertEquals("NEW_MOUNT_MODIFIER", ModifierIdAliases.currentId("NEW_MOUNT_MODIFIER"));
    }

    @Test
    void aSavedGroundedPrefixKeepsItsRollAsALessEmpDamageTakenMultiplier() throws Exception {
        String aliasesPath = ExiledSector.configPath(ModifierIdAliases.DATA_FILE);
        TestCsv.load("alias", aliasesPath, ProjectFiles.csvRows(aliasesPath), ModifierIdAliases::load);
        ItemFixtures.registerShippedItems();
        String saved = ItemCodec.modifiers(List.of(new RolledModifier("EMP_DAMAGE_TAKEN_PERCENT_REACTOR", ModifierSlot.PREFIX,
                List.of(new RolledLine("EMP_DAMAGE_TAKEN_PERCENT", -12f)))));

        List<RolledModifier> loaded = ItemCodec.decodeModifiers(saved, "reactor_regulator");

        assertEquals(List.of(new RolledModifier("EMP_DAMAGE_TAKEN_MULT_REACTOR", ModifierSlot.PREFIX,
                List.of(new RolledLine("EMP_DAMAGE_TAKEN_MULT", -12f)))), loaded);
    }

    @Test
    void aModifierWhoseLineStillMatchesItsEffectIsLeftAlone() {
        RolledModifier rolled = new RolledModifier("ARMOR_PERCENT_TEST", ModifierSlot.PREFIX, List.of(new RolledLine("ARMOR_PERCENT", 10f)));

        assertEquals(rolled, rolled.withCurrentLineEffect(null));
        assertEquals(List.of(rolled), RolledModifier.withCurrentLineEffects(List.of(rolled)));
    }
}
