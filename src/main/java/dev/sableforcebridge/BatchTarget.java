package dev.sableforcebridge;

import dev.ryanhcode.sable.api.physics.force.ForceTotal;

/** Implemented on Sable's rigid body handle to verify the actual recipient. */
public interface BatchTarget {
    void sfb$submitted(ForceTotal total);
}
