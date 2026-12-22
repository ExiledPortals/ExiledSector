package exiledsector.tools;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EditorDescribeServerTest {

    @Test
    void theHelperTakesItsGameDataAndModsFoldersFromItsArguments() {
        String[] moddedArgs = {EditorDescribeServer.GAME_DATA_OPTION, "D:/Games/Starsector/starsector-core/data", EditorDescribeServer.MODS_OPTION,
                "D:/Games/Starsector/mods"};
        String[] vanillaArgs = {EditorDescribeServer.GAME_DATA_OPTION, "/opt/starsector/data"};

        assertEquals(Path.of("D:/Games/Starsector/starsector-core/data"), EditorDescribeServer.optionPath(moddedArgs, EditorDescribeServer.GAME_DATA_OPTION));
        assertEquals(Path.of("D:/Games/Starsector/mods"), EditorDescribeServer.optionPath(moddedArgs, EditorDescribeServer.MODS_OPTION));
        assertEquals(Path.of("/opt/starsector/data"), EditorDescribeServer.optionPath(vanillaArgs, EditorDescribeServer.GAME_DATA_OPTION));
        assertNull(EditorDescribeServer.optionPath(vanillaArgs, EditorDescribeServer.MODS_OPTION));
        assertNull(EditorDescribeServer.optionPath(new String[]{EditorDescribeServer.MODS_OPTION}, EditorDescribeServer.MODS_OPTION));
    }
}
