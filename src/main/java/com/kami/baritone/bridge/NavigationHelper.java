package com.kami.baritone.bridge;

import java.util.List;
import java.util.Optional;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;

public final class NavigationHelper {
    private final BaritoneDriver driver = new BaritoneDriver();

    public BaritoneDriver getDriver() {
        return this.driver;
    }

    public BaritoneDriver k() {
        return this.driver;
    }

    public boolean mineBlocks(List<Block> targets) {
        return this.driver.mineBlocks(targets);
    }

    public boolean b(List<Block> targets) {
        return this.driver.mineBlocks(targets);
    }

    public boolean pause() {
        return this.driver.pausePathing();
    }

    public boolean c() {
        return this.driver.pausePathing();
    }

    public boolean moveTo(BlockPos target) {
        return this.driver.moveTo(target);
    }

    public boolean b(BlockPos target) {
        return this.driver.moveTo(target);
    }

    public boolean moveToExact(BlockPos target) {
        return this.driver.moveToExactGoal(target);
    }

    public boolean a(BlockPos target) {
        return this.driver.moveToExactGoal(target);
    }

    public Optional<BaritoneDriver.SelectionBounds> getActiveSelection() {
        return this.driver.getActiveSelectionBounds();
    }

    public Optional<BaritoneDriver.SelectionBounds> j() {
        return this.driver.getActiveSelectionBounds();
    }

    public boolean resume() {
        return this.driver.resumePathing();
    }

    public boolean d() {
        return this.driver.resumePathing();
    }

    public boolean stop() {
        return this.driver.stopPathing();
    }

    public boolean h() {
        return this.driver.stopPathing();
    }

    public boolean isPathing() {
        return this.driver.isPathing();
    }

    public boolean e() {
        return this.driver.isPathing();
    }

    public String getPathManagerName() {
        return this.driver.getPathManagerName();
    }

    public String g() {
        return this.driver.getPathManagerName();
    }

    public boolean enableSprint() {
        return this.driver.enableSprinting();
    }

    public boolean f() {
        return this.driver.enableSprinting();
    }

    public void restoreSprint() {
        this.driver.restoreSprinting();
    }

    public void i() {
        this.driver.restoreSprinting();
    }

    public boolean configureSupportBlocks(List<Block> supportBlocks) {
        return this.driver.configureSupportBlockPlacement(supportBlocks);
    }

    public boolean a(List<Block> supportBlocks) {
        return this.driver.configureSupportBlockPlacement(supportBlocks);
    }

    public void restoreSupportBlocks() {
        this.driver.restoreSupportBlockSettings();
    }

    public void l() {
        this.driver.restoreSupportBlockSettings();
    }
}
