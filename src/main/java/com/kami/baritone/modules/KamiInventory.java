package com.kami.baritone.modules;

import com.kami.baritone.Categories;
import com.kami.baritone.bridge.InventoryHelper;
import com.kami.baritone.bridge.ManagedBotBridge;
import com.kami.baritone.core.KamiCoordinator;
import com.kami.baritone.core.KamiTask;
import java.util.List;
import java.util.UUID;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.ItemListSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.item.Item;

public final class KamiInventory extends Module {
    public enum SellMode {
        Order,
        SellGUI
    }

    private enum State {
        MONITOR,
        WAIT_LOOT,
        START_ORDER,
        WAIT_ORDER,
        START_SELL_GUI,
        WAIT_SELL_GUI,
        VERIFY,
        RESUME,
        COOLDOWN
    }

    private final SettingGroup sgGeneral;
    private final SettingGroup sgPolicy;
    private final SettingGroup sgSafety;

    private final Setting<Boolean> autoSell;
    private final Setting<SellMode> sellMode;
    private final Setting<Integer> sellWhenFreeSlots;
    private final Setting<Integer> resumeWhenFreeSlots;
    private final Setting<List<Item>> orderItems;
    private final Setting<List<Item>> keepItems;
    private final Setting<Boolean> sellOrderLeftovers;
    private final Setting<Boolean> autoProtectImportantItems;
    private final Setting<Integer> executorTimeout;
    private final Setting<Integer> cleanupGrace;
    private final Setting<Integer> retryCooldown;
    private final Setting<Boolean> chatFeedback;

    private final KamiCoordinator coordinator;
    private final InventoryHelper inventoryHelper;
    private final ManagedBotBridge botBridge;

    private State state;
    private ManagedBotBridge.BotType currentExecutor;
    private String currentRunId;
    private int stateTicks;
    private int cooldownTicks;
    private boolean timeoutTriggered;

    public KamiInventory(KamiCoordinator coordinator) {
        super(Categories.KAMI_BARITONE, "kami-inventory", "Pauses work and coordinates managed Order or Sell GUI cleanup.");
        this.sgGeneral = this.settings.getDefaultGroup();
        this.sgPolicy = this.settings.createGroup("Policy");
        this.sgSafety = this.settings.createGroup("Safety");

        this.autoSell = this.sgGeneral.add(new BoolSetting.Builder()
                .name("auto-sell")
                .description("Automatically release inventory space through managed Order and Sell GUI runs.")
                .defaultValue(true)
                .build());

        this.sellMode = this.sgGeneral.add(new EnumSetting.Builder<SellMode>()
                .name("sell-mode")
                .description("Order runs KamiOrderBot before Sell GUI cleanup; SellGUI skips Order.")
                .defaultValue(SellMode.Order)
                .build());

        this.sellWhenFreeSlots = this.sgGeneral.add(new IntSetting.Builder()
                .name("sell-when-free-slots")
                .description("Start selling when the 36-slot main inventory has this many free slots or fewer.")
                .defaultValue(1)
                .range(0, 35)
                .sliderRange(0, 10)
                .build());

        this.resumeWhenFreeSlots = this.sgGeneral.add(new IntSetting.Builder()
                .name("resume-when-free-slots")
                .description("Desired number of free slots before Mining resumes.")
                .defaultValue(10)
                .range(1, 36)
                .sliderRange(1, 20)
                .build());

        this.orderItems = this.sgPolicy.add(new ItemListSetting.Builder()
                .name("order-items")
                .description("Items handled by the configured KamiOrderBot target and optionally protected from Sell GUI fallback.")
                .build());

        this.keepItems = this.sgPolicy.add(new ItemListSetting.Builder()
                .name("keep-items")
                .description("Items Kami Inventory never sends to the Sell GUI.")
                .build());

        this.sellOrderLeftovers = this.sgPolicy.add(new BoolSetting.Builder()
                .name("sell-order-leftovers")
                .description("Send remaining order items to the Sell GUI after the managed Order run finishes.")
                .defaultValue(true)
                .visible(() -> this.sellMode.get() == SellMode.Order)
                .build());

        this.autoProtectImportantItems = this.sgPolicy.add(new BoolSetting.Builder()
                .name("auto-protect-important-items")
                .description("Protect damageable, enchanted, named, custom-data, container, spawner, and Ender Chest items.")
                .defaultValue(true)
                .build());

        this.executorTimeout = this.sgSafety.add(new IntSetting.Builder()
                .name("executor-timeout")
                .description("Maximum ticks allowed for each managed Order or Sell GUI run.")
                .defaultValue(1200)
                .range(100, 12000)
                .sliderRange(200, 2400)
                .build());

        this.cleanupGrace = this.sgSafety.add(new IntSetting.Builder()
                .name("cleanup-grace")
                .description("Ticks allowed for a managed bot to deactivate after cancellation.")
                .defaultValue(40)
                .range(5, 200)
                .sliderRange(5, 100)
                .build());

        this.retryCooldown = this.sgSafety.add(new IntSetting.Builder()
                .name("retry-cooldown")
                .description("Ticks before another inventory sell cycle may start.")
                .defaultValue(200)
                .range(20, 2400)
                .sliderRange(20, 600)
                .build());

        this.chatFeedback = this.sgSafety.add(new BoolSetting.Builder()
                .name("chat-feedback")
                .description("Report managed sell transitions and failures in chat.")
                .defaultValue(true)
                .build());

        this.inventoryHelper = new InventoryHelper();
        this.botBridge = new ManagedBotBridge();
        this.state = State.MONITOR;
        this.coordinator = coordinator;
    }

