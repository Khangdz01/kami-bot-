package com.kami.baritone.core;

import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;

/**
 * Manages runtime state for an active mining session (Free or Area mode).
 */
public final class MiningSession {
    public enum Status {
        IDLE,
        RUNNING,
        PAUSED,
        COMPLETED,
        FAILED
    }

    private Block singleTarget;
    private List<Block> targetBlocks = List.of();
    private MiningStrategy strategy = MiningStrategy.FREE;
    private MiningTraversal traversal = MiningTraversal.LAYER_BY_LAYER;
    private MiningRegion region;
    private BlockPos currentTarget;
    private long scannedBlocks;
    private int remainingTargets;
    private Status status = Status.IDLE;

    public Block getTarget() {
        return this.singleTarget;
    }

    public void setTarget(Block target) {
        this.singleTarget = target;
    }

    public List<Block> getTargetBlocks() {
        return this.targetBlocks;
    }

    public void setTargetBlocks(List<Block> targetBlocks) {
        this.targetBlocks = List.copyOf(targetBlocks);
    }

    public MiningStrategy getStrategy() {
        return this.strategy;
    }

    public void setStrategy(MiningStrategy strategy) {
        this.strategy = strategy;
    }

    public MiningTraversal getTraversal() {
        return this.traversal;
    }

    public void setTraversal(MiningTraversal traversal) {
        this.traversal = traversal;
    }

    public MiningRegion getRegion() {
        return this.region;
    }

    public void setRegion(MiningRegion region) {
        this.region = region;
    }

    public BlockPos getCurrentTarget() {
        return this.currentTarget;
    }

    public void setCurrentTarget(BlockPos currentTarget) {
        this.currentTarget = currentTarget;
    }

    public long getScannedBlocks() {
        return this.scannedBlocks;
    }

    public void addScannedBlocks(long count) {
        this.scannedBlocks += count;
    }

    public int getRemainingTargets() {
        return this.remainingTargets;
    }

    public void setRemainingTargets(int remainingTargets) {
        this.remainingTargets = remainingTargets;
    }

    public Status getStatus() {
        return this.status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public boolean isRunning() {
        return this.status == Status.RUNNING;
    }

    public boolean isPaused() {
        return this.status == Status.PAUSED;
    }
}
