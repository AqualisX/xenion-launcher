package com.xenoorigin.xenion.client;

import net.fabricmc.api.ClientModInitializer;

public final class XenionClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        AqualisConfig.load();
        CommandLink.start();
        System.out.println("[Fenix Client] loaded");
        Loading.start();
    }
}