    @Override
    public void onActivate() {
        this.resetState();
    }

    @Override
    public void onDeactivate() {
        this.abortActiveRun();
        this.coordinator.clearSellRequest();
        if (this.coordinator.getCurrentTask() == KamiTask.SELL) {
            this.coordinator.finishSell();
        }
        this.resetState();
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (this.mc.player == null || this.mc.world == null) {
            this.abortActiveRun();
            this.coordinator.clearSellRequest();
            if (this.coordinator.getCurrentTask() == KamiTask.SELL) {
                this.coordinator.finishSell();
            }
            this.resetState();
            return;
        }

        if (this.state != State.MONITOR && this.state != State.WAIT_LOOT && this.state != State.COOLDOWN && this.coordinator.getCurrentTask() != KamiTask.SELL) {
            this.abortActiveRun();
            this.resetState();
            return;
        }

        switch (this.state) {
            case MONITOR -> this.tickMonitor();
            case WAIT_LOOT -> this.tickWaitLoot();
            case START_ORDER -> this.tickStartOrder();
            case WAIT_ORDER -> this.tickWaitBot(ManagedBotBridge.BotType.ORDER_BOT, State.START_SELL_GUI);
            case START_SELL_GUI -> this.tickStartSellGUI();
            case WAIT_SELL_GUI -> this.tickWaitBot(ManagedBotBridge.BotType.SELL_BOT, State.VERIFY);
            case VERIFY -> this.tickVerify();
            case RESUME -> this.tickResume();
            case COOLDOWN -> this.tickCooldown();
        }
    }

    @Override
    public String getInfoString() {
        int free = this.mc.player == null ? 0 : this.inventoryHelper.getFreeSlotCount(this.mc.player);
        return this.state.name().toLowerCase() + " " + free + " free";
    }

    private void tickMonitor() {
        if (!this.autoSell.get() || this.inventoryHelper.getFreeSlotCount(this.mc.player) > this.sellWhenFreeSlots.get()) {
            return;
        }
        this.coordinator.requestSell();
        this.state = State.WAIT_LOOT;
        this.stateTicks = 0;
        this.logInfo("Inventory has %d free slot(s); requesting Sell ownership.", this.inventoryHelper.getFreeSlotCount(this.mc.player));
    }

    private void tickWaitLoot() {
        this.stateTicks++;
        if (this.coordinator.getCurrentTask() == KamiTask.LOOT) {
            return;
        }
        if (!this.coordinator.beginSell()) {
            return;
        }
        this.state = this.sellMode.get() == SellMode.Order ? State.START_ORDER : State.START_SELL_GUI;
        this.stateTicks = 0;
    }

    private void tickStartOrder() {
        if (!this.botBridge.isBotAvailable(ManagedBotBridge.BotType.ORDER_BOT)) {
            this.logWarning("KamiOrderBot unavailable; continuing with Sell GUI cleanup.");
            this.state = State.START_SELL_GUI;
            return;
        }
        if (this.botBridge.isBotActive(ManagedBotBridge.BotType.ORDER_BOT)) {
            this.logWarning("KamiOrderBot is already active and was not started by Kami Inventory; Sell cycle aborted safely.");
            this.state = State.VERIFY;
            return;
        }
        this.setupRun(ManagedBotBridge.BotType.ORDER_BOT);
        if (!this.botBridge.startOrderRun(this.currentRunId)) {
            this.logWarning("Managed Order could not start: %s", this.botBridge.getLastErrorMessage());
            this.clearRun();
            this.state = State.START_SELL_GUI;
            return;
        }
        this.state = State.WAIT_ORDER;
    }

