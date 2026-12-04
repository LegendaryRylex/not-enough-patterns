package dev.rylex.nep.compat.pneumaticcraft;

import dev.rylex.nep.client.MatrixCoreProfile;
import dev.rylex.nep.client.MatrixCoreRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

final class PneumaticClientCompat {
    private PneumaticClientCompat() {}

    static void init(IEventBus modBus) {
        modBus.addListener(PneumaticClientCompat::registerScreens);
        modBus.addListener(PneumaticClientCompat::registerRenderers);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(NepPneumaticContent.CONTROLLER_MENU.get(), PneumaticControllerScreen::create);
        event.register(NepPneumaticContent.MATRIX_MENU.get(), PressureMatrixScreen::new);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                NepPneumaticContent.PRESSURE_MATRIX_ENTITY.get(),
                context -> new MatrixCoreRenderer<>(MatrixCoreProfile.PRESSURE));
    }
}
