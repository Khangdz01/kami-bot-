package com.kami.baritone.core;

import com.kami.baritone.bridge.NavigationHelper;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;

public final class KamiCoordinator {
    private final KamiContext context = new KamiContext();
    private final NavigationHelper navigation = new NavigationHelper();

    public KamiContext getContext() {
        return this.context;
    }

    public NavigationHelper getNavigationService() {
        return this.navigation;
    }

    public boolean startMining(Block target) {
        if (target == null) {
            return false;
        }
        MiningSession session = new MiningSession();
        session.setTarget(target);
        session.setTargetBlocks(List.of(target));
        session.setStrategy(MiningStrategy.FREE);
        if (!this.navigation.mineBlocks(List.of(target))) {
            return false;
        }
        session.setStatus(MiningSession.Status.RUNNING);
        this.context.setMiningSession(session);
        this.context.setCurrentTask(KamiTask.MINING);
        this.context.setResumeMiningAfterLoot(false);
        this.context.setSellPending(false);
        this.context.setResumeMiningAfterSell(false);
        return true;
    }

    public boolean startAreaSession(List<Block> targets, MiningRegion region, MiningTraversal traversal) {
        if (targets == null || region == null || traversal == null) {
            return false;
        }
        MiningSession session = new MiningSession();
        session.setTargetBlocks(targets);
        session.setStrategy(MiningStrategy.AREA);
        session.setTraversal(traversal);
        session.setRegion(region);
        session.setStatus(MiningSession.Status.RUNNING);
        this.context.setMiningSession(session);
        this.context.setCurrentTask(KamiTask.MINING);
        this.context.setResumeMiningAfterLoot(false);
        this.context.setSellPending(false);
        this.context.setResumeMiningAfterSell(false);
        return true;
    }

    public boolean navigateTo(BlockPos target) {
        MiningSession session = this.context.getMiningSession();
        if (session == null || this.context.getCurrentTask() != KamiTask.MINING || session.getStrategy() != MiningStrategy.AREA || target == null) {
            return false;
        }
        if (!this.navigation.moveTo(target)) {
            return false;
        }
        session.setCurrentTarget(target);
        return true;
    }

    public boolean navigateToExact(BlockPos target) {
        MiningSession session = this.context.getMiningSession();
        if (session == null || this.context.getCurrentTask() != KamiTask.MINING || session.getStrategy() != MiningStrategy.AREA || target == null) {
            return false;
        }
        if (!this.navigation.moveToExact(target)) {
            return false;
        }
        session.setCurrentTarget(target);
        return true;
    }

    public void completeMining() {
        this.navigation.stop();
        MiningSession session = this.context.getMiningSession();
        if (session != null) {
            session.setCurrentTarget(null);
            session.setStatus(MiningSession.Status.COMPLETED);
        }
        this.context.setCurrentTask(KamiTask.IDLE);
        this.context.setResumeMiningAfterLoot(false);
        this.context.setSellPending(false);
        this.context.setResumeMiningAfterSell(false);
    }

    public boolean pauseMining() {
        MiningSession session = this.context.getMiningSession();
        if (session == null || this.context.getCurrentTask() != KamiTask.MINING || !session.isRunning() || !this.navigation.pause()) {
            return false;
        }
        session.setStatus(MiningSession.Status.PAUSED);
        return true;
    }

    public boolean resumeMining() {
        MiningSession session = this.context.getMiningSession();
        if (session == null || this.context.getCurrentTask() != KamiTask.MINING || !session.isPaused() || !this.navigation.resume()) {
            return false;
        }
        session.setStatus(MiningSession.Status.RUNNING);
        return true;
    }

    public boolean cancelMining() {
        MiningSession session = this.context.getMiningSession();
        boolean stopped = this.navigation.stop();
        if (session != null) {
            session.setStatus(MiningSession.Status.IDLE);
        }
        this.context.setMiningSession(null);
        this.context.setCurrentTask(KamiTask.IDLE);
        this.context.setResumeMiningAfterLoot(false);
        this.context.setSellPending(false);
        this.context.setResumeMiningAfterSell(false);
        return stopped || session != null;
    }

