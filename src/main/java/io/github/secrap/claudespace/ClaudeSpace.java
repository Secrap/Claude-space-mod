package io.github.secrap.claudespace;

import io.github.secrap.claudespace.command.ShipCommands;
import io.github.secrap.claudespace.network.ShipPayloads;
import io.github.secrap.claudespace.registry.ModContent;
import io.github.secrap.claudespace.ship.ShipManager;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(ClaudeSpace.MOD_ID)
public final class ClaudeSpace {
    public static final String MOD_ID = "claudespace";

    public ClaudeSpace(IEventBus modBus) {
        ModContent.register(modBus);
        modBus.addListener(ShipPayloads::register);
        NeoForge.EVENT_BUS.addListener(ShipCommands::register);
        ShipManager.init();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
