package io.github.secrap.claudespace.client;

import io.github.secrap.claudespace.ClaudeSpace;
import io.github.secrap.claudespace.block.ShipHint;
import io.github.secrap.claudespace.network.HudMessagePayload;
import io.github.secrap.claudespace.network.TelemetryPayload;
import io.github.secrap.claudespace.ship.FlightMode;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Telemetry, control hints and subtitles. */
final class FlightHud {
    /** Unifont: every ASCII glyph has the same width. */
    private static final Style MONO = Style.EMPTY.withFont(ResourceLocation.withDefaultNamespace("uniform"));
    private static final int CYAN = 0xFFCDF4FF;
    private static final int ORANGE = 0xFFFFB454;
    private static final int DIM = 0xFFAEB8BF;
    private static final int PANEL = 0x80000000;

    private static final Set<ResourceLocation> HIDDEN = Set.of(
            VanillaGuiLayers.CROSSHAIR, VanillaGuiLayers.HOTBAR, VanillaGuiLayers.SELECTED_ITEM_NAME,
            VanillaGuiLayers.PLAYER_HEALTH, VanillaGuiLayers.ARMOR_LEVEL, VanillaGuiLayers.FOOD_LEVEL,
            VanillaGuiLayers.AIR_LEVEL, VanillaGuiLayers.VEHICLE_HEALTH, VanillaGuiLayers.JUMP_METER,
            VanillaGuiLayers.EXPERIENCE_BAR, VanillaGuiLayers.EXPERIENCE_LEVEL);

    private FlightHud() {
    }

