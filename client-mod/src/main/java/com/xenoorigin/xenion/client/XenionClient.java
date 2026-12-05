package com.xenoorigin.xenion.client;

import net.fabricmc.api.ClientModInitializer;

public final class XenionClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        System.out.println("[Xenion Client] loaded");
    }
}
