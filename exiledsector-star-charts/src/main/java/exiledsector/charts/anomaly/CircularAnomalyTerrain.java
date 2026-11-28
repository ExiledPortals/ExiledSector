package exiledsector.charts.anomaly;

import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;

public abstract class CircularAnomalyTerrain extends ChartAnomalyTerrain {

    public abstract float radius();

    protected abstract float renderMargin();

    protected boolean hasArea() {
        return radius() > 0f;
    }

    @Override
    public boolean containsPoint(Vector2f point, float pointRadius) {
        return hasArea() && entity != null && point != null && Misc.getDistance(entity.getLocation(), point) < radius() + pointRadius;
    }

    @Override
    public float getRenderRange() {
        return radius() + renderMargin();
    }
}
