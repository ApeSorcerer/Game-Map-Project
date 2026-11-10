package com.softwareProject.game_map.domain.model.storm;

// Zone sizes, shared by the plan, the lobby preview and settings validation so they can't drift apart.
public final class StormRadii {
    // the first circle is this fraction of the largest circle that fits; the final one can be at most that
    static final double FIRST_CIRCLE_FRACTION = 0.9;

    private StormRadii() {}

    // Largest final radius the play area allows, in whole metres.
    public static int largestFinalRadius(BoundaryGeometry geometry) {
        return (int) Math.floor(FIRST_CIRCLE_FRACTION * geometry.inscribedRadius());
    }

    // The final radius the plan uses: the requested one, at most the first circle's;
    // a non-finite or non-positive request means the largest.
    static double finalRadius(BoundaryGeometry geometry, double requested) {
        double first = FIRST_CIRCLE_FRACTION * geometry.inscribedRadius();
        return Double.isFinite(requested) && requested > 0 ? Math.min(requested, first) : first;
    }

    // r[0] is the enclosing circle, r[1] = 0.9 x inscribed, then geometric down to r[phases] = the final radius.
    static double[] radii(BoundaryGeometry geometry, int phases, double requestedFinal) {
        double fin = finalRadius(geometry, requestedFinal);
        double[] r = new double[phases + 1];
        r[0] = geometry.enclosingRadius();
        r[1] = phases == 1 ? fin : FIRST_CIRCLE_FRACTION * geometry.inscribedRadius();
        double ratio = r[1] > 0 ? fin / r[1] : 1; // a sliver area: every zone is 0
        for (int k = 2; k <= phases; k++) {
            r[k] = r[1] * Math.pow(ratio, (double) (k - 1) / (phases - 1));
        }
        r[phases] = fin;
        return r;
    }
}
