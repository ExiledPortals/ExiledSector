package exiledsector.items.subroutine;

import exiledsector.TestCsv;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

public class SocketTreeFixture implements BeforeEachCallback, AfterEachCallback {

    private TestGame game;

    @Override
    public void beforeEach(ExtensionContext context) throws Exception {
        game = TestGame.openInCampaign();
        TestTrees.standardRadii();
    }

    @Override
    public void afterEach(ExtensionContext context) {
        game.close();
    }

    public void loadUniqueRadii(JSONArray rows) {
        TestCsv.serve(game.settings(), UniqueSubroutineRadii.ID_COLUMN, SubroutineDefinitions.dataPath(), rows);
        UniqueSubroutineRadii.load();
    }
}
