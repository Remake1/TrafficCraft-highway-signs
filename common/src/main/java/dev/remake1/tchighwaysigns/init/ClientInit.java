package dev.remake1.tchighwaysigns.init;

import dev.architectury.event.events.client.ClientLifecycleEvent;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.registry.client.rendering.BlockEntityRendererRegistry;
import dev.architectury.registry.client.rendering.ColorHandlerRegistry;
import dev.remake1.tchighwaysigns.HighwaySigns;
import dev.remake1.tchighwaysigns.client.HighwaySignColors;
import dev.remake1.tchighwaysigns.client.HighwaySignTemplates;
import dev.remake1.tchighwaysigns.client.HighwaySymbols;
import dev.remake1.tchighwaysigns.client.ber.HighwaySignBlockEntityRenderer;
import dev.remake1.tchighwaysigns.registry.ModBlockEntities;
import dev.remake1.tchighwaysigns.registry.ModBlocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;

public final class ClientInit {

    public static void init() {
        ReloadListenerRegistry.register(PackType.CLIENT_RESOURCES, new HighwaySymbols(), ResourceLocation.fromNamespaceAndPath(HighwaySigns.MOD_ID, HighwaySymbols.DIRECTORY));
        ReloadListenerRegistry.register(PackType.CLIENT_RESOURCES, new HighwaySignTemplates(), ResourceLocation.fromNamespaceAndPath(HighwaySigns.MOD_ID, HighwaySignTemplates.DIRECTORY));

        ClientLifecycleEvent.CLIENT_SETUP.register(mc -> {
            BlockEntityRendererRegistry.register(ModBlockEntities.HIGHWAY_SIGN_BLOCK_ENTITY.get(), HighwaySignBlockEntityRenderer::new);
        });

        ClientLifecycleEvent.CLIENT_STARTED.register(mc -> {
            ColorHandlerRegistry.registerBlockColors(new HighwaySignColors.Block(), ModBlocks.HIGHWAY_SIGN);
            ColorHandlerRegistry.registerItemColors(new HighwaySignColors.Item(), ModBlocks.HIGHWAY_SIGN);
        });
    }
}
