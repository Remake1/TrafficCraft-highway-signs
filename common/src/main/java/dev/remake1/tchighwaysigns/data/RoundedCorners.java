package dev.remake1.tchighwaysigns.data;

import java.util.Arrays;

/**
 * The shape of signs with rounded corners. A corner is not a perfect arc: it consists of straight edges at the angles
 * that are possible in block models, so that everything drawn on the sign matches the panel exactly. The panel itself
 * is part of the block models, see {@code tools/generate_sign_models.py}.
 */
public final class RoundedCorners {

    /** Radius of the corners of a sign in blocks. */
    public static final float RADIUS = 4.0f / 16.0f;

    /** Directions of the edges of a corner, in degrees. */
    private static final float[] EDGE_ANGLES = { 22.5f, 45.0f, 67.5f };

    private RoundedCorners() {}

    /** @return The corners of a box as x/y pairs, in the same order as {@link #clip}. */
    public static float[] box(float x0, float y0, float x1, float y1) {
        return new float[] { x0, y0, x0, y1, x1, y1, x1, y0 };
    }

    /**
     * Cuts off the parts of a box that are outside of the rounded corners of a sign. All values can be in any unit, the
     * origin is the top left corner of the sign and y points down.
     * @param radius Radius of the corners of the sign.
     * @param inset Distance to the edge of the sign that the box has to keep in the corners, e.g. the border width.
     * @return The points of a convex polygon as x/y pairs.
     */
    public static float[] clip(float signWidth, float signHeight, float radius, float inset, float x0, float y0, float x1, float y1) {
        float[] points = box(x0, y0, x1, y1);
        for (int corner = 0; corner < 4; corner++) {
            final boolean right = (corner & 1) != 0;
            final boolean bottom = (corner & 2) != 0;
            final float centerX = right ? signWidth - radius : radius;
            final float centerY = bottom ? signHeight - radius : radius;
            for (float angle : EDGE_ANGLES) {
                final float normalX = (float)Math.cos(Math.toRadians(angle)) * (right ? 1 : -1);
                final float normalY = (float)Math.sin(Math.toRadians(angle)) * (bottom ? 1 : -1);
                points = clipEdge(points, normalX, normalY, normalX * centerX + normalY * centerY + radius - inset);
            }
        }
        return points;
    }

    /** Keeps the part of a convex polygon where {@code x * normalX + y * normalY <= limit}. */
    private static float[] clipEdge(float[] points, float normalX, float normalY, float limit) {
        // A straight cut adds at most one point to a convex polygon.
        final float[] result = new float[points.length + 2];
        int size = 0;
        for (int i = 0; i < points.length; i += 2) {
            final float x = points[i];
            final float y = points[i + 1];
            final float nextX = points[(i + 2) % points.length];
            final float nextY = points[(i + 3) % points.length];
            final float distance = x * normalX + y * normalY - limit;
            final float nextDistance = nextX * normalX + nextY * normalY - limit;
            if (distance <= 0) {
                result[size++] = x;
                result[size++] = y;
            }
            if ((distance < 0 && nextDistance > 0) || (distance > 0 && nextDistance < 0)) {
                final float t = distance / (distance - nextDistance);
                result[size++] = x + (nextX - x) * t;
                result[size++] = y + (nextY - y) * t;
            }
        }
        return Arrays.copyOf(result, size);
    }

    /** Receives the points of a polygon, four for each quad. */
    @FunctionalInterface
    public static interface PointConsumer {
        void accept(float x, float y);
    }

    /** Splits a convex polygon into quads. The last one has two equal points if the number of points is odd. */
    public static void forEachQuadPoint(float[] points, PointConsumer consumer) {
        final int last = points.length / 2 - 1;
        for (int i = 1; i < last; i += 2) {
            acceptPoint(points, 0, consumer);
            acceptPoint(points, i, consumer);
            acceptPoint(points, i + 1, consumer);
            acceptPoint(points, Math.min(i + 2, last), consumer);
        }
    }

    private static void acceptPoint(float[] points, int index, PointConsumer consumer) {
        consumer.accept(points[index * 2], points[index * 2 + 1]);
    }
}
