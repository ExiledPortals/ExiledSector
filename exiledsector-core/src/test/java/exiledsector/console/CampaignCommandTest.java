package exiledsector.console;

import org.junit.jupiter.api.Test;
import org.lazywizard.console.BaseCommand.CommandResult;
import org.lazywizard.console.Console;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CampaignCommandTest {

    private static final class UsageCommand extends CampaignCommand {

        private final String usageText;

        UsageCommand(String usageText) {
            this.usageText = usageText;
        }

        @Override
        protected String usage() {
            return usageText;
        }

        @Override
        protected CommandResult runInCampaign(String args) {
            return CommandResult.SUCCESS;
        }
    }

    @Test
    void badSyntaxShowsTheProblemAndThenTheUsage() {
        UsageCommand command = new UsageCommand("ExampleCommand <count>.");
        try (MockedStatic<Console> console = Mockito.mockStatic(Console.class)) {
            assertEquals(CommandResult.BAD_SYNTAX, command.badSyntax("Give a count."));
            assertEquals(CommandResult.BAD_SYNTAX, command.badSyntax());
            assertEquals(CommandResult.BAD_SYNTAX, command.badSyntax(List.of("seven", "ships")));

            console.verify(() -> Console.showMessage("Give a count.\nUsage: ExampleCommand <count>."));
            console.verify(() -> Console.showMessage("Usage: ExampleCommand <count>."));
            console.verify(() -> Console.showMessage("Can't use \"seven ships\".\nUsage: ExampleCommand <count>."));
        }
    }

    @Test
    void aCommandWithoutUsageShowsOnlyTheProblem() {
        UsageCommand command = new UsageCommand(null);
        try (MockedStatic<Console> console = Mockito.mockStatic(Console.class)) {
            assertEquals(CommandResult.BAD_SYNTAX, command.badSyntax("Give a count."));

            console.verify(() -> Console.showMessage("Give a count."));
        }
    }
}
