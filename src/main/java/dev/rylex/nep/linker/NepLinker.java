package dev.rylex.nep.linker;

import com.mojang.serialization.Codec;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepConfigGates;
import dev.rylex.nep.NepCreativeTabs;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NepLinker {
    private NepLinker() {}

    public static final ResourceLocation PROFILE_PROPERTY = Nep.id("linker_profile");

    public static final List<String> RETIRED_LINKERS =
            List.of("hub_linker", "sequenced_assembly_linker", "accelerator_linker");

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Nep.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Nep.MOD_ID);

    public static final DeferredItem<LinkerItem> LINKER =
            ITEMS.registerItem("linker", LinkerItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> PROFILE =
            COMPONENTS.registerComponentType("linker_profile", builder -> builder.persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    public static void register(IEventBus modBus) {
        for (String retired : RETIRED_LINKERS) {
            ITEMS.addAlias(Nep.id(retired), LINKER.getId());
        }
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(NepLinker::onBuildCreativeTab);
        NepConfigGates.register(LINKER, LinkProfiles::anyEnabled);
    }

    public static float modelIndex(ItemStack stack) {
        LinkProfile active = LinkProfiles.active(stack);
        return active == null ? 0 : active.modelIndex();
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == NepCreativeTabs.MAIN.getKey()) {
            event.accept(LINKER.get());
        }
    }
}
