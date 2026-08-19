package com.kami.baritone.loot;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.util.math.Vec3d;

public final class LootBatch {
    private final List<LootCandidate> candidates;
    private final Vec3d miningOrigin;
    private final long startTick;
    private final Map<Item, Integer> initialInventory;

    public LootBatch(List<LootCandidate> candidates, Vec3d miningOrigin, long startTick, Map<Item, Integer> inventoryBefore) {
        this.candidates = List.copyOf(candidates);
        this.miningOrigin = miningOrigin;
        this.startTick = startTick;
        this.initialInventory = new HashMap<>(inventoryBefore);
    }

    public List<LootCandidate> getCandidates() {
        return this.candidates;
    }

    public Vec3d getMiningOrigin() {
        return this.miningOrigin;
    }

    public long getStartTick() {
        return this.startTick;
    }

    public int getInitialCount(Item item) {
        return this.initialInventory.getOrDefault(item, 0);
    }

    public boolean isFullyResolved() {
        return this.candidates.stream().noneMatch(LootCandidate::isPending);
    }

    public long getPickedUpCount() {
        return this.candidates.stream().filter(c -> c.getResolution() == LootCandidate.Resolution.PICKED_UP).count();
    }
}
