package com.kami.baritone.bridge;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import meteordevelopment.meteorclient.pathing.BaritoneUtils;
import meteordevelopment.meteorclient.pathing.IPathManager;
import meteordevelopment.meteorclient.pathing.PathManagers;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;

public final class BaritoneDriver {
    private Object allowSprintSetting;
    private Boolean originalAllowSprint;
    private Object allowPlaceSetting;
    private Boolean originalAllowPlace;
    private Object allowParkourPlaceSetting;
    private Boolean originalAllowParkourPlace;
    private Object throwawayItemsSetting;
    private Object originalThrowawayItems;
    private Object placementPenaltySetting;
    private Double originalPlacementPenalty;

    public record SelectionBounds(BlockPos min, BlockPos max, BlockPos pos1, BlockPos pos2) {
        public BlockPos d() { return min; }
        public BlockPos c() { return max; }
        public BlockPos e() { return pos1; }
        public BlockPos f() { return pos2; }
    }

    public boolean isBaritoneAvailable() {
        IPathManager manager = this.getPathManager();
        return BaritoneUtils.IS_AVAILABLE && manager != null && !"none".equalsIgnoreCase(manager.getName());
    }

    public boolean d() {
        return this.isBaritoneAvailable();
    }

    public boolean mineBlocks(List<Block> targets) {
        if (this.isBaritoneAvailable() && targets != null && !targets.isEmpty()) {
            try {
                this.getPathManager().mine(targets.toArray(Block[]::new));
                return true;
            } catch (RuntimeException ignored) {
                return false;
            }
        }
        return false;
    }

    public boolean moveTo(BlockPos target) {
        if (this.isBaritoneAvailable() && target != null) {
            try {
                this.getPathManager().moveTo(target);
                return true;
            } catch (RuntimeException ignored) {
                return false;
            }
        }
        return false;
    }

    public boolean moveToExactGoal(BlockPos target) {
        if (!this.isBaritoneAvailable() || target == null) {
            return false;
        }
        try {
            Class<?> apiClass = Class.forName("baritone.api.BaritoneAPI");
            Object provider = apiClass.getMethod("getProvider").invoke(null);
            Object baritone = this.resolveBaritoneInstance(provider);
            if (baritone == null) {
                return false;
            }
            Class<?> goalClass = Class.forName("baritone.api.pathing.goals.Goal");
            Class<?> goalBlockClass = Class.forName("baritone.api.pathing.goals.GoalBlock");
            Object goal = goalBlockClass.getConstructor(BlockPos.class).newInstance(target);
            Object customGoalProcess = baritone.getClass().getMethod("getCustomGoalProcess").invoke(baritone);
            customGoalProcess.getClass().getMethod("setGoalAndPath", goalClass).invoke(customGoalProcess, goal);
            return true;
        } catch (RuntimeException | ReflectiveOperationException ignored) {
            return false;
        }
    }

    public Optional<SelectionBounds> getActiveSelectionBounds() {
        try {
            Class<?> apiClass = Class.forName("baritone.api.BaritoneAPI");
            Object provider = apiClass.getMethod("getProvider").invoke(null);
            Object baritone = this.resolveBaritoneInstance(provider);
            if (baritone == null) {
                return Optional.empty();
            }
            Object selectionManager = baritone.getClass().getMethod("getSelectionManager").invoke(baritone);
            Object selection = this.resolveActiveSelection(selectionManager);
            if (selection == null) {
                return Optional.empty();
            }
            BlockPos min = this.castBlockPos(selection.getClass().getMethod("min").invoke(selection));
            BlockPos max = this.castBlockPos(selection.getClass().getMethod("max").invoke(selection));
            BlockPos pos1 = this.castBlockPos(selection.getClass().getMethod("pos1").invoke(selection));
            BlockPos pos2 = this.castBlockPos(selection.getClass().getMethod("pos2").invoke(selection));
            if (min != null && max != null && pos1 != null && pos2 != null) {
                return Optional.of(new SelectionBounds(min, max, pos1, pos2));
            }
            return Optional.empty();
        } catch (RuntimeException | ReflectiveOperationException ignored) {
            return Optional.empty();
        }
    }

    private Object resolveBaritoneInstance(Object provider) throws ReflectiveOperationException {
        MinecraftClient client = MinecraftClient.getInstance();
        try {
            return provider.getClass().getMethod("getBaritoneForMinecraft", MinecraftClient.class).invoke(provider, client);
        } catch (NoSuchMethodException ignored) {
            return provider.getClass().getMethod("getPrimaryBaritone").invoke(provider);
        }
    }

    private Object resolveActiveSelection(Object selectionManager) throws ReflectiveOperationException {
        Object selections = selectionManager.getClass().getMethod("getSelections").invoke(selectionManager);
        if (selections != null && Array.getLength(selections) > 0) {
            return Array.get(selections, Array.getLength(selections) - 1);
        }
        return selectionManager.getClass().getMethod("getLastSelection").invoke(selectionManager);
    }

    public boolean pausePathing() {
        return this.executeAction(IPathManager::pause);
    }

    public boolean resumePathing() {
        return this.executeAction(IPathManager::resume);
    }

    public boolean stopPathing() {
        return this.executeAction(IPathManager::stop);
    }

    public boolean isPathing() {
        IPathManager manager = this.getPathManager();
        return manager != null && manager.isPathing();
    }

