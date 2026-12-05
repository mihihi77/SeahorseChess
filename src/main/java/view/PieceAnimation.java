package view;

import java.awt.*;
import java.util.List;

/**
 * One piece hopping along a list of waypoints (foot positions, in panel pixels).
 *
 * The animation holds no state of its own: everything is computed from the clock,
 * so poseAt(now) can be called any number of times per frame without side effects.
 *
 *   - every hop is a parabola (lift) + a straight slide to the next waypoint
 *   - squash on take-off and landing, stretch in the air
 *   - a short dust puff after every landing
 *
 * It is used for walking along the track, leaving the base and being sent back to the base.
 */
final class PieceAnimation {

    /** Where and how to draw the piece at one instant. */
    static final class Pose {
        final double x;        // foot position on the ground
        final double y;
        final double lift;     // how high above the ground (px)
        final double scaleX;   // squash & stretch (1.0 = normal)
        final double scaleY;
        final int heading;     // -1 = moving left, +1 = moving right, 0 = standing or moving (almost) vertically

        Pose(double x, double y, double lift, double scaleX, double scaleY, int heading) {
            this.x = x;
            this.y = y;
            this.lift = lift;
            this.scaleX = scaleX;
            this.scaleY = scaleY;
            this.heading = heading;
        }
    }

    private static final double SQUASH = 0.12;      // max squash on take-off / landing
    private static final double STRETCH_Y = 0.10;   // extra height while in the air
    private static final double SLIM_X = 0.06;      // thinner while in the air
    private static final double TAKEOFF_PART = 0.15;
    private static final double LANDING_PART = 0.15;

    private static final double TURN_MIN_DX = 6;      // smaller horizontal moves count as vertical
    private static final int SETTLE_MS = 160;       // wobble after the last landing
    private static final int DUST_MS = 260;

    private final List<Point> waypoints;
    private final long startMs;
    private final int hopMs;
    private final double hopHeight;
    private boolean inFront = true;

    /**
     * @param waypoints foot positions: waypoints[0] is where the piece starts, then one entry per hop
     * @param startMs   clock time (same clock as poseAt) when the first hop starts; may be in the future
     * @param hopMs     duration of one hop
     * @param hopHeight peak height of one hop in pixels
     */
    PieceAnimation(List<Point> waypoints, long startMs, int hopMs, double hopHeight) {
        if (waypoints == null || waypoints.size() < 2) {
            throw new IllegalArgumentException("need at least 2 waypoints");
        }
        this.waypoints = waypoints;
        this.startMs = startMs;
        this.hopMs = hopMs;
        this.hopHeight = hopHeight;
    }

    double hopHeight() {
        return hopHeight;
    }

    /** Draw this piece behind the others on the same square (used for a captured piece flying home). */
    PieceAnimation drawBehind() {
        this.inFront = false;
        return this;
    }

    boolean isInFront() {
        return inFront;
    }

    /** Clock time when the piece touches down on the last waypoint. */
    long landingMs() {
        return startMs + (long) hopCount() * hopMs;
    }

    /** True while the piece is still travelling or wobbling (used to lock the player's input). */
    boolean isPlayingMotion(long now) {
        return now < landingMs() + SETTLE_MS;
    }

    /** True when nothing more has to be drawn, dust included. */
    boolean isFinished(long now) {
        return now >= landingMs() + Math.max(SETTLE_MS, DUST_MS);
    }

    Pose poseAt(long now) {
        Point first = waypoints.get(0);
        Point last = waypoints.get(waypoints.size() - 1);
        long t = now - startMs;

        if (t <= 0) {
            return new Pose(first.x, first.y, 0, 1, 1, 0);
        }

        long flightMs = (long) hopCount() * hopMs;
        if (t >= flightMs) {
            double u = Math.min(1.0, (t - flightMs) / (double) SETTLE_MS);
            double k = (1 - u) * (1 - u) * SQUASH;          // damped wobble back to 1.0
            return new Pose(last.x, last.y, 0, 1 + k, 1 - k, 0);
        }

        int i = (int) (t / hopMs);
        double u = (t % hopMs) / (double) hopMs;
        Point a = waypoints.get(i);
        Point b = waypoints.get(i + 1);

        double x = a.x + (b.x - a.x) * u;
        double y = a.y + (b.y - a.y) * u;
        double lift = 4 * hopHeight * u * (1 - u);

        double air = Math.sin(Math.PI * u);
        double sx = 1 - SLIM_X * air;
        double sy = 1 + STRETCH_Y * air;

        if (u < TAKEOFF_PART) {
            // chained hops start already squashed (the previous landing); the first hop winds up from 1.0
            double k = (i == 0)
                    ? Math.sin(Math.PI * u / TAKEOFF_PART)
                    : 1 - u / TAKEOFF_PART;
            sx += SQUASH * k;
            sy -= SQUASH * k;
        } else if (u > 1 - LANDING_PART) {
            double k = (u - (1 - LANDING_PART)) / LANDING_PART;
            sx += SQUASH * k;
            sy -= SQUASH * k;
        }
        double dx = b.x - a.x;
        int heading = Math.abs(dx) >= TURN_MIN_DX ? (dx > 0 ? 1 : -1) : 0;
        return new Pose(x, y, lift, sx, sy, heading);
    }

    /** Small dust squares kicked up at every landing. Draw this under the pieces. */
    void paintDust(Graphics2D g, long now) {
        int hops = hopCount();
        for (int i = 0; i < hops; i++) {
            long age = now - (startMs + (long) (i + 1) * hopMs);
            if (age < 0 || age > DUST_MS) continue;

            boolean lastHop = (i == hops - 1);
            int puffs = lastHop ? 6 : 4;
            double reach = lastHop ? 1.0 : 0.6;

            Point p = waypoints.get(i + 1);
            double d = age / (double) DUST_MS;
            double out = 1 - (1 - d) * (1 - d);                 // ease-out
            int size = Math.max(2, (int) Math.round(6 - 4 * d));

            g.setColor(new Color(130, 105, 85, (int) Math.round(150 * (1 - d))));
            for (int j = 0; j < puffs; j++) {
                int dir = (j % 2 == 0) ? -1 : 1;
                int ring = j / 2;
                double dx = dir * (6 + 6 * ring) * out * reach;
                double dy = -(2 + 3 * ring) * out * reach;
                g.fillRect((int) Math.round(p.x + dx - size / 2.0),
                        (int) Math.round(p.y + dy - size / 2.0),
                        size, size);
            }
        }
    }

    private int hopCount() {
        return waypoints.size() - 1;
    }
}
