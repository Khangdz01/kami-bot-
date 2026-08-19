package com.kami.baritone.modules;

import com.kami.baritone.Categories;
import com.kami.baritone.core.KamiCoordinator;
import com.kami.baritone.core.KamiTask;
import com.kami.baritone.core.MiningSession;
import com.kami.baritone.loot.ItemLootPolicy;
import com.kami.baritone.loot.LootBatch;
import com.kami.baritone.loot.LootCandidate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.ItemListSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class KamiLoot extends Module {
    private enum State {
        OBSERVING,
        PAUSE_MINING,
        SELECT_GOAL,
        NAVIGATE,
        WAIT_PICKUP,
        RESUME_MINING
    }

    private final SettingGroup sgGeneral;
    private final SettingGroup sgBatch;
    private final SettingGroup sgTiming;
    private final SettingGroup sgFastLoot;

    private final Setting<Boolean> standaloneLoot;
    private final Setting<List<Item>> mustPickupItems;
    private final Setting<List<Item>> optionalItems;
    private final Setting<List<Item>> ignoredItems;

    private final Setting<Double> lootRadius;
    private final Setting<Double> batchRadius;
    private final Setting<Double> maxDetour;
    private final Setting<Integer> batchSize;

    private final Setting<Integer> settleDelay;
    private final Setting<Integer> lootTimeout;
    private final Setting<Integer> pickupWait;
    private final Setting<Integer> resumeDelay;

    private final Setting<Boolean> fastBatchLoot;
    private final Setting<Boolean> sprintLoot;
    private final Setting<Double> pickupRadius;
    private final Setting<Integer> fastSettleDelay;
    private final Setting<Integer> fastPickupWait;
    private final Setting<Integer> stuckTimeout;

    private final KamiCoordinator coordinator;
    private final Map<UUID, LootCandidate> trackedEntities;
    private final Set<UUID> visitedInBatch;

    private State state;
    private LootBatch currentBatch;
    private LootCandidate currentTarget;
    private BlockPos currentGoalPos;
    private boolean useExactGoal;
    private long tickCounter;
    private int rescanCooldown;
    private int waitTicks;
    private int navRetryTicks;
    private int navAttempts;
    private boolean navigating;
    private boolean batchTimedOut;
    private boolean wasStandalone;
    private Vec3d lastPlayerPos;
    private int stuckTicks;

    public KamiLoot(KamiCoordinator coordinator) {
        super(Categories.KAMI_BARITONE, "kami-loot", "Collects important mining drops in bounded batches.");
        this.sgGeneral = this.settings.getDefaultGroup();
        this.sgBatch = this.settings.createGroup("Batch");
        this.sgTiming = this.settings.createGroup("Timing");
        this.sgFastLoot = this.settings.createGroup("Fast Loot");

        this.standaloneLoot = this.sgGeneral.add(new BoolSetting.Builder()
                .name("standalone-loot")
                .description("Find and collect configured drops whenever Kami Loot is enabled, even without a mining session.")
                .defaultValue(false)
                .build());

        this.mustPickupItems = this.sgGeneral.add(new ItemListSetting.Builder()
                .name("must-pickup-items")
                .description("Items that always interrupt mining for pickup. Mining target drops are included automatically.")
                .build());

        this.optionalItems = this.sgGeneral.add(new ItemListSetting.Builder()
                .name("optional-items")
                .description("Items collected when they are close enough to the active mining route.")
                .build());

        this.ignoredItems = this.sgGeneral.add(new ItemListSetting.Builder()
                .name("ignored-items")
                .description("Items that are never collected. Ignore overrides all other policies.")
                .build());

        this.lootRadius = this.sgBatch.add(new DoubleSetting.Builder()
                .name("loot-radius")
                .description("Radius around the player used to discover dropped items.")
                .defaultValue(8.0)
                .range(1.0, 32.0)
                .sliderRange(1.0, 16.0)
                .build());

        this.batchRadius = this.sgBatch.add(new DoubleSetting.Builder()
                .name("batch-radius")
                .description("Maximum distance from the seed item for entities in the same loot batch.")
                .defaultValue(3.5)
                .range(1.0, 12.0)
                .sliderRange(1.0, 8.0)
                .build());

        this.maxDetour = this.sgBatch.add(new DoubleSetting.Builder()
                .name("max-detour")
                .description("Maximum distance from the mining interruption point to a loot candidate.")
                .defaultValue(12.0)
                .range(2.0, 48.0)
                .sliderRange(2.0, 24.0)
                .build());

        this.batchSize = this.sgBatch.add(new IntSetting.Builder()
                .name("batch-size")
                .description("Maximum number of item entities in one batch.")
                .defaultValue(16)
                .range(1, 64)
                .sliderRange(1, 32)
                .build());

        this.settleDelay = this.sgTiming.add(new IntSetting.Builder()
                .name("settle-delay")
                .description("Ticks an item must exist before it can enter a batch.")
                .defaultValue(10)
                .range(0, 60)
                .sliderRange(0, 40)
                .build());

        this.lootTimeout = this.sgTiming.add(new IntSetting.Builder()
                .name("loot-timeout")
                .description("Maximum ticks spent processing one batch.")
                .defaultValue(200)
                .range(40, 1200)
                .sliderRange(40, 600)
                .build());

        this.pickupWait = this.sgTiming.add(new IntSetting.Builder()
                .name("pickup-wait")
                .description("Ticks to wait near a batch before selecting another unresolved item.")
                .defaultValue(15)
                .range(2, 100)
                .sliderRange(2, 60)
                .build());

        this.resumeDelay = this.sgTiming.add(new IntSetting.Builder()
                .name("resume-delay")
                .description("Ticks to wait after a batch before Mining resumes or standalone Loot releases ownership.")
                .defaultValue(5)
                .range(0, 40)
                .sliderRange(0, 20)
                .build());

        this.fastBatchLoot = this.sgFastLoot.add(new BoolSetting.Builder()
                .name("fast-batch-loot")
                .description("Sweep through a loot batch with fewer paths and without waiting at every item entity.")
                .defaultValue(true)
                .build());

        this.sprintLoot = this.sgFastLoot.add(new BoolSetting.Builder()
                .name("sprint-loot")
                .description("Temporarily allow Baritone sprinting during Fast Batch Loot navigation.")
                .defaultValue(true)
                .visible(this.fastBatchLoot::get)
                .build());

        this.pickupRadius = this.sgFastLoot.add(new DoubleSetting.Builder()
                .name("pickup-radius")
                .description("Distance used to enter the short pickup verification state in Fast Batch Loot.")
                .defaultValue(1.5)
                .range(1.0, 2.5)
                .sliderRange(1.0, 2.0)
                .visible(this.fastBatchLoot::get)
                .build());

        this.fastSettleDelay = this.sgFastLoot.add(new IntSetting.Builder()
                .name("fast-settle-delay")
                .description("Maximum item settle delay used while Fast Batch Loot is enabled.")
                .defaultValue(3)
                .range(0, 20)
                .sliderRange(0, 10)
                .visible(this.fastBatchLoot::get)
                .build());

        this.fastPickupWait = this.sgFastLoot.add(new IntSetting.Builder()
                .name("fast-pickup-wait")
                .description("Ticks to verify pickup after a fast route reaches an unresolved item.")
                .defaultValue(3)
                .range(1, 20)
                .sliderRange(1, 10)
                .visible(this.fastBatchLoot::get)
                .build());

        this.stuckTimeout = this.sgFastLoot.add(new IntSetting.Builder()
                .name("stuck-timeout")
                .description("Ticks without player movement before the current fast loot path is cancelled.")
                .defaultValue(60)
                .range(20, 200)
                .sliderRange(20, 120)
                .visible(this.fastBatchLoot::get)
                .build());

        this.trackedEntities = new HashMap<>();
        this.visitedInBatch = new HashSet<>();
        this.state = State.OBSERVING;
        this.coordinator = coordinator;
    }

    @Override
    public void onActivate() {
        this.resetInternal(false);
    }

    @Override
    public void onDeactivate() {
        this.resetInternal(true);
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        this.tickCounter++;
        if (this.mc.player == null || this.mc.world == null) {
            if (this.coordinator.getCurrentTask() == KamiTask.LOOT) {
                this.coordinator.cancelMining();
            }
            this.resetInternal(false);
            return;
        }

        if (this.currentBatch != null && this.state != State.PAUSE_MINING && this.coordinator.getCurrentTask() != KamiTask.LOOT) {
            this.cleanupBatch();
            return;
        }

        if (this.currentBatch != null && !this.batchTimedOut && this.tickCounter - this.currentBatch.getStartTick() >= (long) this.lootTimeout.get()) {
            this.batchTimedOut = true;
            this.resolveRemaining(LootCandidate.Resolution.SKIPPED_OR_TIMEOUT);
            this.stopNavigation();
            this.state = State.RESUME_MINING;
            this.waitTicks = 0;
        }

        switch (this.state) {
            case OBSERVING -> this.tickObserving();
            case PAUSE_MINING -> this.tickPauseMining();
            case SELECT_GOAL -> this.tickSelectGoal();
            case NAVIGATE -> this.tickNavigate();
            case WAIT_PICKUP -> this.tickWaitPickup();
            case RESUME_MINING -> this.tickResumeMining();
        }
    }

    @Override
    public String getInfoString() {
        if (this.currentBatch == null) {
            return this.state.name().toLowerCase();
        }
        long pending = this.currentBatch.getCandidates().stream().filter(LootCandidate::isPending).count();
        return this.state.name().toLowerCase() + " " + pending + "/" + this.currentBatch.getCandidates().size();
    }

    private void tickObserving() {
        if (this.coordinator.getContext().isSellPending()) {
            this.trackedEntities.clear();
            return;
        }
        KamiTask currentTask = this.coordinator.getCurrentTask();
        boolean miningAvailable = currentTask == KamiTask.MINING && this.coordinator.getStatus() == MiningSession.Status.RUNNING;
        boolean standaloneAvailable = this.standaloneLoot.get() && currentTask == KamiTask.IDLE;

        if (!miningAvailable && !standaloneAvailable) {
            this.trackedEntities.clear();
            return;
        }

        if (this.rescanCooldown-- > 0) {
            return;
        }
        this.rescanCooldown = this.fastBatchLoot.get() ? 2 : 5;
        this.scanDroppedItems();

        LootBatch batch = this.createBatch();
        if (batch == null) {
            return;
        }

        this.wasStandalone = standaloneAvailable;
        this.currentBatch = batch;
        this.visitedInBatch.clear();
        this.batchTimedOut = false;
        this.state = State.PAUSE_MINING;
        this.waitTicks = 0;
    }

    private void scanDroppedItems() {
        double radius = this.lootRadius.get();
        List<ItemEntity> entities = this.mc.world.getEntitiesByClass(
                ItemEntity.class,
                this.mc.player.getBoundingBox().expand(radius),
                e -> e.isAlive() && !e.cannotPickup() && !e.getStack().isEmpty()
        );

        Set<UUID> seen = new HashSet<>();
        for (ItemEntity entity : entities) {
            ItemLootPolicy policy = this.evaluatePolicy(entity.getStack().getItem());
            UUID id = entity.getUuid();
            seen.add(id);

            if (policy == ItemLootPolicy.IGNORED) {
                this.trackedEntities.remove(id);
                continue;
            }

            this.trackedEntities.compute(id, (uuid, current) -> {
                if (current == null) {
                    return new LootCandidate(entity, policy, this.tickCounter);
                }
                current.update(entity, policy, this.tickCounter);
                return current;
            });
        }

        this.trackedEntities.entrySet().removeIf(entry -> !seen.contains(entry.getKey()) && this.tickCounter - entry.getValue().getLastSeenTick() > 10L);
    }

    private LootBatch createBatch() {
        Vec3d origin = this.getPlayerPos();
        int effectiveSettleDelay = this.fastBatchLoot.get() ? Math.min(this.settleDelay.get(), this.fastSettleDelay.get()) : this.settleDelay.get();

        List<LootCandidate> eligible = this.trackedEntities.values().stream()
                .filter(LootCandidate::isPending)
                .filter(c -> this.tickCounter - c.getDiscoveredTick() >= (long) effectiveSettleDelay)
                .filter(c -> c.getPosition().squaredDistanceTo(origin) <= this.square(this.maxDetour.get()))
                .sorted(Comparator.<LootCandidate>comparingInt(c -> c.getPolicy() == ItemLootPolicy.MUST_PICKUP ? 0 : 1)
                        .thenComparingDouble(c -> c.getPosition().squaredDistanceTo(origin)))
                .toList();

        if (eligible.isEmpty()) {
            return null;
        }

        LootCandidate seed = eligible.get(0);
        double radiusSq = this.square(this.batchRadius.get());
        List<LootCandidate> batchCandidates = eligible.stream()
                .filter(c -> c.getPosition().squaredDistanceTo(seed.getPosition()) <= radiusSq)
                .limit(this.batchSize.get())
                .toList();

        if (batchCandidates.isEmpty()) {
            return null;
        }

        Map<Item, Integer> inventoryBefore = new HashMap<>();
        for (LootCandidate c : batchCandidates) {
            inventoryBefore.putIfAbsent(c.getItem(), this.countItemInInventory(c.getItem()));
        }

        return new LootBatch(batchCandidates, origin, this.tickCounter, inventoryBefore);
    }

    private void tickPauseMining() {
        boolean started = this.wasStandalone ? this.coordinator.beginStandaloneLoot() : this.coordinator.beginLoot();
        if (!started) {
            this.cleanupBatch();
            return;
        }
        this.info("%s loot batch started: %d item entities.", this.wasStandalone ? "Standalone" : "Mining", this.currentBatch.getCandidates().size());
        this.state = State.SELECT_GOAL;
        this.waitTicks = 0;
    }

    private void tickSelectGoal() {
        this.updateBatchStatus();
        if (this.currentBatch.isFullyResolved()) {
            this.stopNavigation();
            this.state = State.RESUME_MINING;
            this.waitTicks = 0;
            return;
        }

        Comparator<LootCandidate> distanceOrder = Comparator.comparingDouble(c -> c.getPosition().squaredDistanceTo(this.getPlayerPos()));
        if (this.fastBatchLoot.get()) {
            distanceOrder = distanceOrder.reversed();
        }

        this.currentTarget = this.currentBatch.getCandidates().stream()
                .filter(LootCandidate::isPending)
                .filter(c -> !this.visitedInBatch.contains(c.getEntityId()))
                .filter(c -> c.getPosition().squaredDistanceTo(this.currentBatch.getMiningOrigin()) <= this.square(this.maxDetour.get()))
                .min(distanceOrder)
                .orElse(null);

        if (this.currentTarget == null) {
            this.resolveRemaining(LootCandidate.Resolution.SKIPPED_OR_TIMEOUT);
            this.state = State.RESUME_MINING;
            this.waitTicks = 0;
            return;
        }

        this.currentGoalPos = BlockPos.ofFloored(this.currentTarget.getPosition());
        if (!this.mc.world.getBlockState(this.currentGoalPos).isAir()) {
            this.currentTarget.setResolution(LootCandidate.Resolution.SKIPPED_OR_TIMEOUT);
            this.state = State.SELECT_GOAL;
            return;
        }

        this.useExactGoal = !this.fastBatchLoot.get() && this.isSafeStandPos(this.currentGoalPos);
        this.visitedInBatch.add(this.currentTarget.getEntityId());
        this.navigating = false;
        this.navRetryTicks = 0;
        this.navAttempts = 0;
        this.lastPlayerPos = this.getPlayerPos();
        this.stuckTicks = 0;
        this.state = State.NAVIGATE;
    }

    private void tickNavigate() {
        this.updateBatchStatus();
        if (this.currentBatch.isFullyResolved()) {
            this.stopNavigation();
            this.state = State.RESUME_MINING;
            this.waitTicks = 0;
            return;
        }

        if (this.currentTarget != null && !this.currentTarget.isPending()) {
            this.stopNavigation();
            this.state = State.SELECT_GOAL;
            this.waitTicks = 0;
            return;
        }

        if (!this.fastBatchLoot.get() && this.isPlayerNearAnyCandidate()) {
            this.stopNavigation();
            this.navigating = false;
            this.state = State.WAIT_PICKUP;
            this.waitTicks = 0;
            return;
        }

        if (!this.navigating) {
            if (this.fastBatchLoot.get() && this.sprintLoot.get()) {
                this.coordinator.getNavigationService().enableSprint();
            }
            if (this.coordinator.navigateForLoot(this.currentGoalPos, this.useExactGoal)) {
                this.navigating = true;
                this.navRetryTicks = 0;
                this.lastPlayerPos = this.getPlayerPos();
                this.stuckTicks = 0;
            } else if (++this.navAttempts >= 3) {
                this.currentTarget.setResolution(LootCandidate.Resolution.SKIPPED_OR_TIMEOUT);
                this.stopNavigation();
                this.state = State.SELECT_GOAL;
            }
            return;
        }

        if (this.coordinator.getNavigationService().isPathing()) {
            this.navRetryTicks = 0;
            if (this.fastBatchLoot.get() && !this.checkMovementProgress()) {
                this.stopNavigation();
                this.navigating = false;
                if (++this.navAttempts >= 3) {
                    this.currentTarget.setResolution(LootCandidate.Resolution.SKIPPED_OR_TIMEOUT);
                    this.state = State.SELECT_GOAL;
                }
            }
            return;
        }

        if (this.fastBatchLoot.get() && this.isPlayerNearAnyCandidate()) {
            this.stopNavigation();
            this.state = State.WAIT_PICKUP;
            this.waitTicks = 0;
            return;
        }

        int retryDelay = this.fastBatchLoot.get() ? 5 : 20;
        if (++this.navRetryTicks < retryDelay) {
            return;
        }

        this.navRetryTicks = 0;
        this.navigating = false;
        if (++this.navAttempts >= 3) {
            this.currentTarget.setResolution(LootCandidate.Resolution.SKIPPED_OR_TIMEOUT);
            this.stopNavigation();
            this.state = State.SELECT_GOAL;
        }
    }

    private void tickWaitPickup() {
        this.updateBatchStatus();
        if (this.currentBatch.isFullyResolved()) {
            this.state = State.RESUME_MINING;
            this.waitTicks = 0;
            return;
        }

        int wait = this.fastBatchLoot.get() ? Math.min(this.pickupWait.get(), this.fastPickupWait.get()) : this.pickupWait.get();
        if (++this.waitTicks < wait) {
            return;
        }
        this.waitTicks = 0;
        this.state = State.SELECT_GOAL;
    }

    private void updateBatchStatus() {
        Map<UUID, ItemEntity> liveEntities = this.findLiveItemEntities();
        Map<Item, Integer> availableDelta = new HashMap<>();

        for (LootCandidate c : this.currentBatch.getCandidates()) {
            availableDelta.putIfAbsent(c.getItem(), Math.max(0, this.countItemInInventory(c.getItem()) - this.currentBatch.getInitialCount(c.getItem())));
        }

        for (LootCandidate c : this.currentBatch.getCandidates()) {
            if (c.getResolution() == LootCandidate.Resolution.PICKED_UP) {
                availableDelta.computeIfPresent(c.getItem(), (item, available) -> Math.max(0, available - c.getCount()));
            }
        }

        for (LootCandidate c : this.currentBatch.getCandidates()) {
            if (!c.isPending()) {
                continue;
            }
            int available = availableDelta.getOrDefault(c.getItem(), 0);
            if (available >= c.getCount()) {
                c.setResolution(LootCandidate.Resolution.PICKED_UP);
                availableDelta.put(c.getItem(), Math.max(0, available - c.getCount()));
                continue;
            }

            ItemEntity entity = liveEntities.get(c.getEntityId());
            if (entity != null) {
                c.update(entity, c.getPolicy(), this.tickCounter);
                continue;
            }

            if (c.incrementMissingFrames() >= 5) {
                c.setResolution(LootCandidate.Resolution.DESPAWNED_OR_LOST);
            }
        }
    }

    private Map<UUID, ItemEntity> findLiveItemEntities() {
        Map<UUID, ItemEntity> entities = new HashMap<>();
        for (Entity entity : this.mc.world.getEntities()) {
            if (entity instanceof ItemEntity itemEntity && itemEntity.isAlive() && !itemEntity.cannotPickup()) {
                entities.put(itemEntity.getUuid(), itemEntity);
            }
        }
        return entities;
    }

    private boolean isPlayerNearAnyCandidate() {
        Vec3d playerPos = this.getPlayerPos();
        double rangeSq = this.fastBatchLoot.get() ? this.square(this.pickupRadius.get()) : 1.0;
        return this.currentBatch.getCandidates().stream().filter(LootCandidate::isPending).anyMatch(c -> c.getPosition().squaredDistanceTo(playerPos) <= rangeSq);
    }

    private boolean checkMovementProgress() {
        Vec3d current = this.getPlayerPos();
        if (this.lastPlayerPos == null || current.squaredDistanceTo(this.lastPlayerPos) >= 0.04) {
            this.lastPlayerPos = current;
            this.stuckTicks = 0;
            return true;
        }
        return ++this.stuckTicks < this.stuckTimeout.get();
    }

    private void stopNavigation() {
        this.coordinator.getNavigationService().stop();
        this.coordinator.getNavigationService().restoreSprint();
        this.navigating = false;
        this.lastPlayerPos = null;
        this.stuckTicks = 0;
    }

    private void tickResumeMining() {
        if (this.waitTicks++ < this.resumeDelay.get()) {
            return;
        }

        long pickedUp = this.currentBatch == null ? 0 : this.currentBatch.getPickedUpCount();
        if (this.coordinator.getCurrentTask() == KamiTask.LOOT && !this.coordinator.finishLoot()) {
            this.warning("Loot finished, but task ownership could not be released.");
        }

        if (this.batchTimedOut) {
            this.warning("Loot batch timed out; resolved %d confirmed pickups.", pickedUp);
        } else {
            this.info("Loot batch finished: %d confirmed pickups.", pickedUp);
        }
        this.cleanupBatch();
    }

    private ItemLootPolicy evaluatePolicy(Item item) {
        if (this.ignoredItems.get().contains(item)) {
            return ItemLootPolicy.IGNORED;
        }
        if (this.mustPickupItems.get().contains(item) || this.isMiningTargetDrop(item)) {
            return ItemLootPolicy.MUST_PICKUP;
        }
        if (this.optionalItems.get().contains(item)) {
            return ItemLootPolicy.OPTIONAL;
        }
        return ItemLootPolicy.IGNORED;
    }

    private boolean isMiningTargetDrop(Item item) {
        MiningSession session = this.coordinator.getContext().getMiningSession();
        if (session == null) {
            return false;
        }
        for (Block block : session.getTargetBlocks()) {
            Item drop = block.asItem();
            if (drop != Items.AIR && drop == item) {
                return true;
            }
        }
        return false;
    }

    private int countItemInInventory(Item item) {
        int count = 0;
        for (int slot = 0; slot < this.mc.player.getInventory().size(); slot++) {
            if (this.mc.player.getInventory().getStack(slot).isOf(item)) {
                count += this.mc.player.getInventory().getStack(slot).getCount();
            }
        }
        return count;
    }

    private boolean isSafeStandPos(BlockPos feet) {
        if (!this.mc.world.getBlockState(feet).isAir() || !this.mc.world.getBlockState(feet.up()).isAir()) {
            return false;
        }
        BlockPos floor = feet.down();
        return !this.mc.world.getBlockState(floor).isAir() && this.mc.world.getBlockState(floor).isSolidBlock(this.mc.world, floor);
    }

    private void resolveRemaining(LootCandidate.Resolution resolution) {
        if (this.currentBatch == null) {
            return;
        }
        for (LootCandidate candidate : this.currentBatch.getCandidates()) {
            if (candidate.isPending()) {
                candidate.setResolution(resolution);
            }
        }
    }

    private void resetInternal(boolean resumeMining) {
        if (resumeMining && this.coordinator.getCurrentTask() == KamiTask.LOOT) {
            this.coordinator.finishLoot();
        }
        this.trackedEntities.clear();
        this.tickCounter = 0;
        this.rescanCooldown = 0;
        this.cleanupBatch();
    }

    private void cleanupBatch() {
        if (this.coordinator.getCurrentTask() == KamiTask.LOOT) {
            this.stopNavigation();
        } else {
            this.coordinator.getNavigationService().restoreSprint();
        }
        this.currentBatch = null;
        this.currentTarget = null;
        this.currentGoalPos = null;
        this.useExactGoal = false;
        this.visitedInBatch.clear();
        this.state = State.OBSERVING;
        this.waitTicks = 0;
        this.navRetryTicks = 0;
        this.navAttempts = 0;
        this.navigating = false;
        this.batchTimedOut = false;
        this.wasStandalone = false;
        this.lastPlayerPos = null;
        this.stuckTicks = 0;
    }

    private double square(double val) {
        return val * val;
    }

    private Vec3d getPlayerPos() {
        return new Vec3d(this.mc.player.getX(), this.mc.player.getY(), this.mc.player.getZ());
    }
}
