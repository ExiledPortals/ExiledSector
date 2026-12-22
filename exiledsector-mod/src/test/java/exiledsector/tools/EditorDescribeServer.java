package exiledsector.tools;

import com.fs.starfarer.api.Global;
import exiledsector.i18n.HeadlessGameText;
import exiledsector.i18n.I18n;
import exiledsector.i18n.RealCatalogue;
import exiledsector.ExiledSector;
import exiledsector.charts.StarChartsDomain;
import exiledsector.items.unlocked.UnlockedItemsDomain;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.npc.build.RealSkillData;

import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class EditorDescribeServer {

    static final String MODLIST_OPTION = "--modlist";

    private EditorDescribeServer() {
    }

    public static void main(String[] args) throws Exception {
        PrintStream protocolOut = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        System.setOut(System.err);
        ExiledSector.install(List.of(new SkillTreeDomain(), new StarChartsDomain(), new UnlockedItemsDomain()));
        try (HeadlessGameText ignored = HeadlessGameText.install(() -> true)) {
            I18n.install(RealCatalogue.english(), RealCatalogue.english());
            RealSkillData.load();
            if (args.length > 0 && Files.isRegularFile(Path.of(args[0], "data/hullmods/hull_mods.csv"))) {
                VanillaHullModCsv.read(Path.of(args[0])).stubSpecs(Global.getSettings());
            }
            int modListOption = List.of(args).indexOf(MODLIST_OPTION);
            EditorDescriber describer = modListOption >= 0 && modListOption + 1 < args.length
                    ? new EditorDescriber(EditorSampleFleets.forModList(Path.of(args[modListOption + 1])))
                    : new EditorDescriber();
            BufferedReader requests = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            protocolOut.println("{\"ready\":true}");
            for (String requestLine = requests.readLine(); requestLine != null; requestLine = requests.readLine()) {
                protocolOut.println(describer.respond(requestLine));
            }
        }
    }
}
