package dev.rylex.nep.linker;

import com.mojang.serialization.Codec;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepConfigGates;
import dev.rylex.nep.NepCreativeTabs;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.tooltip.TooltipLocation;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NepLinker {
    private NepLinker() {}

    public static final List<String> RETIRED_LINKERS = List.of("hub_linker", "accelerator_linker");

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Nep.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Nep.MOD_ID);

    public static final DeferredItem<LinkerItem> LINKER =
            ITEMS.registerItem("linker", LinkerItem::new, props -> props.stacksTo(1));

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
        modBus.addListener(NepLinker::onRegisterTooltipAppenders);
        NepConfigGates.register(LINKER, LinkProfiles::anyEnabled);
    }

    private static void onRegisterTooltipAppenders(RegisterTooltipAppendersEvent event) {
        event.registerAppender(TooltipLocation.POST_CUSTOM, (stack, _, _, _, _, tooltip) -> {
            if (!(stack.getItem() instanceof LinkerItem)) {
                return;
            }
            LinkProfile active = LinkProfiles.active(stack);
            if (active == null) {
                return;
            }
            tooltip.accept(Component.translatable(
                            "tooltip.nep.linker.profile",
                            active.displayName().copy().withStyle(ChatFormatting.WHITE))
                    .withStyle(ChatFormatting.GRAY));
            active.appendTooltip(stack, tooltip);
            if (LinkProfiles.enabled().size() > 1) {
                tooltip.accept(Component.translatable("tooltip.nep.linker.usage.switch")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        });
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == NepCreativeTabs.MAIN.getKey()) {
            event.accept(LINKER.get());
        }
    }
}
