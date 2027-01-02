package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Badges;
import com.xenoorigin.xenion.client.Capes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the Fenix mark in front of the name tag of Fenix players (you, and known peers), and notes their preset cape. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    /** Adds the vampire gloves layer to every player renderer (classic and slim arms). */
    @Inject(method = "<init>", at = @At("TAIL"))
    private void aqualis$gloves(net.minecraft.client.renderer.entity.EntityRendererProvider.Context ctx, boolean slim, CallbackInfo ci) {
        AvatarRenderer<?> self = (AvatarRenderer<?>) (Object) this;
        aqualis$slim = slim;
        ((LivingEntityRendererInvoker) self).aqualis$addLayer(new com.xenoorigin.xenion.client.GlovesLayer(self, slim));
        ((LivingEntityRendererInvoker) self).aqualis$addLayer(new com.xenoorigin.xenion.client.WingsLayer(self));
        ((LivingEntityRendererInvoker) self).aqualis$addLayer(new com.xenoorigin.xenion.client.AuraLayer(self));
    }

    /** Your gloves on your own hand in first person too (26.4.1 calls it submitHand). */
    @Inject(method = {"renderHand", "submitHand"}, at = @At("TAIL"))
    private void aqualis$firstPersonGlove(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector out, int light,
                                          net.minecraft.resources.Identifier skin, net.minecraft.client.model.geom.ModelPart arm, boolean sleeve, CallbackInfo ci) {
        if (!com.xenoorigin.xenion.client.Gloves.on()) return;
        var model = ((AvatarRenderer<?>) (Object) this).getModel();
        boolean right = arm == model.rightArm;
        boolean slim = aqualis$slim;
        pose.pushPose();
        arm.translateAndRotate(pose);
        out.submitModelPart(com.xenoorigin.xenion.client.Gloves.part(right, slim), pose,
            net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(com.xenoorigin.xenion.client.Gloves.TEXTURE),
            light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }

    @org.spongepowered.asm.mixin.Unique private boolean aqualis$slim;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void aqualis$badge(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        // one of many, further off: no name, and nothing of ours to work out
        if (com.xenoorigin.xenion.client.Crowd.plain(state.id)) { state.nameTag = null; return; }
        if (!(entity instanceof Player p)) return;
        boolean mine = p == Minecraft.getInstance().player;
        String name = p.getGameProfile().name();
        if (!mine) {
            Capes.setPeerCape(state.id, Badges.capeOf(name));
            com.xenoorigin.xenion.client.Gloves.setPeer(state.id, Badges.glovesOf(name));
        }
        com.xenoorigin.xenion.client.Wings.update(p, state.id, state.walkAnimationPos, state.walkAnimationSpeed, state.bodyRot);
        com.xenoorigin.xenion.client.ShopWear.update(p, state.id);
        com.xenoorigin.xenion.client.Emotes.bind(p, state.id, mine);
        if (state.nameTag != null && Badges.on() && (mine || Badges.isPeer(name))) state.nameTag = Badges.mark(state.nameTag);
    }

    /** FPS boost in a crowd: players further off are drawn without armour, items and capes. */
    @Inject(method = "shouldRenderLayers(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Z", at = @At("HEAD"), cancellable = true)
    private void aqualis$plain(AvatarRenderState state, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (com.xenoorigin.xenion.client.Crowd.plain(state.id)) cir.setReturnValue(false);
    }
}
