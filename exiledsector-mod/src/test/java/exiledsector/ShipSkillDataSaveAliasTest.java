package exiledsector;

import exiledsector.skills.ShipSkillData;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipSkillDataSaveAliasTest {

    private static Map<String, ShipSkillData> records() {
        ShipSkillData data = new ShipSkillData();
        data.incrementLevel();
        data.addFreeAllocation();
        Map<String, ShipSkillData> records = new HashMap<>();
        records.put("ship-a", data);
        return records;
    }

    @Test
    void shipRecordsAreSavedUnderAStableAliasInsteadOfTheirClassName() {
        String xml = ModTestSaves.withPlugin().toXML(records());

        assertTrue(xml.contains(ExiledSectorModPlugin.SHIP_SKILL_DATA_ALIAS), xml);
        assertFalse(xml.contains(ShipSkillData.class.getName()), xml);
    }

    @Test
    void renamedFieldsKeepTheirSavedNames() {
        ShipSkillData data = new ShipSkillData();
        data.grantUnlockedSection("bridge");

        String xml = ModTestSaves.withPlugin().toXML(data);
        ShipSkillData loaded = (ShipSkillData) ModTestSaves.withPlugin().fromXML(xml);

        assertTrue(xml.contains("<unlockedSocketTypes>"), xml);
        assertTrue(loaded.isSectionUnlocked("bridge"));
    }

    @Test
    void savesWrittenBeforeTheAliasStillLoad() {
        String olderXml = TestSaves.plain().toXML(records());

        @SuppressWarnings("unchecked") // the XML above was written from a Map<String, ShipSkillData>
        Map<String, ShipSkillData> loaded = (Map<String, ShipSkillData>) ModTestSaves.withPlugin().fromXML(olderXml);

        assertTrue(olderXml.contains(ShipSkillData.class.getName()), olderXml);
        assertEquals(1, loaded.get("ship-a").getLevel());
        assertEquals(1, loaded.get("ship-a").getBankedFreeAllocations());
    }
}
