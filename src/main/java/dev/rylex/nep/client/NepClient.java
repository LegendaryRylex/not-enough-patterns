package dev.rylex.nep.client;

import dev.rylex.nep.decoder.DecoderContent;
import dev.rylex.nep.hub.NepContent;
import dev.rylex.nep.linker.NepLinker;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

public final class NepClient {
    private NepClient() {}

    public static void init(ModContainer container, IEventBus modBus) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(NepClient::registerScreens);
        modBus.addListener(NepClient::clientSetup);
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(
                NepLinker.LINKER.get(),
                NepLinker.PROFILE_PROPERTY,
                (stack, level, entity, seed) -> NepLinker.modelIndex(stack)));
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(NepContent.MACHINE_HUB_MENU.get(), MachineHubScreen::new);
        event.register(DecoderContent.PATTERN_DECODER_MENU.get(), PatternDecoderScreen::new);
    }
}
