package exiledsector.items.hull;

import com.thoughtworks.xstream.XStream;
import exiledsector.ExiledSector;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.TestSaves;
import exiledsector.items.Item;
import exiledsector.items.ItemFixtures;
import exiledsector.items.modifier.ModifierIdAliases;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.skills.skilleffect.EffectAliases;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExtendedWarrantyContractTest {

    private static final String WARRANTY_SCALING_MODIFIER = "SOCKETED_HULL_ITEM_EFFECT_PERCENT_EXTENDED_WARRANTY";
    private static final String WARRANTY_SCALING_EFFECT = "SOCKETED_HULL_ITEM_EFFECT_PERCENT";
    private static final String WARRANTY_SUPPLIES_MODIFIER = "SUPPLIES_PER_MONTH_MULT_EXTENDED_WARRANTY";

    private static final String SAVED_WARRANTY = """
            <exiledSector.HullItem>
              <id>socketable_1</id>
              <definitionId>unique_extended_warranty_contract</definitionId>
              <seed>7</seed>
              <explicitModifiers>
            %s
                <exiledSector.RolledModifier>
                  <modifierId>SUPPLIES_PER_MONTH_MULT_EXTENDED_WARRANTY</modifierId>
                  <slot>UNIQUE</slot>
                  <lines>
                    <exiledSector.RolledEffect>
                      <effectName>SUPPLIES_PER_MONTH_MULT</effectName>
                      <magnitude>12.0</magnitude>
                    </exiledSector.RolledEffect>
                  </lines>
                  <locked>false</locked>
                </exiledSector.RolledModifier>
              </explicitModifiers>
              <mirrored>false</mirrored>
              <targetSectionId>reactor</targetSectionId>
            </exiledSector.HullItem>""";

    private static final String TARGETING_MODIFIER = """
                <exiledSector.RolledModifier>
                  <modifierId>TARGETED_HULL_ITEM_EFFECT_PERCENT_EXTENDED_WARRANTY</modifierId>
                  <slot>UNIQUE</slot>
                  <lines>
                    <exiledSector.RolledEffect>
                      <effectName>TARGETED_HULL_ITEM_EFFECT_PERCENT</effectName>
                      <magnitude>100.0</magnitude>
                    </exiledSector.RolledEffect>
                  </lines>
                  <locked>false</locked>
                </exiledSector.RolledModifier>""";

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.load("alias", EffectAliases.dataPath(), ProjectFiles.csvRows(EffectAliases.dataPath()), EffectAliases::load);
        String modifierIdAliasesPath = ExiledSector.configPath("modifier_id_aliases.csv");
        TestCsv.load("alias", modifierIdAliasesPath, ProjectFiles.csvRows(modifierIdAliasesPath), ModifierIdAliases::load);
        ItemFixtures.registerShippedItems();
    }

    private static XStream gameSaves() {
        XStream xstream = TestSaves.withItemAliases();
        xstream.ignoreUnknownElements();
        return xstream;
    }

    private static Item load(String xml) {
        return (Item) gameSaves().fromXML(xml);
    }

    private static Item reloaded(Item item) {
        return load(gameSaves().toXML(item));
    }

    private static float scalingRoll(Item warranty) {
        List<RolledModifier> scalingModifiers = warranty.explicits().stream()
                .filter(modifier -> modifier.modifierId().equals(WARRANTY_SCALING_MODIFIER)).toList();
        assertEquals(1, scalingModifiers.size(), warranty.explicits().toString());
        List<RolledLine> lines = scalingModifiers.get(0).lines();
        assertEquals(1, lines.size());
        assertEquals(WARRANTY_SCALING_EFFECT, lines.get(0).effectName());
        return lines.get(0).magnitude();
    }

    private static void assertNoTargetingLeft(Item warranty) {
        assertTrue(warranty.explicits().stream().noneMatch(modifier -> modifier.modifierId().startsWith("TARGETED_")), warranty.explicits().toString());
        assertTrue(RolledModifier.lines(warranty.explicits()).stream().noneMatch(line -> line.effectName().startsWith("TARGETED_")));
    }

    @Test
    void aWarrantySavedWithItsTargetingLineDropsItAndRollsTheHullItemLineFromItsSeed() {
        Item warranty = load(SAVED_WARRANTY.formatted(TARGETING_MODIFIER));

        float roll = scalingRoll(warranty);
        assertTrue(roll >= 1f && roll <= 100f, "rolled " + roll);
        assertEquals(scalingRoll(load(SAVED_WARRANTY.formatted(""))), roll);
        assertNoTargetingLeft(warranty);
        assertEquals(List.of(WARRANTY_SUPPLIES_MODIFIER, WARRANTY_SCALING_MODIFIER), warranty.explicits().stream().map(RolledModifier::modifierId).toList());
        assertEquals(12f, RolledModifier.lines(warranty.explicits()).get(0).magnitude());

        Item once = reloaded(warranty);
        Item twice = reloaded(once);
        assertEquals(roll, scalingRoll(once));
        assertEquals(roll, scalingRoll(twice));
        assertEquals(warranty.explicits(), twice.explicits());
        assertNoTargetingLeft(twice);
    }

    @Test
    void aWarrantySavedWithoutAnyScalingLineRollsOneOnLoadAndKeepsItAcrossReloads() {
        Item warranty = load(SAVED_WARRANTY.formatted(""));

        float roll = scalingRoll(warranty);
        assertTrue(roll >= 1f && roll <= 100f, "rolled " + roll);

        assertEquals(roll, scalingRoll(reloaded(warranty)));
        assertEquals(roll, scalingRoll(reloaded(reloaded(warranty))));
        assertEquals(roll, scalingRoll(load(SAVED_WARRANTY.formatted(""))));
    }
}
