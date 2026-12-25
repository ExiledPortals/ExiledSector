package exiledsector.items.unlocked;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class UnlockedItemIndexTest {

    private static final String WEAPONS = UnlockedItemIndex.UNTAGGED_FAMILY;
    private static final String OTHER_FAMILY = "l";

    public static final class MemoryStorage implements UnlockedItemIndex.Storage {

        final Map<String, String> filesByName = new LinkedHashMap<>();

        @Override
        public boolean exists(String fileName) {
            return filesByName.containsKey(fileName);
        }

        @Override
        public String read(String fileName) {
            return filesByName.get(fileName);
        }

        @Override
        public void write(String fileName, String text) {
            filesByName.put(fileName, text);
        }
    }

    private static UnlockedItemIndex.Entry weapon(String uid, String baseId) {
        return new UnlockedItemIndex.Entry(WEAPONS, uid, baseId);
    }

    @Test
    void appendedEntriesAreReadBackByTheNextSession() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        UnlockedItemIndex firstSession = new UnlockedItemIndex(storage, UnlockedItemIndex.FILE_CHARACTER_LIMIT);
        firstSession.append(WEAPONS, "aaa", "lightmortar");
        firstSession.append(WEAPONS, "bbb", "heavymauler");

        UnlockedItemIndex nextSession = new UnlockedItemIndex(storage, UnlockedItemIndex.FILE_CHARACTER_LIMIT);

        assertEquals(List.of(weapon("aaa", "lightmortar"), weapon("bbb", "heavymauler")), nextSession.entries(WEAPONS));
    }

    @Test
    void aUidIsWrittenOnlyOnce() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        UnlockedItemIndex index = new UnlockedItemIndex(storage, UnlockedItemIndex.FILE_CHARACTER_LIMIT);
        index.append(WEAPONS, "aaa", "lightmortar");
        index.append(WEAPONS, "aaa", "heavymauler");

        assertEquals("aaa\tlightmortar\n", storage.filesByName.get(UnlockedItemIndex.FIRST_FILE_NAME));
    }

    @Test
    void aFullFileRollsOverIntoTheNextOneAndBothAreRead() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        UnlockedItemIndex index = new UnlockedItemIndex(storage, 20);
        index.append(WEAPONS, "aaa", "lightmortar");
        index.append(WEAPONS, "bbb", "heavymauler");
        index.append(WEAPONS, "ccc", "hellbore");

        assertEquals("aaa\tlightmortar\n", storage.filesByName.get(UnlockedItemIndex.fileName(1)));
        assertEquals("bbb\theavymauler\n", storage.filesByName.get(UnlockedItemIndex.fileName(2)));
        assertEquals("ccc\thellbore\n", storage.filesByName.get(UnlockedItemIndex.fileName(3)));
        assertEquals(3, new UnlockedItemIndex(storage, 20).entries(WEAPONS).size());
    }

    @Test
    void appendingAfterAReloadContinuesInTheLastFile() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        new UnlockedItemIndex(storage, 30).append(WEAPONS, "aaa", "lightmortar");
        new UnlockedItemIndex(storage, 1000).append(WEAPONS, "bbb", "heavymauler");

        assertEquals("aaa\tlightmortar\nbbb\theavymauler\n", storage.filesByName.get(UnlockedItemIndex.FIRST_FILE_NAME));
        assertFalse(storage.exists(UnlockedItemIndex.fileName(2)));
    }

    @Test
    void aFileThatCannotBeReadIsNeverRewrittenByTheNextEntry() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        storage.write(UnlockedItemIndex.FIRST_FILE_NAME, "aaa\tlightmortar\n");
        UnlockedItemIndex.Storage firstFileLocked = new UnlockedItemIndex.Storage() {
            @Override
            public boolean exists(String fileName) {
                return storage.exists(fileName);
            }

            @Override
            public String read(String fileName) throws IOException {
                if (UnlockedItemIndex.FIRST_FILE_NAME.equals(fileName)) {
                    throw new IOException("locked");
                }
                return storage.read(fileName);
            }

            @Override
            public void write(String fileName, String text) {
                storage.write(fileName, text);
            }
        };

        new UnlockedItemIndex(firstFileLocked, 1000).append(WEAPONS, "bbb", "heavymauler");

        assertEquals("aaa\tlightmortar\n", storage.filesByName.get(UnlockedItemIndex.FIRST_FILE_NAME));
        assertEquals("bbb\theavymauler\n", storage.filesByName.get(UnlockedItemIndex.fileName(2)));
    }

    @Test
    void malformedLinesAreSkipped() {
        List<UnlockedItemIndex.Entry> entries = UnlockedItemIndex.parse("aaa\tlightmortar\r\nbroken\n\n\tmissing\nbbb\theavymauler\na\tb\tc\td\n", "test");

        assertEquals(List.of(weapon("aaa", "lightmortar"), weapon("bbb", "heavymauler")), entries);
    }

    @Test
    void containsSeesEntriesFromEarlierSessions() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        new UnlockedItemIndex(storage, 1000).append(WEAPONS, "aaa", "lightmortar");

        assertTrue(new UnlockedItemIndex(storage, 1000).contains(WEAPONS, "aaa"));
    }

    @Test
    void aWeaponIndexWrittenBeforeFamiliesExistedReadsAsWeapons() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        storage.write(UnlockedItemIndex.FIRST_FILE_NAME, "aaa\tlightmortar\nbbb\theavymauler\n");

        UnlockedItemIndex index = new UnlockedItemIndex(storage, 1000);

        assertEquals(List.of(weapon("aaa", "lightmortar"), weapon("bbb", "heavymauler")), index.entries(WEAPONS));
        assertEquals(List.of(), index.entries(OTHER_FAMILY));
    }

    @Test
    void otherFamiliesAreTaggedAndKeptApartFromWeapons() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        UnlockedItemIndex index = new UnlockedItemIndex(storage, 1000);
        index.append(WEAPONS, "aaa", "lightmortar");
        index.append(OTHER_FAMILY, "aaa", "talon_wing");

        assertEquals("aaa\tlightmortar\nl\taaa\ttalon_wing\n", storage.filesByName.get(UnlockedItemIndex.FIRST_FILE_NAME));
        UnlockedItemIndex nextSession = new UnlockedItemIndex(storage, 1000);
        assertEquals(List.of(weapon("aaa", "lightmortar")), nextSession.entries(WEAPONS));
        assertEquals(List.of(new UnlockedItemIndex.Entry(OTHER_FAMILY, "aaa", "talon_wing")), nextSession.entries(OTHER_FAMILY));
        assertTrue(nextSession.contains(OTHER_FAMILY, "aaa"));
        assertFalse(nextSession.contains(OTHER_FAMILY, "bbb"));
    }
}
