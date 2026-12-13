package com.xenoorigin.xenion.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Your own skin on an offline account: the launcher saves the one you picked as
 * config/aqualis-skin.png (64 x 64) and own_skin_slim in the settings; you see yourself in it
 * (third person, your hand, the inventory, the player list). It stays on this phone, so other
 * players still see the game's default skin. The launcher removes the file for Microsoft accounts.
 */
public final class OwnSkin {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("xenion-client", "skin/own");
    private static final ClientAsset.Texture ASSET = new ClientAsset.ResourceTexture(ID, ID);
    private static long stamp = -1, lastCheck;
    private static boolean ready;

    private OwnSkin() {}

    /** Loads or reloads the file (checked every 2 seconds), on the render thread only. */
    private static boolean ready() {
        if (!RenderSystem.isOnRenderThread()) return ready;
        long now = System.currentTimeMillis();
        if (now - lastCheck < 2000) return ready;
        lastCheck = now;
        Path f = AqualisConfig.dir().resolve("aqualis-skin.png");
        try {
            if (!Files.isRegularFile(f) || Files.size(f) > 200_000) { ready = false; return false; }
            long s = Files.getLastModifiedTime(f).toMillis() ^ Files.size(f);
            if (s == stamp) return ready;
            stamp = s;
            NativeImage img;
            try (InputStream in = Files.newInputStream(f)) { img = NativeImage.read(in); }
            if (img.getWidth() != 64 || img.getHeight() != 64) { img.close(); ready = false; return false; }
            Minecraft.getInstance().getTextureManager().register(ID, new DynamicTexture(() -> "aqualis own skin", img));
            ready = true;
        } catch (Exception e) {
            ready = false;
        }
        return ready;
    }

    /** Is this profile you (by name: offline servers make their own UUID from it)? */
    public static boolean isYou(GameProfile profile) {
        Minecraft mc = Minecraft.getInstance();
        return profile != null && mc.getUser() != null && profile.name() != null && profile.name().equals(mc.getUser().getName());
    }

    /** [skin] with your own picture and arm shape, when there is one. */
    public static PlayerSkin apply(PlayerSkin skin) {
        if (skin == null || !ready()) return skin;
        PlayerModelType model = AqualisConfig.on("own_skin_slim") ? PlayerModelType.SLIM : PlayerModelType.WIDE;
        return new PlayerSkin(ASSET, skin.cape(), skin.elytra(), model, skin.secure());
    }
}
