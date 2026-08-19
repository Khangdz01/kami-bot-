package com.kami.baritone.core;

import net.minecraft.util.math.BlockPos;

/**
 * Represents a 3D rectangular bounding box for Area mining.
 */
public final class MiningRegion {
    private final BlockPos min;
    private final BlockPos max;

    public MiningRegion(BlockPos first, BlockPos second) {
        this.min = new BlockPos(
            Math.min(first.getX(), second.getX()),
            Math.min(first.getY(), second.getY()),
            Math.min(first.getZ(), second.getZ())
        );
        this.max = new BlockPos(
            Math.max(first.getX(), second.getX()),
            Math.max(first.getY(), second.getY()),
            Math.max(first.getZ(), second.getZ())
        );
    }

    public BlockPos getMin() {
        return this.min;
    }

    public BlockPos getMax() {
        return this.max;
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= this.min.getX()
            && pos.getX() <= this.max.getX()
            && pos.getY() >= this.min.getY()
            && pos.getY() <= this.max.getY()
            && pos.getZ() >= this.min.getZ()
            && pos.getZ() <= this.max.getZ();
    }

    public long volume() {
        return ((long) this.max.getX() - this.min.getX() + 1L)
             * ((long) this.max.getY() - this.min.getY() + 1L)
             * ((long) this.max.getZ() - this.min.getZ() + 1L);
    }

    public String describe() {
        return this.min.toShortString() + " -> " + this.max.toShortString();
    }
}
