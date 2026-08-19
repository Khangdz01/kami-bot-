package com.kami.baritone.bridge;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;

public final class ManagedBotBridge {
    private String lastErrorMessage = "";

    public enum BotType {
        ORDER_BOT("kami-order-bot"),
        SELL_BOT("kami-sell-bot");

        private final String moduleName;

        BotType(String moduleName) {
            this.moduleName = moduleName;
        }

        public String getModuleName() {
            return this.moduleName;
        }
    }

    public enum BotStatus {
        IDLE,
        STARTING,
        RUNNING,
        COMPLETED,
        FAILED,
        CANCELLED,
        TIMEOUT;

        public boolean isFinished() {
            return this == COMPLETED || this == FAILED || this == CANCELLED || this == TIMEOUT;
        }
    }

    public boolean startOrderRun(String runId) {
        return this.invokeBoolean(BotType.ORDER_BOT, "startManagedRun", new Class<?>[]{String.class}, runId);
    }

    public boolean startSellRun(String runId, List<String> itemIds) {
        return this.invokeBoolean(BotType.SELL_BOT, "startManagedRun", new Class<?>[]{String.class, List.class}, runId, itemIds);
    }

    public BotStatus getManagedStatus(BotType executor, String runId) {
        Object value = this.invokeMethod(executor, "getManagedStatus", new Class<?>[]{String.class}, runId);
        if (!(value instanceof String text)) {
            return BotStatus.TIMEOUT;
        }
        try {
            return BotStatus.valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return BotStatus.TIMEOUT;
        }
    }

    public String getManagedFailure(BotType executor, String runId) {
        Object value = this.invokeMethod(executor, "getManagedFailure", new Class<?>[]{String.class}, runId);
        if (value instanceof String text && !text.isBlank()) {
            return text;
        }
        return this.lastErrorMessage;
    }

    public boolean cancelManagedRun(BotType executor, String runId) {
        return this.invokeBoolean(executor, "cancelManagedRun", new Class<?>[]{String.class}, runId);
    }

    public boolean isBotActive(BotType executor) {
        Module module = this.findModule(executor);
        return module != null && module.isActive();
    }

    public boolean ensureBotDeactivated(BotType executor, String runId) {
        Module module = this.findModule(executor);
        if (module == null || !module.isActive()) {
            return true;
        }
        if (!this.invokeBoolean(executor, "isManagedRunActive", new Class<?>[]{String.class}, runId)) {
            return false;
        }
        module.toggle();
        return !module.isActive();
    }

    public boolean isBotAvailable(BotType executor) {
        return this.findModule(executor) != null;
    }

    public String getLastErrorMessage() {
        return this.lastErrorMessage;
    }

    private boolean invokeBoolean(BotType executor, String method, Class<?>[] parameterTypes, Object... args) {
        Object value = this.invokeMethod(executor, method, parameterTypes, args);
        return Boolean.TRUE.equals(value);
    }

    private Object invokeMethod(BotType executor, String methodName, Class<?>[] parameterTypes, Object... args) {
        Module module = this.findModule(executor);
        if (module == null) {
            this.lastErrorMessage = executor.getModuleName() + " is not installed or registered.";
            return null;
        }
        try {
            Method method = module.getClass().getMethod(methodName, parameterTypes);
            return method.invoke(module, args);
        } catch (NoSuchMethodException exception) {
            this.lastErrorMessage = executor.getModuleName() + " does not provide the Phase 5 managed API.";
        } catch (IllegalAccessException exception) {
            this.lastErrorMessage = "Cannot access " + executor.getModuleName() + " managed API.";
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            this.lastErrorMessage = cause == null ? exception.getMessage() : cause.getMessage();
        }
        return null;
    }

    private Module findModule(BotType executor) {
        Modules modules = Modules.get();
        if (modules == null) {
            return null;
        }
        Module module = modules.get(executor.getModuleName());
        if (module != null) {
            return module;
        }
        for (Module candidate : modules.getAll()) {
            if (candidate.name.equalsIgnoreCase(executor.getModuleName())) {
                return candidate;
            }
        }
        return null;
    }
}
