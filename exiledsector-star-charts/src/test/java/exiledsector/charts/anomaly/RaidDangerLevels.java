package exiledsector.charts.anomaly;

import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD.RaidDangerLevel;
import exiledsector.testkit.TestGame;

public final class RaidDangerLevels {

    private RaidDangerLevels() {
    }

    public static void load() {
        try (TestGame game = TestGame.open()) {
            game.settings();
            RaidDangerLevel.values();
        }
    }
}
