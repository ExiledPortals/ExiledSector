package exiledsector.tools;

import com.fs.starfarer.api.Global;
import exiledsector.i18n.HeadlessGameText;
import exiledsector.i18n.I18n;
import exiledsector.i18n.RealCatalogue;
import exiledsector.ExiledSector;
import exiledsector.charts.StarChartsDomain;
import exiledsector.items.lpc.UnlockedLpcs;
import exiledsector.items.unlocked.UnlockedItemsDomain;
import exiledsector.items.weapon.UnlockedWeapons;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.npc.modpool.GameContent;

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

    static final String GAME_DATA_OPTION = "--game-data";
    static final String MODS_OPTION = "--mods";

    private EditorDescribeServer() {
    }

    public static void main(String[] args) throws Exception {
        PrintStream protocolOut = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        System.setOut(System.err);
        ExiledSector.install(List.of(new SkillTreeDomain(), new StarChartsDomain(), new UnlockedItemsDomain()));
        UnlockedWeapons.EFFECTS.register();
        UnlockedLpcs.EFFECTS.register();
        try (HeadlessGameText ignored = HeadlessGameText.install(() -> true)) {
            I18n.install(RealCatalogue.english(), RealCatalogue.english());
            RealSkillData.load();
            Path gameDataFolder = optionPath(args, GAME_DATA_OPTION);
            if (gameDataFolder != null) {
                GameContent.useVanillaDataFolder(gameDataFolder);
            }
            if (Files.isRegularFile(VanillaHullModCsv.csvFile(GameContent.vanillaDataFolder()))) {
                VanillaHullModCsv.read(GameContent.vanillaDataFolder()).stubSpecs(Global.getSettings());
            }
            Path modsFolder = optionPath(args, MODS_OPTION);
            EditorDescriber describer = modsFolder == null ? new EditorDescriber() : new EditorDescriber(EditorSampleFleets.modded(modsFolder));
            BufferedReader requests = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            protocolOut.println("{\"ready\":true}");
            for (String requestLine = requests.readLine(); requestLine != null; requestLine = requests.readLine()) {
                protocolOut.println(describer.respond(requestLine));
            }
        }
    }

    static Path optionPath(String[] args, String option) {
        int optionIndex = List.of(args).indexOf(option);
        return optionIndex >= 0 && optionIndex + 1 < args.length ? Path.of(args[optionIndex + 1]) : null;
    }
}
