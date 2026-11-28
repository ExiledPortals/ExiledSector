package exiledsector.console;

import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import org.lazywizard.console.BaseCommand;
import org.lazywizard.console.CommonStrings;
import org.lazywizard.console.Console;

import java.util.ArrayList;
import java.util.List;

public abstract class CampaignCommand implements BaseCommand {

    @Override
    public final CommandResult runCommand(String args, CommandContext context) {
        if (!context.isInCampaign()) {
            Console.showMessage(CommonStrings.ERROR_CAMPAIGN_ONLY);
            return CommandResult.WRONG_CONTEXT;
        }
        return runInCampaign(args == null ? "" : args.trim());
    }

    protected abstract CommandResult runInCampaign(String args);

    protected String usage() {
        return null;
    }

    protected final CommandResult badSyntax() {
        return badSyntax((String) null);
    }

    protected final CommandResult badSyntax(List<String> unusedArguments) {
        return badSyntax(I18n.forGameText(() -> Translation.msg("console.cantUse").arg("arguments", String.join(" ", unusedArguments)).text()));
    }

    protected final CommandResult badSyntax(String problem) {
        List<String> lines = new ArrayList<>();
        if (problem != null) {
            lines.add(problem);
        }
        String usage = usage();
        if (usage != null) {
            lines.add(I18n.forGameText(() -> Translation.msg("console.usage").arg("usage", usage).text()));
        }
        Console.showMessage(String.join("\n", lines));
        return CommandResult.BAD_SYNTAX;
    }

    protected static String counted(int count, String singular, String plural) {
        return count + " " + (count == 1 ? singular : plural);
    }
}
