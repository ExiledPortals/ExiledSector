package exiledsector.items.weapon;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedWeaponIndexTest {

    static final class MemoryStorage implements UnlockedWeaponIndex.Storage {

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

    @Test
    void appendedEntriesAreReadBackByTheNextSession() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        UnlockedWeaponIndex firstSession = new UnlockedWeaponIndex(storage, UnlockedWeaponIndex.FILE_CHARACTER_LIMIT);
        firstSession.append("aaa", "lightmortar");
        firstSession.append("bbb", "heavymauler");

        UnlockedWeaponIndex nextSession = new UnlockedWeaponIndex(storage, UnlockedWeaponIndex.FILE_CHARACTER_LIMIT);

        assertEquals(List.of(new UnlockedWeaponIndex.Entry("aaa", "lightmortar"), new UnlockedWeaponIndex.Entry("bbb", "heavymauler")),
                nextSession.entries());
    }

    @Test
    void aUidIsWrittenOnlyOnce() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        UnlockedWeaponIndex index = new UnlockedWeaponIndex(storage, UnlockedWeaponIndex.FILE_CHARACTER_LIMIT);
        index.append("aaa", "lightmortar");
        index.append("aaa", "heavymauler");

        assertEquals("aaa\tlightmortar\n", storage.filesByName.get(UnlockedWeaponIndex.FIRST_FILE_NAME));
    }

    @Test
    void aFullFileRollsOverIntoTheNextOneAndBothAreRead() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        UnlockedWeaponIndex index = new UnlockedWeaponIndex(storage, 20);
        index.append("aaa", "lightmortar");
        index.append("bbb", "heavymauler");
        index.append("ccc", "hellbore");

        assertEquals("aaa\tlightmortar\n", storage.filesByName.get(UnlockedWeaponIndex.fileName(1)));
        assertEquals("bbb\theavymauler\n", storage.filesByName.get(UnlockedWeaponIndex.fileName(2)));
        assertEquals("ccc\thellbore\n", storage.filesByName.get(UnlockedWeaponIndex.fileName(3)));
        assertEquals(3, new UnlockedWeaponIndex(storage, 20).entries().size());
    }

    @Test
    void appendingAfterAReloadContinuesInTheLastFile() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        new UnlockedWeaponIndex(storage, 30).append("aaa", "lightmortar");
        new UnlockedWeaponIndex(storage, 1000).append("bbb", "heavymauler");

        assertEquals("aaa\tlightmortar\nbbb\theavymauler\n", storage.filesByName.get(UnlockedWeaponIndex.FIRST_FILE_NAME));
        assertFalse(storage.exists(UnlockedWeaponIndex.fileName(2)));
    }

    @Test
    void malformedLinesAreSkipped() {
        List<UnlockedWeaponIndex.Entry> entries = UnlockedWeaponIndex.parse("aaa\tlightmortar\r\nbroken\n\n\tmissing\nbbb\theavymauler\n", "test");

        assertEquals(List.of(new UnlockedWeaponIndex.Entry("aaa", "lightmortar"), new UnlockedWeaponIndex.Entry("bbb", "heavymauler")), entries);
    }

    @Test
    void containsSeesEntriesFromEarlierSessions() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        new UnlockedWeaponIndex(storage, 1000).append("aaa", "lightmortar");

        assertTrue(new UnlockedWeaponIndex(storage, 1000).contains("aaa"));
    }
}
