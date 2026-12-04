package exiledsector.console;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.subroutine.SubroutineKind;
import org.lazywizard.console.Console;

import java.util.List;
import java.util.Random;

public class GrantModspecCacheCommand extends RandomPlayerFleetCommand {

    public GrantModspecCacheCommand() {
    }

    GrantModspecCacheCommand(Random random) {
        super(random);
    }

    @Override
    protected CommandResult runForFleet(String args, CampaignFleetAPI playerFleet) {
        if (!args.isEmpty()) {
            Console.showMessage("This command takes no arguments.");
            return CommandResult.BAD_SYNTAX;
        }
        List<ItemDefinition> definitions = SubroutineKind.MODSPEC_CACHE.definitions();
        if (definitions.isEmpty()) {
            Console.showMessage("No modspec caches are defined.");
            return CommandResult.ERROR;
        }
        for (ItemDefinition definition : definitions) {
            playerFleet.getCargo().addSpecial(ItemData.rolled(definition, random.nextLong()).toSpecialItem(), 1f);
        }
        Console.showMessage("Added " + counted(definitions.size(), "modspec cache", "modspec caches") + " to your cargo.");
        return CommandResult.SUCCESS;
    }
}
