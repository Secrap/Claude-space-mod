package io.github.secrap.claudespace.client;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.secrap.claudespace.ClaudeSpace;
import io.github.secrap.claudespace.entity.CryoPodEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** What a sleeper sees, and how others see them lying in the pod. */
final class CryoView {
    private static final ResourceLocation FROST = ClaudeSpace.id("textures/gui/cryo_frost.png");
    private static final int FROST_TICKS = 40;
    /** How far the drawn body is moved towards the foot of the pod, so it lies along both blocks. */
    private static final double BODY_SHIFT = 1.6;

    private static int ticksAsleep;

    private CryoView() {
    }

    static boolean isSleeping() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof CryoPodEntity;
    }

    static void registerLayer(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, ClaudeSpace.id("cryo_frost"), CryoView::renderFrost);
    }

    static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(player.getVehicle() instanceof CryoPodEntity pod)) {
            ticksAsleep = 0;
            return;
        }
        if (++ticksAsleep == 2) {
            // Start by looking up through the lid. Rotation is relative to the ship while riding.
            player.setYRot(pod.feetDirection().toYRot());
            player.setXRot(-60);
        }
    }

    static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity().getVehicle() instanceof CryoPodEntity pod) {
            Direction feet = pod.feetDirection();
            event.getPoseStack().pushPose();
            event.getPoseStack().translate(feet.getStepX() * BODY_SHIFT, 0, feet.getStepZ() * BODY_SHIFT);
        }
    }

    static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        if (event.getEntity().getVehicle() instanceof CryoPodEntity) {
            event.getPoseStack().popPose();
        }
    }

    private static void renderFrost(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (!isSleeping()) {
            return;
        }
        float alpha = Math.min(1, (ticksAsleep + deltaTracker.getGameTimeDeltaPartialTick(false)) / FROST_TICKS);
        RenderSystem.enableBlend();
        graphics.setColor(1, 1, 1, alpha);
        graphics.blit(FROST, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 0, 0, 256, 144, 256, 144);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }
}
