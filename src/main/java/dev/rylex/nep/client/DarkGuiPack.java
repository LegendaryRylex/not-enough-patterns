package dev.rylex.nep.client;

import dev.rylex.nep.Nep;
import dev.rylex.nep.NepClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;

@EventBusSubscriber(modid = Nep.MOD_ID, value = Dist.CLIENT)
public final class DarkGuiPack {
    private static final String FOLDER = "nep_dark_gui";
    private static final String PACK_ID = "mod/" + Nep.MOD_ID + ":" + FOLDER;

    private static boolean started;

    private DarkGuiPack() {}

    @SubscribeEvent
    static void addPackFinders(AddPackFindersEvent event) {
        event.addPackFinders(
                Nep.id(FOLDER),
                PackType.CLIENT_RESOURCES,
                Component.translatable("pack.nep.dark_gui"),
                PackSource.BUILT_IN,
                false,
                Pack.Position.TOP);
    }

    @SubscribeEvent
    static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener)
                manager -> Minecraft.getInstance().tell(DarkGuiPack::selectionToConfig));
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        if (started || Minecraft.getInstance().getOverlay() != null) {
            return;
        }
        started = true;
        configToSelection();
    }

    @SubscribeEvent
    static void onConfigLoaded(ModConfigEvent.Loading event) {
        configChanged(event);
    }

    @SubscribeEvent
    static void onConfigReloaded(ModConfigEvent.Reloading event) {
        configChanged(event);
    }

    private static void configChanged(ModConfigEvent event) {
        if (event.getConfig().getSpec() == NepClientConfig.SPEC && started) {
            Minecraft.getInstance().tell(DarkGuiPack::configToSelection);
        }
    }

    private static void configToSelection() {
        Minecraft minecraft = Minecraft.getInstance();
        PackRepository repository = minecraft.getResourcePackRepository();
        boolean wanted = NepClientConfig.DARK_GUIS.get();
        boolean changed = wanted ? repository.addPack(PACK_ID) : repository.removePack(PACK_ID);
        if (changed) {
            minecraft.options.updateResourcePacks(repository);
        }
    }

    private static void selectionToConfig() {
        if (!started) {
            return;
        }
        boolean selected = Minecraft.getInstance()
                .getResourcePackRepository()
                .getSelectedIds()
                .contains(PACK_ID);
        if (NepClientConfig.DARK_GUIS.get() != selected) {
            NepClientConfig.DARK_GUIS.set(selected);
            NepClientConfig.DARK_GUIS.save();
        }
    }
}
