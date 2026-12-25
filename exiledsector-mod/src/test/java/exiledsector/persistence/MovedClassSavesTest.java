package exiledsector.persistence;

import com.thoughtworks.xstream.XStream;
import exiledsector.ModTestSaves;
import exiledsector.skills.shiptree.ShipSkillData;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovedClassSavesTest {

    @Test
    void shipRecordsSavedUnderTheirOldPackageLoadAndAreSavedAgainUnderTheirStableName() {
        XStream plugin = ModTestSaves.withPlugin();
        String stableXml = plugin.toXML(Map.of("fixture_ship", new ShipSkillData()));
        String oldXml = stableXml.replace("exiledSector.ShipSkillData", "exiledsector.skills.ShipSkillData");

        Map<?, ?> loaded = (Map<?, ?>) plugin.fromXML(oldXml);
        String resaved = plugin.toXML(loaded);

        assertTrue(oldXml.contains("exiledsector.skills.ShipSkillData"), oldXml);
        assertEquals(ShipSkillData.class, loaded.get("fixture_ship").getClass());
        assertTrue(resaved.contains("exiledSector.ShipSkillData"), resaved);
        assertFalse(resaved.contains("exiledsector.skills"), resaved);
    }

    @Test
    void thePluginRegistersEveryMovedClassUnderItsOldName() {
        XStream plugin = ModTestSaves.withPlugin();

        MovedClassAliases.OLD_CLASS_NAMES.forEach((oldName, movedClass) -> assertEquals(movedClass, plugin.getMapper().realClass(oldName), oldName));
    }
}
