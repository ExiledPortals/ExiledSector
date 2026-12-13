package exiledsector.ui.decoration;

public record InspectedShip(float screenX, float screenY, float screenScale, float facingDeg) {

    public float pointScreenX(HullPoint point) {
        double facing = Math.toRadians(facingDeg);
        return screenX + HullFrame.rotatedX(point.forward(), point.left(), (float) Math.cos(facing), (float) Math.sin(facing)) * screenScale;
    }

    public float pointScreenY(HullPoint point) {
        double facing = Math.toRadians(facingDeg);
        return screenY + HullFrame.rotatedY(point.forward(), point.left(), (float) Math.cos(facing), (float) Math.sin(facing)) * screenScale;
    }

    public HullPoint pointAt(float pointScreenX, float pointScreenY) {
        double facing = Math.toRadians(facingDeg);
        float reverseCos = (float) Math.cos(facing);
        float reverseSin = (float) -Math.sin(facing);
        float offsetX = (pointScreenX - screenX) / screenScale;
        float offsetY = (pointScreenY - screenY) / screenScale;
        return new HullPoint(HullFrame.rotatedX(offsetX, offsetY, reverseCos, reverseSin), HullFrame.rotatedY(offsetX, offsetY, reverseCos, reverseSin));
    }
}
