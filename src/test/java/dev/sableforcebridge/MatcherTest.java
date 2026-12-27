package dev.sableforcebridge;

import org.joml.Vector3d;

import java.util.List;

import static dev.sableforcebridge.Matcher.Sample;
import static dev.sableforcebridge.Matcher.reconcile;

public final class MatcherTest {
    private static Sample sample(double x, double j) {
        return new Sample(new Vector3d(x, 0, 0), new Vector3d(0, j, 0));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        var a = sample(10, 1);
        var b = sample(10, -1);
        var near = sample(10.0000001, 1.00000001);
        var far = sample(10.0001, 1);
        check(reconcile(List.of(a, a), List.of()).missing().size() == 2, "coincident engines");
        check(reconcile(List.of(a, a), List.of(a)).missing().equals(List.of(a)), "one-to-one");
        check(reconcile(List.of(a, b), List.of(a)).missing().equals(List.of(b)), "opposite impulses");
        check(reconcile(List.of(near, a), List.of(a)).missing().equals(List.of(near)), "exact before near");
        check(reconcile(List.of(a), List.of(near)).missing().isEmpty(), "rounding");
        check(reconcile(List.of(a), List.of(far)).missing().size() == 1, "separate positions");
        check(reconcile(List.of(a), List.of(a, a)).ambiguous() == 1, "ambiguous");
        check(!sample(1, 0.001).visible() && sample(1, 0.00101).visible(), "Sable threshold");
        check(!sample(Double.NaN, 5).visible() && !sample(1, Double.POSITIVE_INFINITY).visible(), "finite");
        Vector3d p = new Vector3d(1, 2, 3);
        Vector3d j = new Vector3d(4, 5, 6);
        var frozen = Sample.copy(p, j, Category.PROPULSION);
        p.zero();
        j.zero();
        check(frozen.point().x() == 1 && frozen.impulse().z() == 6, "mutable vectors");
        var fromCopy = Sample.copy(new Vector3d(p), new Vector3d(1, 0, 0), Category.MECHANICAL);
        j.set(1, 0, 0);
        var fromOriginal = Sample.copy(p, j, Category.MECHANICAL);
        var recorded = Sample.copy(p, j, Category.UNCLASSIFIED);
        var identity = reconcile(List.of(fromCopy, fromOriginal), List.of(recorded));
        check(identity.identity() == 1 && identity.missing().getFirst() == fromCopy, "identity before exact");
        j.set(2, 0, 0);
        var reused = Sample.copy(p, j, Category.MECHANICAL);
        check(reconcile(List.of(reused), List.of(recorded)).missing().size() == 1, "reused arguments");
        System.out.println("12 matcher checks passed");
    }
}