    public String getPathManagerName() {
        IPathManager manager = this.getPathManager();
        return manager == null ? "unavailable" : manager.getName();
    }

    public boolean enableSprinting() {
        try {
            Object settings = Class.forName("baritone.api.BaritoneAPI").getMethod("getSettings").invoke(null);
            Object setting = settings.getClass().getField("allowSprint").get(settings);
            Field valueField = setting.getClass().getField("value");
            if (this.originalAllowSprint == null) {
                this.originalAllowSprint = (Boolean) valueField.get(setting);
                this.allowSprintSetting = setting;
            }
            valueField.set(setting, true);
            return true;
        } catch (RuntimeException | ReflectiveOperationException ignored) {
            return false;
        }
    }

    public void restoreSprinting() {
        if (this.allowSprintSetting != null && this.originalAllowSprint != null) {
            try {
                this.allowSprintSetting.getClass().getField("value").set(this.allowSprintSetting, this.originalAllowSprint);
            } catch (RuntimeException | ReflectiveOperationException ignored) {
            } finally {
                this.allowSprintSetting = null;
                this.originalAllowSprint = null;
            }
        }
    }

    public boolean configureSupportBlockPlacement(List<Block> supportBlocks) {
        if (supportBlocks == null || supportBlocks.isEmpty()) {
            return false;
        }
        List<Item> supportItems = new ArrayList<>();
        for (Block block : supportBlocks) {
            if (block != null && block.asItem() != Items.AIR && !supportItems.contains(block.asItem())) {
                supportItems.add(block.asItem());
            }
        }
        if (supportItems.isEmpty()) {
            return false;
        }
        try {
            Object settings = Class.forName("baritone.api.BaritoneAPI").getMethod("getSettings").invoke(null);
            this.allowPlaceSetting = this.resolveSetting(settings, "allowPlace", this.allowPlaceSetting);
            this.allowParkourPlaceSetting = this.resolveSetting(settings, "allowParkourPlace", this.allowParkourPlaceSetting);
            this.throwawayItemsSetting = this.resolveSetting(settings, "acceptableThrowawayItems", this.throwawayItemsSetting);
            this.placementPenaltySetting = this.resolveSetting(settings, "blockPlacementPenalty", this.placementPenaltySetting);

            Field allowPlaceValue = this.allowPlaceSetting.getClass().getField("value");
            Field parkourPlaceValue = this.allowParkourPlaceSetting.getClass().getField("value");
            Field throwawayValue = this.throwawayItemsSetting.getClass().getField("value");
            Field penaltyValue = this.placementPenaltySetting.getClass().getField("value");

            if (this.originalAllowPlace == null) {
                this.originalAllowPlace = (Boolean) allowPlaceValue.get(this.allowPlaceSetting);
            }
            if (this.originalAllowParkourPlace == null) {
                this.originalAllowParkourPlace = (Boolean) parkourPlaceValue.get(this.allowParkourPlaceSetting);
            }
            if (this.originalThrowawayItems == null) {
                this.originalThrowawayItems = throwawayValue.get(this.throwawayItemsSetting);
            }
            if (this.originalPlacementPenalty == null) {
                this.originalPlacementPenalty = (Double) penaltyValue.get(this.placementPenaltySetting);
            }

            allowPlaceValue.set(this.allowPlaceSetting, true);
            parkourPlaceValue.set(this.allowParkourPlaceSetting, true);
            throwawayValue.set(this.throwawayItemsSetting, List.copyOf(supportItems));
            penaltyValue.set(this.placementPenaltySetting, 0.0);
            return true;
        } catch (RuntimeException | ReflectiveOperationException ignored) {
            this.restoreSupportBlockSettings();
            return false;
        }
    }

    public void restoreSupportBlockSettings() {
        this.writeSettingValue(this.allowPlaceSetting, this.originalAllowPlace);
        this.writeSettingValue(this.allowParkourPlaceSetting, this.originalAllowParkourPlace);
        this.writeSettingValue(this.throwawayItemsSetting, this.originalThrowawayItems);
        this.writeSettingValue(this.placementPenaltySetting, this.originalPlacementPenalty);
        this.allowPlaceSetting = null;
        this.originalAllowPlace = null;
        this.allowParkourPlaceSetting = null;
        this.originalAllowParkourPlace = null;
        this.throwawayItemsSetting = null;
        this.originalThrowawayItems = null;
        this.placementPenaltySetting = null;
        this.originalPlacementPenalty = null;
    }

    private Object resolveSetting(Object settings, String fieldName, Object current) throws ReflectiveOperationException {
        return current != null ? current : settings.getClass().getField(fieldName).get(settings);
    }

    private void writeSettingValue(Object setting, Object value) {
        if (setting != null && value != null) {
            try {
                setting.getClass().getField("value").set(setting, value);
            } catch (RuntimeException | ReflectiveOperationException ignored) {
            }
        }
    }

    private BlockPos castBlockPos(Object value) {
        return value instanceof BlockPos pos ? pos : null;
    }

    private boolean executeAction(Consumer<IPathManager> action) {
        IPathManager manager = this.getPathManager();
        if (!this.isBaritoneAvailable()) {
            return false;
        }
        try {
            action.accept(manager);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private IPathManager getPathManager() {
        try {
            return PathManagers.get();
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