    private void tickStartSellGUI() {
        List<String> itemIds = this.inventoryHelper.getSellableItemIds(
                this.mc.player,
                this.keepItems.get(),
                this.orderItems.get(),
                this.sellMode.get() != SellMode.Order || this.sellOrderLeftovers.get(),
                this.autoProtectImportantItems.get()
        );

        if (itemIds.isEmpty()) {
            this.state = State.VERIFY;
            return;
        }
        if (!this.botBridge.isBotAvailable(ManagedBotBridge.BotType.SELL_BOT)) {
            this.logWarning("KamiSellBot unavailable; cleanup cannot continue.");
            this.state = State.VERIFY;
            return;
        }
        if (this.botBridge.isBotActive(ManagedBotBridge.BotType.SELL_BOT)) {
            this.logWarning("KamiSellBot is already active and was not started by Kami Inventory; Sell cycle aborted safely.");
            this.state = State.VERIFY;
            return;
        }
        this.setupRun(ManagedBotBridge.BotType.SELL_BOT);
        if (!this.botBridge.startSellRun(this.currentRunId, itemIds)) {
            this.logWarning("Managed Sell GUI could not start: %s", this.botBridge.getLastErrorMessage());
            this.clearRun();
            this.state = State.VERIFY;
            return;
        }
        this.state = State.WAIT_SELL_GUI;
    }

    private void tickWaitBot(ManagedBotBridge.BotType executor, State nextState) {
        this.stateTicks++;
        ManagedBotBridge.BotStatus status = this.botBridge.getManagedStatus(executor, this.currentRunId);
        boolean active = this.botBridge.isBotActive(executor);

        if (status.isFinished() && !active) {
            if (status != ManagedBotBridge.BotStatus.COMPLETED) {
                this.logWarning("%s ended with %s: %s", executor, status, this.botBridge.getManagedFailure(executor, this.currentRunId));
            }
            this.clearRun();
            this.state = nextState;
            this.stateTicks = 0;
            return;
        }

        if (!this.timeoutTriggered && this.stateTicks >= this.executorTimeout.get()) {
            this.timeoutTriggered = true;
            this.stateTicks = 0;
            this.botBridge.cancelManagedRun(executor, this.currentRunId);
            this.logWarning("%s timed out; managed cancellation requested.", executor);
            return;
        }

        if (this.timeoutTriggered && this.stateTicks >= this.cleanupGrace.get()) {
            this.botBridge.ensureBotDeactivated(executor, this.currentRunId);
            this.clearRun();
            this.state = nextState;
            this.stateTicks = 0;
        }
    }

    private void tickVerify() {
        int free = this.inventoryHelper.getFreeSlotCount(this.mc.player);
        int target = Math.max(this.sellWhenFreeSlots.get() + 1, this.resumeWhenFreeSlots.get());
        if (free < target) {
            this.logWarning("Sell cleanup ended with %d free slot(s); desired resume target is %d.", free, target);
        } else {
            this.logInfo("Sell cleanup completed with %d free slot(s).", free);
        }
        this.state = State.RESUME;
    }

    private void tickResume() {
        boolean resumed = this.coordinator.finishSell();
        if (!resumed) {
            this.logWarning("Sell ownership was released, but the previous Mining session could not resume.");
        }
        this.state = State.COOLDOWN;
        this.cooldownTicks = this.retryCooldown.get();
    }

    private void tickCooldown() {
        if (this.cooldownTicks-- > 0) {
            return;
        }
        this.state = State.MONITOR;
    }

    private void setupRun(ManagedBotBridge.BotType executor) {
        this.currentExecutor = executor;
        this.currentRunId = "kami-inventory-" + UUID.randomUUID();
        this.stateTicks = 0;
        this.timeoutTriggered = false;
    }

    private void clearRun() {
        this.currentExecutor = null;
        this.currentRunId = null;
        this.timeoutTriggered = false;
    }

    private void abortActiveRun() {
        if (this.currentExecutor == null || this.currentRunId == null) {
            return;
        }
        this.botBridge.cancelManagedRun(this.currentExecutor, this.currentRunId);
        if (this.botBridge.isBotActive(this.currentExecutor)) {
            this.botBridge.ensureBotDeactivated(this.currentExecutor, this.currentRunId);
        }
        this.clearRun();
    }

    private void resetState() {
        this.state = State.MONITOR;
        this.currentExecutor = null;
        this.currentRunId = null;
        this.stateTicks = 0;
        this.cooldownTicks = 0;
        this.timeoutTriggered = false;
    }

    private void logInfo(String message, Object... args) {
        if (this.chatFeedback.get()) {
            this.info(message, args);
        }
    }

    private void logWarning(String message, Object... args) {
        if (this.chatFeedback.get()) {
            this.warning(message, args);
        }
    }
}
