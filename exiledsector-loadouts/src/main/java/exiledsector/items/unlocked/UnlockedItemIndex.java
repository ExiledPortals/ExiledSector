package exiledsector.items.unlocked;

import exiledsector.ExiledSector;
import com.fs.starfarer.api.Global;
import org.apache.log4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UnlockedItemIndex {

    static final String FIRST_FILE_NAME = "exiledSector_unlockedWeapons";
    static final int FILE_CHARACTER_LIMIT = 1_000_000;
    private static final String FIELD_SEPARATOR = "\t";
    private static final String LINE_SEPARATOR = "\n";
    private static final Logger LOG = Logger.getLogger(UnlockedItemIndex.class);

    public interface Storage {
        boolean exists(String fileName);

        String read(String fileName) throws IOException;

        void write(String fileName, String text) throws IOException;
    }

    public static final String UNTAGGED_FAMILY = "w";

    public record Entry(String family, String uid, String baseId) {

        String key() {
            return UnlockedItemIndex.key(family, uid);
        }
    }

    private static volatile UnlockedItemIndex shared = new UnlockedItemIndex(new CommonFolderStorage(), FILE_CHARACTER_LIMIT);

    private final Storage storage;
    private final int fileCharacterLimit;
    private Map<String, Entry> entriesByKey;
    private int appendFileNumber = 1;
    private String appendFileText = "";

    UnlockedItemIndex(Storage storage, int fileCharacterLimit) {
        this.storage = storage;
        this.fileCharacterLimit = fileCharacterLimit;
    }

    public static UnlockedItemIndex shared() {
        return shared;
    }

    public static void useStorage(Storage storage) {
        shared = new UnlockedItemIndex(storage, FILE_CHARACTER_LIMIT);
    }

    static String fileName(int fileNumber) {
        return fileNumber == 1 ? FIRST_FILE_NAME : FIRST_FILE_NAME + "_" + fileNumber;
    }

    private static String key(String family, String uid) {
        return family + FIELD_SEPARATOR + uid;
    }

    public synchronized List<Entry> entries(String family) {
        return loadedEntries().values().stream().filter(entry -> entry.family().equals(family)).toList();
    }

    public synchronized boolean contains(String family, String uid) {
        return loadedEntries().containsKey(key(family, uid));
    }

    public synchronized void append(String family, String uid, String baseId) throws IOException {
        for (String field : List.of(family, uid, baseId)) {
            if (field.contains(FIELD_SEPARATOR) || field.contains(LINE_SEPARATOR)) {
                throw new IllegalArgumentException("index entries cannot hold tabs or line breaks: " + family + ", " + uid + ", " + baseId);
            }
        }
        Map<String, Entry> entries = loadedEntries();
        Entry entry = new Entry(family, uid, baseId);
        if (entries.containsKey(entry.key())) {
            return;
        }
        String tagged = UNTAGGED_FAMILY.equals(family) ? "" : family + FIELD_SEPARATOR;
        String line = tagged + uid + FIELD_SEPARATOR + baseId + LINE_SEPARATOR;
        int fileNumber = appendFileNumber;
        String fileText = appendFileText;
        if (!fileText.isEmpty() && fileText.length() + line.length() > fileCharacterLimit) {
            fileNumber++;
            fileText = "";
        }
        String updatedText = fileText + line;
        storage.write(fileName(fileNumber), updatedText);
        appendFileNumber = fileNumber;
        appendFileText = updatedText;
        entries.put(entry.key(), entry);
    }

    private Map<String, Entry> loadedEntries() {
        if (entriesByKey == null) {
            entriesByKey = readAll();
        }
        return entriesByKey;
    }

    private Map<String, Entry> readAll() {
        Map<String, Entry> entries = new LinkedHashMap<>();
        appendFileNumber = 1;
        appendFileText = "";
        for (int fileNumber = 1; storage.exists(fileName(fileNumber)); fileNumber++) {
            String fileText;
            try {
                fileText = storage.read(fileName(fileNumber));
            } catch (IOException e) {
                LOG.error(ExiledSector.LOG_PREFIX + "Could not read the DRM-unlocked item index " + fileName(fileNumber), e);
                appendFileNumber = fileNumber + 1;
                appendFileText = "";
                continue;
            }
            for (Entry entry : parse(fileText, fileName(fileNumber))) {
                entries.putIfAbsent(entry.key(), entry);
            }
            appendFileNumber = fileNumber;
            appendFileText = fileText;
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
            boolean tagged = fields.length == 3;
            if (fields.length < 2 || fields.length > 3 || Arrays.stream(fields).anyMatch(String::isBlank)) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Skipping a malformed line in " + fileName + ": " + line);
                continue;
            }
            entries.add(tagged ? new Entry(fields[0].trim(), fields[1].trim(), fields[2].trim()) : new Entry(UNTAGGED_FAMILY, fields[0].trim(), fields[1].trim()));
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
