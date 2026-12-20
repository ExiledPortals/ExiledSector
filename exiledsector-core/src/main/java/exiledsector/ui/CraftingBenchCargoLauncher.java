package exiledsector.ui;

import com.fs.starfarer.api.campaign.CampaignUIAPI;
import exiledsector.items.Item;
import exiledsector.ui.socket.BenchMode;
import exiledsector.ui.socket.BenchModeSupport;

import java.util.function.Consumer;

public final class CraftingBenchCargoLauncher {

    private CraftingBenchCargoLauncher() {
    }

    public static boolean open(CampaignUIAPI campaignUI) {
        return CampaignOverlay.open(campaignUI, CraftingBenchScreen::new, null);
    }

    public static boolean openWith(CampaignUIAPI campaignUI, Item loadedItem) {
        return CampaignOverlay.open(campaignUI, host -> new CraftingBenchScreen(host, null, null, null, loadedItem), null);
    }

    public static boolean openMode(CampaignUIAPI campaignUI, BenchMode benchMode, BenchModeSupport.OpenTarget openTarget, Consumer<String> opened,
                                   Runnable afterClose) {
        return CampaignOverlay.open(campaignUI, host -> new CraftingBenchScreen(host, benchMode, openTarget, opened), afterClose);
    }
}
