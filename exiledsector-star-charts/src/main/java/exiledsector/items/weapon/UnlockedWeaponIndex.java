package exiledsector.items.weapon;

import com.fs.starfarer.api.Global;
import org.apache.log4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UnlockedWeaponIndex {

    static final String FIRST_FILE_NAME = "exiledSector_unlockedWeapons";
    static final int FILE_CHARACTER_LIMIT = 1_000_000;
    private static final String FIELD_SEPARATOR = "\t";
    private static final String LINE_SEPARATOR = "\n";
    private static final Logger LOG = Logger.getLogger(UnlockedWeaponIndex.class);

    public interface Storage {
        boolean exists(String fileName);

        String read(String fileName) throws IOException;

        void write(String fileName, String text) throws IOException;
    }

    public record Entry(String weaponUid, String baseWeaponId) {
    }

    private static volatile UnlockedWeaponIndex shared = new UnlockedWeaponIndex(new CommonFolderStorage(), FILE_CHARACTER_LIMIT);

    private final Storage storage;
    private final int fileCharacterLimit;
    private Map<String, Entry> entriesByUid;
    private int lastFileNumber;
    private String lastFileText;

    UnlockedWeaponIndex(Storage storage, int fileCharacterLimit) {
        this.storage = storage;
        this.fileCharacterLimit = fileCharacterLimit;
    }

    public static UnlockedWeaponIndex shared() {
        return shared;
    }

    static void useStorage(Storage storage) {
        shared = new UnlockedWeaponIndex(storage, FILE_CHARACTER_LIMIT);
    }

    static String fileName(int fileNumber) {
        return fileNumber == 1 ? FIRST_FILE_NAME : FIRST_FILE_NAME + "_" + fileNumber;
    }

    public synchronized List<Entry> entries() {
        return List.copyOf(loadedEntries().values());
    }

    public synchronized boolean contains(String weaponUid) {
        return loadedEntries().containsKey(weaponUid);
    }

    public synchronized void append(String weaponUid, String baseWeaponId) throws IOException {
        if (weaponUid.contains(FIELD_SEPARATOR) || baseWeaponId.contains(FIELD_SEPARATOR) || weaponUid.contains(LINE_SEPARATOR)
                || baseWeaponId.contains(LINE_SEPARATOR)) {
            throw new IllegalArgumentException("index entries cannot hold tabs or line breaks: " + weaponUid + ", " + baseWeaponId);
        }
        Map<String, Entry> entries = loadedEntries();
        if (entries.containsKey(weaponUid)) {
            return;
        }
        String line = weaponUid + FIELD_SEPARATOR + baseWeaponId + LINE_SEPARATOR;
        int fileNumber = Math.max(1, lastFileNumber);
        String fileText = lastFileText == null ? "" : lastFileText;
        if (!fileText.isEmpty() && fileText.length() + line.length() > fileCharacterLimit) {
            fileNumber++;
            fileText = "";
        }
        String updatedText = fileText + line;
        storage.write(fileName(fileNumber), updatedText);
        lastFileNumber = fileNumber;
        lastFileText = updatedText;
        entries.put(weaponUid, new Entry(weaponUid, baseWeaponId));
    }

    private Map<String, Entry> loadedEntries() {
        if (entriesByUid == null) {
            entriesByUid = readAll();
        }
        return entriesByUid;
    }

    private Map<String, Entry> readAll() {
        Map<String, Entry> entries = new LinkedHashMap<>();
        lastFileNumber = 0;
        lastFileText = null;
        for (int fileNumber = 1; storage.exists(fileName(fileNumber)); fileNumber++) {
            String fileText;
            try {
                fileText = storage.read(fileName(fileNumber));
            } catch (IOException e) {
                LOG.error("[ExiledSector] Could not read the DRM-unlocked weapon index " + fileName(fileNumber), e);
                fileText = "";
            }
            for (Entry entry : parse(fileText, fileName(fileNumber))) {
                entries.putIfAbsent(entry.weaponUid(), entry);
            }
            lastFileNumber = fileNumber;
            lastFileText = fileText;
        }
        return entries;
    }

    static List<Entry> parse(String fileText, String fileName) {
        List<Entry> entries = new ArrayList<>();
        for (String line : fileText.split("\r?\n")) {
            if (line.isBlank()) {
                continue;
            }
            String[] fields = line.split(FIELD_SEPARATOR);
            if (fields.length != 2 || fields[0].isBlank() || fields[1].isBlank()) {
                LOG.warn("[ExiledSector] Skipping a malformed line in " + fileName + ": " + line);
                continue;
            }
            entries.add(new Entry(fields[0].trim(), fields[1].trim()));
        }
        return entries;
    }

    private static final class CommonFolderStorage implements Storage {

        @Override
        public boolean exists(String fileName) {
            return Global.getSettings().fileExistsInCommon(fileName);
        }

        @Override
        public String read(String fileName) throws IOException {
            return Global.getSettings().readTextFileFromCommon(fileName);
        }

        @Override
        public void write(String fileName, String text) throws IOException {
            Global.getSettings().writeTextFileToCommon(fileName, text);
        }
    }
}
