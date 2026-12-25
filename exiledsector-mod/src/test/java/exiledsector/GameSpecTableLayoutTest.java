package exiledsector;

import exiledsector.items.unlocked.spec.GameSpecTable;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GameSpecTableLayoutTest {

    private static final String TABLE_PATH = GameSpecTable.TABLE_PACKAGE.replace('.', '/') + "/";
    private static final String MAP_SIGNATURE_PREFIX = "Ljava/util/Map<Ljava/lang/String;L";
    private static final String WEAPON_API = "com/fs/starfarer/api/loading/WeaponSpecAPI";
    private static final String WING_API = "com/fs/starfarer/api/loading/FighterWingSpecAPI";
    private static final String VARIANT_API = "com/fs/starfarer/api/combat/ShipVariantAPI";

    private record GameJars(Map<String, CompiledClass> classesByName) {

        static GameJars in(Path gameFolder) throws IOException {
            Map<String, CompiledClass> classesByName = new HashMap<>();
            for (String jarName : List.of("starfarer_obf.jar", "starfarer.api.jar")) {
                try (ZipFile jar = new ZipFile(gameFolder.resolve(jarName).toFile())) {
                    Enumeration<? extends ZipEntry> entries = jar.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry entry = entries.nextElement();
                        if (entry.getName().endsWith(".class")) {
                            try (InputStream classBytes = jar.getInputStream(entry)) {
                                CompiledClass compiledClass = CompiledClass.read(classBytes);
                                classesByName.put(compiledClass.name(), compiledClass);
                            }
                        }
                    }
                }
            }
            return new GameJars(classesByName);
        }

        List<String> tableOwners(String apiType) {
            List<String> owners = new ArrayList<>();
            classesByName.values().stream().filter(GameJars::isTableCandidate).sorted((left, right) -> left.name().compareTo(right.name()))
                    .forEach(candidate -> candidate.staticFieldSignatures().values().forEach(signature -> {
                        String valueType = mapValueType(signature);
                        if (valueType != null && implementsType(valueType, apiType)) {
                            owners.add(candidate.name().substring(TABLE_PATH.length()));
                        }
                    }));
            return owners;
        }

        private static boolean isTableCandidate(CompiledClass compiledClass) {
            String name = compiledClass.name();
            return name.startsWith(TABLE_PATH) && !name.substring(TABLE_PATH.length()).contains("/") && !name.contains("$");
        }

        private static String mapValueType(String signature) {
            if (!signature.startsWith(MAP_SIGNATURE_PREFIX) || !signature.endsWith(";>;")) {
                return null;
            }
            String valueType = signature.substring(MAP_SIGNATURE_PREFIX.length(), signature.length() - ";>;".length());
            return valueType.contains("<") || valueType.contains(";") ? null : valueType;
        }

        private boolean implementsType(String typeName, String apiType) {
            Deque<String> pending = new ArrayDeque<>(List.of(typeName));
            Set<String> seen = new HashSet<>();
            while (!pending.isEmpty()) {
                String current = pending.pop();
                if (current.equals(apiType)) {
                    return true;
                }
                CompiledClass compiledClass = classesByName.get(current);
                if (seen.add(current) && compiledClass != null) {
                    pending.addAll(compiledClass.supertypes());
                }
            }
            return false;
        }
    }

    @Test
    void theOldestSupportedGameKeepsOneWeaponWingAndVariantTableWhereTheScanLooks() throws IOException {
        GameJars game = GameJars.in(ProjectFiles.projectRoot().resolve("libs").resolve(OldestGameCompatibilityTest.OLDEST_GAME));

        assertEquals(List.of("Q"), game.tableOwners(WEAPON_API));
        assertEquals(List.of("K"), game.tableOwners(WING_API));
        assertEquals(List.of("B"), game.tableOwners(VARIANT_API));
    }

    @Test
    void theCompiledAgainstGameKeepsOneWeaponWingAndVariantTableWhereTheScanLooks() throws IOException {
        GameJars game = GameJars.in(ProjectFiles.projectRoot().resolve("libs"));

        assertEquals(List.of("Q"), game.tableOwners(WEAPON_API));
        assertEquals(1, game.tableOwners(WING_API).size());
        assertEquals(List.of("B"), game.tableOwners(VARIANT_API));
    }
}
