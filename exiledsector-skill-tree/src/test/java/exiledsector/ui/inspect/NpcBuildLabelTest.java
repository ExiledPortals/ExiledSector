package exiledsector.ui.inspect;

import exiledsector.TestCsv;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.tags.ThemeTags;
import org.json.JSONArray;
import org.json.JSONException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcBuildLabelTest {

    @Test
    void aChoiceNodeCountsTheThemesOfItsChosenOption() throws JSONException {
        TestCsv.load("tag", ThemeTags.PATH, new JSONArray("[{\"tag\": \"shield\", \"parent\": \"\", \"scopes\": \"ship\"}]"), ThemeTags::load);
        SkillType shieldOption = registered(type("shield_option", SkillTier.SMALL).tags(List.of("shield")).build());
        SkillType choiceType = registered(type("choice_type", SkillTier.SMALL).choiceOptionIds(List.of(shieldOption.getId())).build());
        SkillNode choiceNode = TestTrees.node("choice", choiceType);
        ShipSkillData data = new ShipSkillData();

        ShipTrees.selectOption(data, choiceNode, shieldOption, 3);

        assertEquals(Map.of("shield", 1), NpcBuildLabel.themeCounts(data));
    }
}
