package exiledsector.skills.npc.modpool;

import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class EnabledModList {

    public static final String ENABLED_MODS_FILE = "enabled_mods.json";
    static final String ENABLED_MODS_KEY = "enabledMods";
    static final String NEEDS_NEVER_LOADED_REASON = "needs Superweapons Arsenal, which is never loaded";

    public record Skip(String modId, String reason) {
    }

    private final List<ModPool.PoolMod> mods;
    private final List<String> addedDependencyIds;
    private final List<String> missingIds;
    private final List<Skip> skips;
    private final GameContent content;

    private EnabledModList(List<ModPool.PoolMod> mods, List<String> addedDependencyIds, List<String> missingIds, List<Skip> skips) {
        this.mods = List.copyOf(mods);
        this.addedDependencyIds = List.copyOf(addedDependencyIds);
        this.missingIds = List.copyOf(missingIds);
        this.skips = List.copyOf(skips);
        this.content = GameContent.withMods(mods.stream().map(ModPool.PoolMod::source).toList());
    }

    public static EnabledModList read(Path modFolder) throws IOException, JSONException {
        Set<String> enabledIds = enabledIds(VanillaWeaponData.readLenientJson(modFolder.resolve(ENABLED_MODS_FILE)));
        ModPool pool = ModPool.scan(List.of(modFolder));
        List<ModPool.PoolMod> picked = new ArrayList<>();
        List<String> missingIds = new ArrayList<>();
        List<Skip> skips = new ArrayList<>();
        for (String modId : enabledIds) {
            ModPool.PoolMod mod = pool.mod(modId);
            String exclusion = pool.exclusionOf(modId);
            if (mod != null && pool.dependsOnNeverLoaded(mod)) {
                skips.add(new Skip(modId, NEEDS_NEVER_LOADED_REASON));
            } else if (mod != null) {
                picked.add(mod);
            } else if (exclusion != null) {
                skips.add(new Skip(modId, exclusion));
            } else if (ModPool.neverLoaded(modId, null)) {
                skips.add(new Skip(modId, ModPool.NEVER_LOADED_REASON));
            } else {
                missingIds.add(modId);
            }
        }
        List<ModPool.PoolMod> loaded = pool.withDependencies(picked).stream().filter(mod -> !pool.dependsOnNeverLoaded(mod)).toList();
        List<String> addedDependencyIds = loaded.stream().map(ModPool.PoolMod::id).filter(modId -> !enabledIds.contains(modId)).toList();
        return new EnabledModList(loaded, addedDependencyIds, missingIds, skips);
    }

    private static Set<String> enabledIds(JSONObject enabledMods) {
        Set<String> enabledIds = new LinkedHashSet<>();
        JSONArray listed = enabledMods.optJSONArray(ENABLED_MODS_KEY);
        for (int index = 0; listed != null && index < listed.length(); index++) {
            String modId = listed.optString(index).trim();
            if (!modId.isEmpty()) {
                enabledIds.add(modId);
            }
        }
        return enabledIds;
    }

    public List<ModPool.PoolMod> mods() {
        return mods;
    }

    public List<String> addedDependencyIds() {
        return addedDependencyIds;
    }

    public List<String> missingIds() {
        return missingIds;
    }

    public List<Skip> skips() {
        return skips;
    }

    public GameContent content() {
        return content;
    }
}