    public boolean beginLoot() {
        MiningSession session = this.context.getMiningSession();
        if (this.context.isSellPending() || session == null || this.context.getCurrentTask() != KamiTask.MINING || !session.isRunning()) {
            return false;
        }
        this.navigation.stop();
        this.navigation.restoreSprint();
        session.setStatus(MiningSession.Status.PAUSED);
        this.context.setCurrentTask(KamiTask.LOOT);
        this.context.setResumeMiningAfterLoot(true);
        return true;
    }

    public boolean beginStandaloneLoot() {
        if (this.context.isSellPending() || this.context.getCurrentTask() != KamiTask.IDLE) {
            return false;
        }
        this.navigation.stop();
        this.navigation.restoreSprint();
        this.context.setCurrentTask(KamiTask.LOOT);
        this.context.setResumeMiningAfterLoot(false);
        return true;
    }

    public boolean navigateForLoot(BlockPos target, boolean exact) {
        if (this.context.getCurrentTask() != KamiTask.LOOT || target == null) {
            return false;
        }
        return exact ? this.navigation.moveToExact(target) : this.navigation.moveTo(target);
    }

    public boolean finishLoot() {
        if (this.context.getCurrentTask() != KamiTask.LOOT) {
            return false;
        }
        this.navigation.stop();
        if (!this.context.shouldResumeMiningAfterLoot()) {
            this.context.setCurrentTask(KamiTask.IDLE);
            this.context.setResumeMiningAfterLoot(false);
            return true;
        }
        MiningSession session = this.context.getMiningSession();
        if (session == null) {
            this.context.setCurrentTask(KamiTask.IDLE);
            this.context.setResumeMiningAfterLoot(false);
            return false;
        }
        session.setStatus(MiningSession.Status.RUNNING);
        this.context.setCurrentTask(KamiTask.MINING);
        this.context.setResumeMiningAfterLoot(false);
        if (session.getStrategy() == MiningStrategy.FREE && !this.navigation.mineBlocks(session.getTargetBlocks())) {
            session.setStatus(MiningSession.Status.FAILED);
            this.context.setCurrentTask(KamiTask.IDLE);
            return false;
        }
        return true;
    }

    public void requestSell() {
        if (this.context.getCurrentTask() != KamiTask.SELL) {
            this.context.setSellPending(true);
        }
    }

    public void clearSellRequest() {
        this.context.setSellPending(false);
    }

    public boolean beginSell() {
        if (!this.context.isSellPending()) {
            return false;
        }
        KamiTask currentTask = this.context.getCurrentTask();
        MiningSession session = this.context.getMiningSession();
        if (currentTask == KamiTask.MINING) {
            if (session == null || !session.isRunning()) {
                return false;
            }
            this.navigation.stop();
            this.navigation.restoreSprint();
            session.setStatus(MiningSession.Status.PAUSED);
            this.context.setResumeMiningAfterSell(true);
        } else if (currentTask == KamiTask.IDLE) {
            this.navigation.stop();
            this.navigation.restoreSprint();
            this.context.setResumeMiningAfterSell(false);
        } else {
            return false;
        }
        this.context.setCurrentTask(KamiTask.SELL);
        this.context.setSellPending(false);
        return true;
    }

    public boolean finishSell() {
        if (this.context.getCurrentTask() != KamiTask.SELL) {
            return false;
        }
        this.navigation.stop();
        if (!this.context.shouldResumeMiningAfterSell()) {
            this.context.setCurrentTask(KamiTask.IDLE);
            this.context.setResumeMiningAfterSell(false);
            this.context.setSellPending(false);
            return true;
        }
        MiningSession session = this.context.getMiningSession();
        if (session == null) {
            this.context.setCurrentTask(KamiTask.IDLE);
            this.context.setResumeMiningAfterSell(false);
            this.context.setSellPending(false);
            return false;
        }
        session.setStatus(MiningSession.Status.RUNNING);
        this.context.setCurrentTask(KamiTask.MINING);
        this.context.setResumeMiningAfterSell(false);
        this.context.setSellPending(false);
        if (session.getStrategy() == MiningStrategy.FREE && !this.navigation.mineBlocks(session.getTargetBlocks())) {
            session.setStatus(MiningSession.Status.FAILED);
            this.context.setCurrentTask(KamiTask.IDLE);
            return false;
        }
        return true;
    }

    public KamiTask getCurrentTask() {
        return this.context.getCurrentTask();
    }

    public MiningSession.Status getStatus() {
        MiningSession session = this.context.getMiningSession();
        return session == null ? MiningSession.Status.IDLE : session.getStatus();
    }
}