    static void registerLayer(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ClaudeSpace.id("flight_hud"), FlightHud::render);
    }

    static void hideVanillaLayers(RenderGuiLayerEvent.Pre event) {
        if ((PilotControls.isPiloting() || CryoView.isSleeping()) && HIDDEN.contains(event.getName())) {
            event.setCanceled(true);
        }
    }

    private static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.player == null || minecraft.level == null) {
            return;
        }
        TelemetryPayload telemetry = ClientShipState.telemetry();
        if (!PilotControls.isPiloting() || telemetry == null) {
            blockHint(graphics, minecraft);
            message(graphics, minecraft.font, graphics.guiWidth(), graphics.guiHeight());
            return;
        }
        Font font = minecraft.font;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        speed(graphics, font, telemetry, width * 26 / 100, height * 3 / 8, height * 5 / 8);
        altitude(graphics, font, telemetry, width * 74 / 100, height * 3 / 8, height * 5 / 8);
        reticle(graphics, width / 2, height / 2);
        subtitles(graphics, minecraft, telemetry, width, height);
        controlBar(graphics, minecraft, telemetry, width, height);
    }

    private static void speed(GuiGraphics graphics, Font font, TelemetryPayload telemetry, int x, int top, int bottom) {
        float speed = telemetry.speed();
        boolean fast = speed >= 10_000;
        String value = format(fast ? "%.1f" : "%.0f", fast ? speed / 1000 : speed);
        bar(graphics, x, top, bottom, (float) Math.sqrt(Math.min(1, speed / 70)), speed > 32 ? ORANGE : CYAN);
        int middle = (top + bottom) / 2;
        textEndingAt(graphics, font, value, x - 6, middle - 18, CYAN);
        textEndingAt(graphics, font, fast ? "km/s" : "m/s", x - 6, middle - 8, DIM);
        if (!Float.isNaN(telemetry.cruise())) {
            textEndingAt(graphics, font, "hold " + Math.round(telemetry.cruise()), x - 6, middle + 6, ORANGE);
        }
    }

    private static void altitude(GuiGraphics graphics, Font font, TelemetryPayload telemetry, int x, int top, int bottom) {
        float altitude = telemetry.altitude();
        boolean orbit = telemetry.context() == TelemetryPayload.CONTEXT_ORBIT;
        boolean far = altitude >= 1000;
        String value = orbit ? "--" : format(far ? "%.2f" : "%.0f", far ? altitude / 1000 : altitude);
        bar(graphics, x, top, bottom, Math.min(1, altitude / 400), ORANGE);
        int middle = (top + bottom) / 2;
        int left = x + 10;
        text(graphics, font, value, left, middle - 18, ORANGE);
        text(graphics, font, far ? "km" : "m", left, middle - 8, DIM);
        text(graphics, font, format("X %.0f", telemetry.x()), left, middle + 6, CYAN);
        text(graphics, font, format("Y %.0f", telemetry.y()), left, middle + 16, CYAN);
        text(graphics, font, format("Z %.0f", telemetry.z()), left, middle + 26, CYAN);
    }

    /** The nose marker in the middle and a ring where the virtual stick points. */
    private static void reticle(GuiGraphics graphics, int x, int y) {
        graphics.fill(x - 10, y, x - 4, y + 1, CYAN);
        graphics.fill(x + 5, y, x + 11, y + 1, CYAN);
        graphics.fill(x - 3, y + 1, x - 1, y + 2, CYAN);
        graphics.fill(x + 2, y + 1, x + 4, y + 2, CYAN);
        graphics.fill(x, y, x + 1, y + 1, CYAN);

        int ringX = x + Math.round(PilotControls.aimX() * 40);
        int ringY = y + Math.round(PilotControls.aimY() * 40);
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2 * i / 24;
            int px = ringX + (int) Math.round(Math.cos(angle) * 6);
            int py = ringY + (int) Math.round(Math.sin(angle) * 6);
            graphics.fill(px, py, px + 1, py + 1, CYAN);
        }
    }

    private static void subtitles(GuiGraphics graphics, Minecraft minecraft, TelemetryPayload telemetry,
                                  int width, int height) {
        Font font = minecraft.font;
        if (telemetry.spool() > 0) {
            Component label = Component.translatable("claudespace.msg.engines_starting").withStyle(MONO);
            int y = height * 64 / 100;
            int length = Math.max(90, font.width(label));
            int left = (width - length) / 2;
            centred(graphics, font, label, width, y, CYAN);
            graphics.fill(left, y + 11, left + length, y + 13, PANEL);
            graphics.fill(left, y + 11, left + Math.round(length * telemetry.spool()), y + 13, CYAN);
        }
        if (telemetry.mode() == FlightMode.LANDING.ordinal()) {
            Component label = Component.translatable("claudespace.msg.landing",
                    minecraft.options.keyUp.getTranslatedKeyMessage()).withStyle(MONO);
            centred(graphics, font, label, width, height * 68 / 100, CYAN);
        }
        message(graphics, font, width, height);
    }

    private static void message(GuiGraphics graphics, Font font, int width, int height) {
        HudMessagePayload message = ClientShipState.message();
        if (message != null) {
            Component label = Component.translatable(message.key(), message.argument()).withStyle(MONO);
            centred(graphics, font, label, width, height * 73 / 100, message.color());
        }
    }

    private static void controlBar(GuiGraphics graphics, Minecraft minecraft, TelemetryPayload telemetry,
                                   int width, int height) {
        String movement = name(minecraft.options.keyUp) + "/" + name(minecraft.options.keyDown) + " speed   "
                + name(minecraft.options.keyLeft) + "/" + name(minecraft.options.keyRight) + " roll   "
                + name(minecraft.options.keyJump) + "/" + name(PilotControls.DESCEND) + " up, down";
        String land = name(PilotControls.LAND);
        String context = switch (telemetry.context()) {
            case TelemetryPayload.CONTEXT_STAR_MAP -> "M star map";
            case TelemetryPayload.CONTEXT_ORBIT -> land + ": stay here, floating";
            default -> land + " land";
        };
        String extras = name(PilotControls.SLIDE_LEFT) + "/" + name(PilotControls.SLIDE_RIGHT) + " slide   "
                + name(PilotControls.BOOST) + " boost   wheel: hold speed   "
                + name(PilotControls.FREE_LOOK) + " look around   " + context;
        panelLine(graphics, minecraft.font, movement, width, height - 34);
        panelLine(graphics, minecraft.font, extras, width, height - 22);
    }

    /** "Right Button: ..." for whatever usable part of a ship is under the crosshair. */
    private static void blockHint(GuiGraphics graphics, Minecraft minecraft) {
        if (minecraft.screen != null || minecraft.player.getVehicle() != null
                || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockState state = minecraft.level.getBlockState(hit.getBlockPos());
        if (state.getBlock() instanceof ShipHint usable) {
            String key = usable.hintKey(state);
            if (key != null) {
                Component label = Component.translatable(key,
                        minecraft.options.keyUse.getTranslatedKeyMessage()).withStyle(MONO);
                centred(graphics, minecraft.font, label, graphics.guiWidth(), graphics.guiHeight() / 2 + 14, 0xFFFFFFFF);
            }
        }
    }

    private static void panelLine(GuiGraphics graphics, Font font, String line, int width, int y) {
        Component label = Component.literal(line).withStyle(MONO);
        int left = (width - font.width(label)) / 2;
        graphics.fill(left - 4, y - 2, left + font.width(label) + 4, y + 10, PANEL);
        graphics.drawString(font, label, left, y, 0xFFE8EEF2);
    }

    private static void bar(GuiGraphics graphics, int x, int top, int bottom, float fraction, int color) {
        graphics.fill(x, top, x + 3, bottom, PANEL);
        int filled = Math.round((bottom - top) * fraction);
        graphics.fill(x, bottom - Math.max(2, filled), x + 3, bottom, color);
    }

    private static void centred(GuiGraphics graphics, Font font, Component label, int width, int y, int color) {
        graphics.drawString(font, label, (width - font.width(label)) / 2, y, color);
    }

    private static void text(GuiGraphics graphics, Font font, String value, int x, int y, int color) {
        graphics.drawString(font, Component.literal(value).withStyle(MONO), x, y, color);
    }

    private static void textEndingAt(GuiGraphics graphics, Font font, String value, int right, int y, int color) {
        Component label = Component.literal(value).withStyle(MONO);
        graphics.drawString(font, label, right - font.width(label), y, color);
    }

    private static String name(KeyMapping mapping) {
        return mapping.getTranslatedKeyMessage().getString();
    }

    private static String format(String pattern, double value) {
        return String.format(Locale.ROOT, pattern, value);
    }
}
