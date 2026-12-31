package io.github.secrap.claudespace.client;

import io.github.secrap.claudespace.ClaudeSpace;
import io.github.secrap.claudespace.registry.ModContent;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = ClaudeSpace.MOD_ID, dist = Dist.CLIENT)
public final class ClaudeSpaceClient {
    public ClaudeSpaceClient(IEventBus modBus) {
        modBus.addListener(PilotControls::registerKeys);
        modBus.addListener(FlightHud::registerLayer);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(ModContent.PILOT_SEAT_ENTITY.get(), NoopRenderer::new));

        modBus.addListener(CryoView::registerLayer);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(ModContent.CRYO_POD_ENTITY.get(), NoopRenderer::new));

        NeoForge.EVENT_BUS.addListener(CryoView::onClientTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CryoView::onRenderPre);
        NeoForge.EVENT_BUS.addListener(CryoView::onRenderPost);
        NeoForge.EVENT_BUS.addListener(PilotControls::onClientTick);
        NeoForge.EVENT_BUS.addListener(PilotControls::onRenderFrame);
        NeoForge.EVENT_BUS.addListener(PilotControls::onScroll);
        NeoForge.EVENT_BUS.addListener(PilotControls::onInteraction);
        NeoForge.EVENT_BUS.addListener(FlightHud::hideVanillaLayers);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientShipState.clear());
    }
}
