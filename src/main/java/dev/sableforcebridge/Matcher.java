package dev.sableforcebridge;

import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.List;

final class Matcher {
    record Sample(Vector3dc point, Vector3dc impulse, Category category,
                  Vector3dc pointRef, Vector3dc impulseRef) {
        Sample(Vector3dc point, Vector3dc impulse, Category category) {
            this(point, impulse, category, null, null);
        }

        Sample(Vector3dc point, Vector3dc impulse) {
            this(point, impulse, Category.UNCLASSIFIED);
        }

        static Sample copy(Vector3dc p, Vector3dc j, Category category) {
            return new Sample(new Vector3d(p), new Vector3d(j), category, p, j);
        }

        boolean sameArguments(Sample other) {
            return pointRef != null && pointRef == other.pointRef && impulseRef == other.impulseRef
                    && point.equals(other.point) && impulse.equals(other.impulse);
        }

        boolean visible() {
            return point.isFinite() && impulse.isFinite() && impulse.lengthSquared() > 1e-6;
        }

        double error(Sample other) {
            // Do not scale position tolerance by distance from world origin.
            double p = point.distanceSquared(other.point) / 1e-12;
            double tolerance = 1e-8 + 1e-7 * Math.max(impulse.length(), other.impulse.length());
            double j = impulse.distanceSquared(other.impulse) / (tolerance * tolerance);
            return p <= 1 && j <= 1 ? p + j : Double.POSITIVE_INFINITY;
        }
    }

    record Result(List<Sample> missing, int ambiguous, int identity, long comparisons) {}

    static Result reconcile(List<Sample> candidates, List<Sample> recorded) {
        if (recorded.isEmpty() || candidates.isEmpty()) return new Result(candidates, 0, 0, 0);
        boolean[] used = new boolean[recorded.size()];
        boolean[] matched = new boolean[candidates.size()];
        int ambiguous = 0;
        int identity = 0;
        long comparisons = 0;
        // Reserve unchanged argument pairs first, then exact values, then nearest values.
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < candidates.size(); i++) {
                if (matched[i]) continue;
                Sample candidate = candidates.get(i);
                double best = Double.POSITIVE_INFINITY;
                int index = -1;
                int choices = 0;
                for (int k = 0; k < recorded.size(); k++) {
                    if (used[k]) continue;
                    comparisons++;
                    Sample record = recorded.get(k);
                    if (pass == 0 && !candidate.sameArguments(record)) continue;
                    double error = pass == 0 ? 0 : candidate.error(record);
                    if (pass == 1 && error != 0) continue;
                    if (Double.isFinite(error)) choices++;
                    if (error < best) {
                        best = error;
                        index = k;
                    }
                }
                if (choices > 1) ambiguous++;
                if (index >= 0) {
                    if (pass == 0) identity++;
                    used[index] = true;
                    matched[i] = true;
                }
            }
        }
        List<Sample> missing = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            if (!matched[i]) missing.add(candidates.get(i));
        }
        return new Result(missing, ambiguous, identity, comparisons);
    }
}
