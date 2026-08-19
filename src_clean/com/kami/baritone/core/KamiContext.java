package com.kami.baritone.core;

/**
 * Shared coordinator context holding active tasks, session references, and resumption flags.
 */
public final class KamiContext {
    private MiningSession miningSession;
    private KamiTask currentTask = KamiTask.IDLE;
    private boolean resumeMiningAfterLoot;
    private boolean sellPending;
    private boolean resumeMiningAfterSell;

    public MiningSession getMiningSession() {
        return this.miningSession;
    }

    public void setMiningSession(MiningSession miningSession) {
        this.miningSession = miningSession;
    }

    public KamiTask getCurrentTask() {
        return this.currentTask;
    }

    public void setCurrentTask(KamiTask currentTask) {
        this.currentTask = currentTask;
    }

    public boolean shouldResumeMiningAfterLoot() {
        return this.resumeMiningAfterLoot;
    }

    public void setResumeMiningAfterLoot(boolean resumeMiningAfterLoot) {
        this.resumeMiningAfterLoot = resumeMiningAfterLoot;
    }

    public boolean isSellPending() {
        return this.sellPending;
    }

    public void setSellPending(boolean sellPending) {
        this.sellPending = sellPending;
    }

    public boolean shouldResumeMiningAfterSell() {
        return this.resumeMiningAfterSell;
    }

    public void setResumeMiningAfterSell(boolean resumeMiningAfterSell) {
        this.resumeMiningAfterSell = resumeMiningAfterSell;
    }
}
