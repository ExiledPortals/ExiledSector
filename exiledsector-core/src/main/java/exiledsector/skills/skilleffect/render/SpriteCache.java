package exiledsector.skills.skilleffect.render;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.ExiledSector;
import exiledsector.ui.perf.LoadCounters;
import org.apache.log4j.Logger;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class SpriteCache {

    private final Logger logger;
    private final Set<String> loadedSprites = new HashSet<>();
    private final Set<String> failedSprites = new HashSet<>();
    private final Map<String, SpriteAPI> drawnSprites = new HashMap<>();
    private final Map<String, SpriteAPI> textures = new HashMap<>();
    private final Map<String, SpriteAPI> categorySprites = new HashMap<>();
    private final Set<String> failedCategorySprites = new HashSet<>();

    public SpriteCache(Class<?> owner) {
        this.logger = Logger.getLogger(owner);
    }

    public boolean ensureLoaded(String path) {
        if (loadedSprites.contains(path)) return true;
        if (failedSprites.contains(path)) return false;
        try {
            long startNanos = System.nanoTime();
            Global.getSettings().loadTexture(path);
            LoadCounters.textureLoaded(System.nanoTime() - startNanos);
            loadedSprites.add(path);
            return true;
        } catch (IOException | RuntimeException e) {
            logger.error(ExiledSector.LOG_PREFIX + "Failed to load texture " + path, e);
            failedSprites.add(path);
            return false;
        }
    }

    public SpriteAPI sprite(String path) {
        return cached(drawnSprites, path);
    }

    public SpriteAPI texture(String path) {
        return cached(textures, path);
    }

    public SpriteAPI sprite(String category, String key) {
        String spriteId = category + ":" + key;
        SpriteAPI sprite = categorySprites.get(spriteId);
        if (sprite != null || failedCategorySprites.contains(spriteId)) return sprite;
        try {
            sprite = Global.getSettings().getSprite(category, key);
            categorySprites.put(spriteId, sprite);
        } catch (RuntimeException e) {
            logger.error(ExiledSector.LOG_PREFIX + "Failed to load sprite " + category + " " + key, e);
            failedCategorySprites.add(spriteId);
        }
        return sprite;
    }

    private SpriteAPI cached(Map<String, SpriteAPI> sprites, String path) {
        SpriteAPI sprite = sprites.get(path);
        if (sprite == null && ensureLoaded(path)) {
            sprite = Global.getSettings().getSprite(path);
            sprites.put(path, sprite);
        }
        return sprite;
    }
}
