package com.kami.baritone.loot;

import java.util.UUID;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.util.math.Vec3d;

public final class LootCandidate {
    public enum Resolution {
        PENDING,
        PICKED_UP,
        DESPAWNED_OR_LOST,
        SKIPPED_OR_TIMEOUT;

        public boolean isResolved() {
            return this != PENDING;
        }
    }

    private final UUID entityId;
    private final Item item;
    private final long discoveredTick;
    private ItemLootPolicy policy;
    private Vec3d position;
    private int count;
    private long lastSeenTick;
    private int missingFrames;
    private Resolution resolution = Resolution.PENDING;

    public LootCandidate(ItemEntity entity, ItemLootPolicy policy, long tick) {
        this.entityId = entity.getUuid();
        this.item = entity.getStack().getItem();
        this.discoveredTick = tick;
        this.update(entity, policy, tick);
    }

    public void update(ItemEntity entity, ItemLootPolicy policy, long tick) {
        this.policy = policy;
        this.position = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
        this.count = entity.getStack().getCount();
        this.lastSeenTick = tick;
        this.missingFrames = 0;
    }

    public UUID getEntityId() {
        return this.entityId;
    }

    public Item getItem() {
        return this.item;
    }

    public ItemLootPolicy getPolicy() {
        return this.policy;
    }

    public Vec3d getPosition() {
        return this.position;
    }

    public int getCount() {
        return this.count;
    }

    public long getDiscoveredTick() {
        return this.discoveredTick;
    }

    public long getLastSeenTick() {
        return this.lastSeenTick;
    }

    public int incrementMissingFrames() {
        return ++this.missingFrames;
    }

    public Resolution getResolution() {
        return this.resolution;
    }

    public boolean isPending() {
        return this.resolution == Resolution.PENDING;
    }

    public void setResolution(Resolution resolution) {
        this.resolution = resolution;
    }
}
