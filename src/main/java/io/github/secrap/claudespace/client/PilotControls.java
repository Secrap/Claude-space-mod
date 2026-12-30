package io.github.secrap.claudespace.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.secrap.claudespace.entity.PilotSeatEntity;
import io.github.secrap.claudespace.network.PilotActionPayload;
import io.github.secrap.claudespace.network.PilotInputPayload;
import io.github.secrap.claudespace.network.TelemetryPayload;
import io.github.secrap.claudespace.ship.SableShipBridge;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Turns keyboard and mouse into ship input while the player is in a pilot seat. */
final class PilotControls {
    private static final IKeyConflictContext WHILE_PILOTING = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return isPiloting();
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            // Claiming IN_GAME also keeps these keys working while Control or Alt is held.
            return other == this || other == KeyConflictContext.IN_GAME;
        }
    };

    static final KeyMapping DESCEND = key("descend", GLFW.GLFW_KEY_C);
    static final KeyMapping SLIDE_LEFT = key("slide_left", GLFW.GLFW_KEY_Q);
    static final KeyMapping SLIDE_RIGHT = key("slide_right", GLFW.GLFW_KEY_E);
    static final KeyMapping BOOST = key("boost", GLFW.GLFW_KEY_LEFT_CONTROL);
    static final KeyMapping FREE_LOOK = key("free_look", GLFW.GLFW_KEY_LEFT_ALT);
    static final KeyMapping LAND = key("land", GLFW.GLFW_KEY_G);
    static final KeyMapping CHASE = key("chase", GLFW.GLFW_KEY_V);

    /** Degrees of mouse travel for full stick deflection. */
    private static final float STICK_TRAVEL = 45;
    /** Share of the stick left after each tick, so the ship stops turning when the mouse stops. */
    private static final float STICK_RETURN = 0.90F;
    private static final float DEAD_ZONE = 0.02F;

    private static float aimX;
    private static float aimY;
    private static boolean viewLocked;

    private PilotControls() {
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.claudespace." + name, WHILE_PILOTING, InputConstants.Type.KEYSYM, code,
                "key.categories.claudespace");
    }

    static void registerKeys(RegisterKeyMappingsEvent event) {
        for (KeyMapping mapping : new KeyMapping[] {DESCEND, SLIDE_LEFT, SLIDE_RIGHT, BOOST, FREE_LOOK, LAND, CHASE}) {
            event.register(mapping);
        }
    }

    static boolean isPiloting() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof PilotSeatEntity && ClientShipState.telemetry() != null;
    }

    static float aimX() {
        return aimX;
    }

    static float aimY() {
        return aimY;
    }

    static void onClientTick(ClientTickEvent.Pre event) {
        ClientShipState.tick();
        if (!isPiloting()) {
            aimX = 0;
            aimY = 0;
            viewLocked = false;
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        // Q and E slide the ship, so they must not also drop items or open the inventory.
        for (KeyMapping vanilla : new KeyMapping[] {minecraft.options.keyDrop, minecraft.options.keyInventory}) {
            if (vanilla.getKey().equals(SLIDE_LEFT.getKey()) || vanilla.getKey().equals(SLIDE_RIGHT.getKey())) {
                while (vanilla.consumeClick()) {
                    // discard
                }
            }
        }
        while (LAND.consumeClick()) {
            PacketDistributor.sendToServer(new PilotActionPayload(PilotActionPayload.LAND, 0));
        }
        while (CHASE.consumeClick()) {
            SableShipBridge.ClientCamera.toggleChase(minecraft);
            viewLocked = false;
        }

        int keys = 0;
        if (minecraft.screen == null) {
            keys |= held(minecraft.options.keyUp, PilotInputPayload.FORWARD);
            keys |= held(minecraft.options.keyDown, PilotInputPayload.BACK);
            keys |= held(minecraft.options.keyLeft, PilotInputPayload.ROLL_LEFT);
            keys |= held(minecraft.options.keyRight, PilotInputPayload.ROLL_RIGHT);
            keys |= held(minecraft.options.keyJump, PilotInputPayload.UP);
            keys |= held(DESCEND, PilotInputPayload.DOWN);
            keys |= held(SLIDE_LEFT, PilotInputPayload.SLIDE_LEFT);
            keys |= held(SLIDE_RIGHT, PilotInputPayload.SLIDE_RIGHT);
            keys |= held(BOOST, PilotInputPayload.BOOST);
        }
        boolean steering = minecraft.screen == null;
        float x = steering && Math.abs(aimX) > DEAD_ZONE ? aimX : 0;
        float y = steering && Math.abs(aimY) > DEAD_ZONE ? aimY : 0;
        PacketDistributor.sendToServer(new PilotInputPayload(keys, x, y));
        aimX *= STICK_RETURN;
        aimY *= STICK_RETURN;
    }

    /**
     * Keeps the view pointed along the nose and reads how far the mouse tried to move it, as a virtual
     * stick. While riding, Sable treats the player's rotation as relative to the ship.
     */
    static void onRenderFrame(RenderFrameEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        TelemetryPayload telemetry = ClientShipState.telemetry();
        if (!isPiloting() || player == null || telemetry == null || minecraft.screen != null) {
            viewLocked = false;
            return;
        }
        if (FREE_LOOK.isDown()) {
            aimX = 0;
            aimY = 0;
            viewLocked = false;
            return;
        }
        float yaw = telemetry.facingYaw();
        float pitch = SableShipBridge.ClientCamera.isChase(minecraft) ? 14 : 6;
        if (viewLocked) {
            aimX = Mth.clamp(aimX + Mth.wrapDegrees(player.getYRot() - yaw) / STICK_TRAVEL, -1, 1);
            aimY = Mth.clamp(aimY + (player.getXRot() - pitch) / STICK_TRAVEL, -1, 1);
        }
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yaw;
        player.xRotO = pitch;
        player.yHeadRot = yaw;
        player.yHeadRotO = yaw;
        player.yBodyRot = yaw;
        player.yBodyRotO = yaw;
        viewLocked = true;
    }

    static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (isPiloting() && event.getScrollDeltaY() != 0) {
            PacketDistributor.sendToServer(new PilotActionPayload(PilotActionPayload.CRUISE_STEP,
                    event.getScrollDeltaY() > 0 ? 1 : -1));
            event.setCanceled(true);
        }
    }

    /** Stops a left click from breaking the cockpit while flying. */
    static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack() && isPiloting()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    private static int held(KeyMapping mapping, int flag) {
        return mapping.isDown() ? flag : 0;
    }
}
