package dev.rylex.nep.compat.pneumaticcraft;

import dev.rylex.nep.Nep;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.NepConfigGates;
import dev.rylex.nep.NepCreativeTabs;
import dev.rylex.nep.linker.LinkProfiles;
import dev.rylex.nep.machine.MatrixStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

final class NepPneumaticContent {
    private NepPneumaticContent() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Nep.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Nep.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Nep.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Nep.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Nep.MOD_ID);

    static final DeferredBlock<PneumaticControllerBlock> PRESSURE_CONTROLLER = BLOCKS.registerBlock(
            "pressure_chamber_controller",
            properties -> new PneumaticControllerBlock(properties, ControllerKind.PRESSURE_CHAMBER),
            controllerProperties());

    static final DeferredBlock<PneumaticControllerBlock> AMADRON_CONTROLLER = BLOCKS.registerBlock(
            "amadron_controller",
            properties -> new PneumaticControllerBlock(properties, ControllerKind.AMADRON),
            controllerProperties());

    static final DeferredItem<BlockItem> PRESSURE_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(PRESSURE_CONTROLLER);
    static final DeferredItem<BlockItem> AMADRON_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(AMADRON_CONTROLLER);

    static final DeferredBlock<PressureMatrixBlock> PRESSURE_MATRIX =
            BLOCKS.registerBlock("pressure_matrix", PressureMatrixBlock::new, matrixProperties());

    static final DeferredItem<BlockItem> PRESSURE_MATRIX_ITEM = ITEMS.registerSimpleBlockItem(PRESSURE_MATRIX);

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressureChamberControllerBlockEntity>>
            PRESSURE_CONTROLLER_ENTITY =
                    BLOCK_ENTITIES.register("pressure_chamber_controller", () -> BlockEntityType.Builder.of(
                                    (pos, state) -> new PressureChamberControllerBlockEntity(
                                            NepPneumaticContent.PRESSURE_CONTROLLER_ENTITY.get(), pos, state),
                                    PRESSURE_CONTROLLER.get())
                            .build(null));

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AmadronControllerBlockEntity>>
            AMADRON_CONTROLLER_ENTITY = BLOCK_ENTITIES.register("amadron_controller", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new AmadronControllerBlockEntity(
                            NepPneumaticContent.AMADRON_CONTROLLER_ENTITY.get(), pos, state),
                    AMADRON_CONTROLLER.get())
            .build(null));

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressureMatrixBlockEntity>> PRESSURE_MATRIX_ENTITY =
            BLOCK_ENTITIES.register("pressure_matrix", () -> BlockEntityType.Builder.of(
                            (pos, state) -> new PressureMatrixBlockEntity(
                                    NepPneumaticContent.PRESSURE_MATRIX_ENTITY.get(), pos, state),
                            PRESSURE_MATRIX.get())
                    .build(null));

    static final DeferredHolder<MenuType<?>, MenuType<PressureMatrixMenu>> MATRIX_MENU = MENUS.register(
            "pressure_matrix",
            () -> IMenuTypeExtension.create((windowId, inventory, buffer) ->
                    new PressureMatrixMenu(windowId, inventory, buffer.readBlockPos())));

    static final DeferredHolder<MenuType<?>, MenuType<PneumaticControllerMenu>> CONTROLLER_MENU = MENUS.register(
            "pneumatic_controller",
            () -> IMenuTypeExtension.create((windowId, inventory, buffer) ->
                    new PneumaticControllerMenu(windowId, inventory, buffer.readBlockPos())));

    static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> LINKER_VALVE =
            COMPONENTS.registerComponentType("linker_pressure_chamber", builder -> builder.persistent(BlockPos.CODEC)
                    .networkSynchronized(BlockPos.STREAM_CODEC));

    private static BlockBehaviour.Properties controllerProperties() {
        return BlockBehaviour.Properties.of()
                .strength(3.0F)
                .requiresCorrectToolForDrops()
                .noOcclusion()
                .isRedstoneConductor((state, level, pos) -> false);
    }

    private static BlockBehaviour.Properties matrixProperties() {
        return BlockBehaviour.Properties.of()
                .strength(3.0F)
                .requiresCorrectToolForDrops()
                .noOcclusion()
                .lightLevel(MatrixStatus.LIGHT);
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(NepPneumaticContent::onBuildCreativeTab);
        NepConfigGates.register(PRESSURE_CONTROLLER_ITEM, NepConfig::pneumaticcraftPressureController);
        NepConfigGates.register(AMADRON_CONTROLLER_ITEM, NepConfig::pneumaticcraftAmadronController);
        NepConfigGates.register(PRESSURE_MATRIX_ITEM, NepConfig::pneumaticcraftPressureMatrix);
        LinkProfiles.register(PneumaticLinkProfile.PRESSURE_CHAMBER);
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == NepCreativeTabs.MAIN.getKey()) {
            event.accept(PRESSURE_CONTROLLER_ITEM.get());
            event.accept(AMADRON_CONTROLLER_ITEM.get());
            event.accept(PRESSURE_MATRIX_ITEM.get());
        }
    }
}
