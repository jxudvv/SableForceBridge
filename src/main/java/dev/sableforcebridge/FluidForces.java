package dev.sableforcebridge;

import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** One Rapier tick. Forces are world vectors, the buoyancy point stays on the body. */
record FluidForces(Vector3dc center, Vector3dc buoyancyPoint, double lift, Vector3dc drag) {
    static final int DEFAULT_LIMIT = 32768;

    // Upper bound on work, not a prediction of how many cells a rotated hull intersects.
    static int checkLimit(int volumeLimit) {
        return 2 * volumeLimit;
    }

    static long boxVolume(long x, long y, long z) {
        if (x <= 0 || y <= 0 || z <= 0) return 0;
        if (x > Long.MAX_VALUE / y || x * y > Long.MAX_VALUE / z) return Long.MAX_VALUE;
        return x * y * z;
    }

    enum Cell { DRY, FLUID, UNKNOWN }
    interface FluidGrid {
        Cell at(int x, int y, int z);
        default int top(int x, int z) { return Integer.MAX_VALUE; }
    }

    static int samples(long span) {
        return span < 10 ? 8 : 1;
    }

    static double overlap(double p, double radius, int cell) {
        return Math.max(0, Math.min(p + radius, cell + 1.0) - Math.max(p - radius, cell));
    }

    static final class Sum {
        private final Vector3dc center, position, velocity, angular;
        private final Quaterniondc rotation;
        private final int samples, maxChecks;
        private final Vector3d local = new Vector3d(), offset = new Vector3d(), speed = new Vector3d();
        private final Vector3d moment = new Vector3d(), drag = new Vector3d();
        int candidates, voxels, pruned;
        boolean overBudget, missingChunk;
        double volume, displaced;

        Sum(Vector3dc center, Vector3dc position, Quaterniondc rotation, Vector3dc velocity,
            Vector3dc angular, long span, int volumeLimit) {
            this.center = center;
            this.position = position;
            this.rotation = rotation;
            this.velocity = velocity;
            this.angular = angular;
            samples = samples(span);
            maxChecks = checkLimit(volumeLimit);
        }

        boolean block(int x, int y, int z, double coefficient, FluidGrid grid) {
            voxels++;
            double r = samples == 8 ? 0.25 : 0.5;
            for (int i = 0; i < samples; i++) {
                local.set(x + 0.5, y + 0.5, z + 0.5).sub(center);
                if (samples == 8) {
                    local.add((i & 1) == 0 ? -r : r, (i & 2) == 0 ? -r : r, (i & 4) == 0 ? -r : r);
                }
                rotation.transform(local, offset);
                double px = position.x() + offset.x, py = position.y() + offset.y, pz = position.z() + offset.z;
                if (!Double.isFinite(px + py + pz) || Math.max(Math.abs(px), Math.max(Math.abs(py), Math.abs(pz))) > 3e7)
                    return false;
                double wet = 0;
                for (int a = (int) Math.floor(px - r); a < px + r; a++) {
                    for (int c = (int) Math.floor(pz - r); c < pz + r; c++) {
                        int top = grid.top(a, c);
                        for (int b = (int) Math.floor(py - r); b < py + r; b++) {
                            if (b > top) {
                                pruned++;
                                continue;
                            }
                            if (candidates >= maxChecks) {
                                overBudget = true;
                                return false;
                            }
                            candidates++;
                            var cell = grid.at(a, b, c);
                            if (cell == Cell.UNKNOWN) {
                                missingChunk = true;
                                return false;
                            }
                            if (cell == Cell.FLUID) wet += overlap(px, r, a) * overlap(py, r, b) * overlap(pz, r, c);
                        }
                    }
                }
                if (wet == 0) continue;
                volume += wet;
                displaced += wet * coefficient;
                moment.fma(wet * coefficient, local);
                speed.set(angular).cross(offset).add(velocity);
                drag.fma(-1.7 * wet, speed);
            }
            return true;
        }

        FluidForces result(boolean buoyancy, boolean resistance) {
            if (!(volume > 0)) return null;
            var point = new Vector3d(center);
            if (displaced > 0) point.fma(1 / displaced, moment);
            return new FluidForces(new Vector3d(center), point, buoyancy ? 10.5 * displaced : 0,
                    resistance ? new Vector3d(drag) : new Vector3d());
        }
    }
}
