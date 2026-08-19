package com.kami.baritone;

import com.kami.baritone.core.KamiCoordinator;
import com.kami.baritone.modules.KamiInventory;
import com.kami.baritone.modules.KamiLoot;
import com.kami.baritone.modules.KamiMining;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;

public class KamiBaritoneAddon extends MeteorAddon {
    @Override
    public void onInitialize() {
        KamiCoordinator coordinator = new KamiCoordinator();
        Modules.get().add((Module) new KamiMining(coordinator));
        Modules.get().add((Module) new KamiLoot(coordinator));
        Modules.get().add((Module) new KamiInventory(coordinator));
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(Categories.KAMI_BARITONE);
    }

    @Override
    public String getPackage() {
        return "com.kami.baritone";
    }
}
