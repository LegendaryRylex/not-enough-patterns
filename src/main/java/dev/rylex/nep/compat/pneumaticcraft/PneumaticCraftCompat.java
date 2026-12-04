package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.AECapabilities;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.decoder.DecoderContent;
import dev.rylex.nep.decoder.DecoderModule;
import dev.rylex.nep.decoder.EncodingModuleItem;
import dev.rylex.nep.guide.NepModules;
import dev.rylex.nep.machine.MatrixCraftingMachine;
import dev.rylex.nep.provider.MachineImports;
import java.util.function.Supplier;
import me.desht.pneumaticcraft.api.PNCCapabilities;
import me.desht.pneumaticcraft.common.block.entity.processing.AssemblyControllerBlockEntity;
import me.desht.pneumaticcraft.common.registry.ModBlockEntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PneumaticCraftCompat {
    private PneumaticCraftCompat() {}

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Nep.MOD_ID);

    static final DeferredItem<EncodingModuleItem> ENCODING_MODULE =
            DecoderContent.registerModule(ITEMS, DecoderModule.PNEUMATICCRAFT);

    public static void init(IEventBus modBus, Dist dist) {
        NepModules.register("pneumaticcraft", NepConfig::pneumaticcraftOverride);
        NepModules.register("thermopneumatic_processing", NepConfig::pneumaticcraftThermoPlant);
        NepModules.register("fluid_mixing", NepConfig::pneumaticcraftFluidMixer);
        NepModules.register("refining", NepConfig::pneumaticcraftRefinery);
        NepModules.register("assembly_line", NepConfig::pneumaticcraftAssemblyLine);
        NepModules.register("pressure_chamber_controller", NepConfig::pneumaticcraftPressureController);
        NepModules.register("amadron_controller", NepConfig::pneumaticcraftAmadronController);
        NepModules.register("pressure_matrix", NepConfig::pneumaticcraftPressureMatrix);
        ITEMS.register(modBus);
        NepPneumaticContent.register(modBus);
        MachineImports.registerAdjacent(AssemblyControllerBlockEntity.class, AssemblyLineImport::create);
        PneumaticPatternEncoders.register();
        modBus.addListener(PneumaticCraftCompat::registerCapabilities);
        modBus.addListener(ModConfigEvent.Reloading.class, PneumaticCraftCompat::onConfigReload);
        NeoForge.EVENT_BUS.addListener(PneumaticCraftCompat::onReload);
        if (dist.isClient()) {
            PneumaticClientCompat.init(modBus);
        }
    }

    private static void onReload(AddReloadListenerEvent event) {
        PneumaticRecipeResolver.clearCache();
        PneumaticCraftingMachine.clearCache();
    }

    private static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == NepConfig.SPEC) {
            PneumaticCraftingMachine.clearCache();
        }
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                ModBlockEntityTypes.THERMOPNEUMATIC_PROCESSING_PLANT.get(),
                (plant, side) -> new ThermoPlantCraftingMachine(plant));
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                ModBlockEntityTypes.FLUID_MIXER.get(),
                (mixer, side) -> new FluidMixerCraftingMachine(mixer));
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                ModBlockEntityTypes.REFINERY.get(),
                (refinery, side) -> new RefineryCraftingMachine(refinery));
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                ModBlockEntityTypes.ASSEMBLY_CONTROLLER.get(),
                (controller, side) -> new AssemblyLineCraftingMachine(controller));
        registerController(
                event,
                NepPneumaticContent.PRESSURE_CONTROLLER_ENTITY.get(),
                NepPneumaticContent.PRESSURE_CONTROLLER_ITEM,
                NepPneumaticContent.PRESSURE_CONTROLLER);
        registerController(
                event,
                NepPneumaticContent.AMADRON_CONTROLLER_ENTITY.get(),
                NepPneumaticContent.AMADRON_CONTROLLER_ITEM,
                NepPneumaticContent.AMADRON_CONTROLLER);
        registerMatrix(
                event,
                NepPneumaticContent.PRESSURE_MATRIX_ENTITY.get(),
                NepPneumaticContent.PRESSURE_MATRIX_ITEM,
                NepPneumaticContent.PRESSURE_MATRIX);
    }

    private static <T extends PressureMatrixBlockEntity> void registerMatrix(
            RegisterCapabilitiesEvent event,
            BlockEntityType<T> type,
            Supplier<? extends Item> item,
            Supplier<? extends Block> block) {
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                type,
                (be, side) -> new MatrixCraftingMachine(be::readyForPatterns, be::pushMatrixPattern, item, block));
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, type, (be, context) -> be.gridNodeHost());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, (be, side) -> be.itemHandlerForSide(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, type, (be, side) -> be.fluidHandlerForSide(side));
        event.registerBlockEntity(PNCCapabilities.HEAT_EXCHANGER_BLOCK, type, (be, side) -> be.heatExchanger());
    }

    private static <T extends PneumaticControllerBlockEntity> void registerController(
            RegisterCapabilitiesEvent event,
            BlockEntityType<T> type,
            Supplier<? extends Item> item,
            Supplier<? extends Block> block) {
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                type,
                (be, side) -> new MatrixCraftingMachine(be::readyForPatterns, be::pushControllerPattern, item, block));
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, type, (be, context) -> be.gridNodeHost());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, (be, side) -> be.itemHandlerForSide(side));
    }
}
