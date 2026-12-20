package exiledsector.ui.socket;

import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.skills.skilleffect.render.SpriteCache;

import java.awt.Color;
import java.util.List;
import java.util.function.Consumer;

public final class IconTileCell extends BaseCustomUIPanelPlugin {

    private static final Color BLOCKED_COLOR = new Color(110, 110, 110);
    private static final float BORDER_WIDTH = 1.5f;
    private static final float HOVER_BORDER_WIDTH = 2.5f;
    private static final float GLOW_WIDTH = 18f;
    private static final float GLOW_ALPHA = 0.55f;
    private static final float IDLE_BORDER_ALPHA = 0.6f;
    private static final float BLOCKED_ICON_ALPHA = 0.35f;
    private static final float ICON_INSET = 10f;
    private static final SpriteCache ICONS = new SpriteCache(IconTileCell.class);

    record Hooks(Runnable onClick, Runnable onRightClick, Consumer<PositionAPI> onHover, Runnable onLeave) {
    }

    private final String iconPath;
    private final TileChrome.Frame hoverFrame;
    private final TileChrome.Frame idleFrame;
    private final boolean blocked;
    private final TileInput tileInput;
    private PositionAPI cellPosition;

    IconTileCell(String iconPath, Color accent, boolean blocked, Hooks hooks) {
        this.iconPath = iconPath;
        Color shownAccent = blocked ? BLOCKED_COLOR : accent;
        this.hoverFrame = blocked ? new TileChrome.Frame(shownAccent, GLOW_WIDTH, GLOW_ALPHA, BORDER_WIDTH, 1f)
                : new TileChrome.Frame(shownAccent, GLOW_WIDTH, GLOW_ALPHA * 1.4f, HOVER_BORDER_WIDTH, 1f);
        this.idleFrame = new TileChrome.Frame(shownAccent, GLOW_WIDTH, GLOW_ALPHA, BORDER_WIDTH, IDLE_BORDER_ALPHA);
        this.blocked = blocked;
        this.tileInput = TileInput.forHooks(hooks, blocked);
    }

    public String iconPath() {
        return iconPath;
    }

    public PositionAPI cellPosition() {
        return cellPosition;
    }

    @Override
    public void positionChanged(PositionAPI cellPosition) {
        this.cellPosition = cellPosition;
    }

    @Override
    public void renderBelow(float alphaMult) {
        if (cellPosition == null) {
            return;
        }
        TileChrome.draw(cellPosition, tileInput.isHovered() ? hoverFrame : idleFrame, alphaMult);
    }

    @Override
    public void render(float alphaMult) {
        if (cellPosition == null || iconPath == null) {
            return;
        }
        float iconSize = cellPosition.getWidth() - ICON_INSET * 2f;
        TileChrome.drawIcon(ICONS, iconPath, null, cellPosition, iconSize, (blocked ? BLOCKED_ICON_ALPHA : 1f) * alphaMult, 0f, 0);
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        tileInput.process(events, cellPosition);
    }
}
