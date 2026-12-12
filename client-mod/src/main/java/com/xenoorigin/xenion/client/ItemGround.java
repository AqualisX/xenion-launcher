package com.xenoorigin.xenion.client;

/** Added to the dropped item's render state: whether it lies on the ground (see ItemPhysics). */
public interface ItemGround {
    boolean aqualis$ground();
    void aqualis$setGround(boolean ground, float spinSeed);
    float aqualis$seed();
}
