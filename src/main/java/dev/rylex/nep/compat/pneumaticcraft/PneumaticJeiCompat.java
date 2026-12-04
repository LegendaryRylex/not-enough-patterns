package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.compat.jei.JeiTransferSource;
import dev.rylex.nep.compat.jei.ManualTransferHandler;
import dev.rylex.nep.pattern.encoding.EncodedIngredients;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import me.desht.pneumaticcraft.api.crafting.recipe.AmadronRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.AssemblyRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.FluidMixerRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.PressureChamberRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.RefineryRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.ThermoPlantRecipe;
import me.desht.pneumaticcraft.common.recipes.amadron.AmadronOffer;
import me.desht.pneumaticcraft.common.thirdparty.jei.JEIEtchingTankCategory;
import me.desht.pneumaticcraft.common.thirdparty.jei.RecipeTypes;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class PneumaticJeiCompat {
    private PneumaticJeiCompat() {}

    private static final IdIndex<ThermoPlantRecipe> THERMO_PLANT_IDS =
            new IdIndex<>(PneumaticRecipeResolver::thermoPlants);
    private static final IdIndex<FluidMixerRecipe> FLUID_MIXER_IDS =
            new IdIndex<>(PneumaticRecipeResolver::fluidMixers);
    private static final IdIndex<RefineryRecipe> REFINERY_IDS = new IdIndex<>(PneumaticRecipeResolver::refineries);
    private static final IdIndex<PressureChamberRecipe> PRESSURE_CHAMBER_IDS =
            new IdIndex<>(PneumaticRecipeResolver::pressureChambers);
    private static final IdIndex<AssemblyRecipe> ASSEMBLY_IDS = new IdIndex<>(PneumaticRecipeResolver::assemblies);

    public static void addManualTransfers(
            IRecipeTransferRegistration registration, IRecipeTransferHandlerHelper helper) {
        registration.addRecipeTransferHandler(
                new ManualTransferHandler<>(
                        PressureMatrixMenu.class,
                        NepPneumaticContent.MATRIX_MENU.get(),
                        RecipeTypes.PRESSURE_CHAMBER,
                        helper,
                        (recipe, level) -> PressureMatrixBlockEntity.manualRequirements(recipe),
                        PRESSURE_CHAMBER_IDS::id),
                RecipeTypes.PRESSURE_CHAMBER);
    }

    public static JeiTransferSource source() {
        return new JeiTransferSource() {
            @Override
            public void addTransfers(TransferCollector collector) {
                collector.addUnwrapped(RecipeTypes.THERMO_PLANT, PneumaticJeiCompat::thermoPlant, THERMO_PLANT_IDS::id);
                collector.addUnwrapped(RecipeTypes.FLUID_MIXER, PneumaticJeiCompat::fluidMixer, FLUID_MIXER_IDS::id);
                collector.addUnwrapped(RecipeTypes.REFINERY, PneumaticJeiCompat::refinery, REFINERY_IDS::id);
                collector.addUnwrapped(
                        RecipeTypes.PRESSURE_CHAMBER, PneumaticJeiCompat::pressureChamber, PRESSURE_CHAMBER_IDS::id);
                collector.addUnwrapped(RecipeTypes.ASSEMBLY, PneumaticJeiCompat::assembly, ASSEMBLY_IDS::id);
                collector.addUnwrapped(
                        RecipeTypes.AMADRON_TRADE, PneumaticJeiCompat::amadron, PneumaticJeiCompat::amadronId);
                collector.addUnwrapped(
                        RecipeTypes.ETCHING_TANK, PneumaticJeiCompat::etching, PneumaticJeiCompat::etchingId);
            }

            @Override
            public void addCatalysts(IRecipeCatalystRegistration registration) {
                if (NepConfig.pneumaticcraftPressureMatrix()) {
                    ItemStack matrix = new ItemStack(NepPneumaticContent.PRESSURE_MATRIX_ITEM.get());
                    registration.addRecipeCatalyst(matrix, RecipeTypes.PRESSURE_CHAMBER);
                    registration.addRecipeCatalyst(matrix, RecipeTypes.FLUID_MIXER);
                    registration.addRecipeCatalyst(matrix, RecipeTypes.UV_LIGHT_BOX);
                    registration.addRecipeCatalyst(matrix, RecipeTypes.ETCHING_TANK);
                    if (NepConfig.pneumaticcraftMatrixThermoPlant()) {
                        registration.addRecipeCatalyst(matrix, RecipeTypes.THERMO_PLANT);
                    }
                }
            }
        };
    }

    @Nullable
    private static EncodedIngredients thermoPlant(ThermoPlantRecipe recipe, Level level) {
        return NepConfig.pneumaticcraftThermoPlantPatterns() ? PneumaticRecipeIngredients.thermoPlant(recipe) : null;
    }

    @Nullable
    private static EncodedIngredients fluidMixer(FluidMixerRecipe recipe, Level level) {
        return NepConfig.pneumaticcraftFluidMixingPatterns() ? PneumaticRecipeIngredients.fluidMixer(recipe) : null;
    }

    @Nullable
    private static EncodedIngredients refinery(RefineryRecipe recipe, Level level) {
        return NepConfig.pneumaticcraftRefinery() ? PneumaticRecipeIngredients.refinery(recipe) : null;
    }

    @Nullable
    private static EncodedIngredients pressureChamber(PressureChamberRecipe recipe, Level level) {
        return NepConfig.pneumaticcraftPressureChamberPatterns()
                ? PneumaticRecipeIngredients.pressureChamber(recipe)
                : null;
    }

    @Nullable
    private static EncodedIngredients assembly(AssemblyRecipe recipe, Level level) {
        return NepConfig.pneumaticcraftAssemblyLine() ? PneumaticRecipeIngredients.assembly(recipe) : null;
    }

    @Nullable
    private static EncodedIngredients amadron(AmadronRecipe offer, Level level) {
        return NepConfig.pneumaticcraftAmadronController() ? PneumaticRecipeIngredients.amadron(offer) : null;
    }

    @Nullable
    private static EncodedIngredients etching(JEIEtchingTankCategory.EtchingTankRecipe recipe, Level level) {
        PcbEtching.Board board = etchingBoard(recipe);
        if (!NepConfig.pneumaticcraftPressureMatrix() || board == null) {
            return null;
        }
        AEItemKey boardKey = AEItemKey.of(board.item());
        GenericStack success = GenericStack.fromItemStack(board.success());
        if (boardKey == null || success == null) {
            return null;
        }
        return new EncodedIngredients(
                List.of(List.of(new GenericStack(boardKey, 1)), List.of(PcbEtching.acidPerBoard())), List.of(success));
    }

    @Nullable
    private static ResourceLocation etchingId(JEIEtchingTankCategory.EtchingTankRecipe recipe, Level level) {
        PcbEtching.Board board = etchingBoard(recipe);
        return board == null ? null : board.id();
    }

    @Nullable
    private static PcbEtching.Board etchingBoard(JEIEtchingTankCategory.EtchingTankRecipe recipe) {
        for (ItemStack stack : recipe.input().getItems()) {
            PcbEtching.Board board = PcbEtching.byInput(stack);
            if (board != null) {
                return board;
            }
        }
        return null;
    }

    @Nullable
    private static ResourceLocation amadronId(AmadronRecipe recipe, Level level) {
        return recipe instanceof AmadronOffer offer ? offer.getOfferId() : null;
    }

    private static final class IdIndex<R extends Recipe<?>> {
        private record Snapshot<R extends Recipe<?>>(List<RecipeHolder<R>> source, Map<R, ResourceLocation> ids) {}

        private final Function<Level, List<RecipeHolder<R>>> candidates;
        private volatile Snapshot<R> snapshot = new Snapshot<>(List.of(), Map.of());

        IdIndex(Function<Level, List<RecipeHolder<R>>> candidates) {
            this.candidates = candidates;
        }

        @Nullable
        ResourceLocation id(R recipe, Level level) {
            List<RecipeHolder<R>> source = candidates.apply(level);
            Snapshot<R> current = snapshot;
            if (current.source() != source) {
                Map<R, ResourceLocation> ids = new IdentityHashMap<>();
                for (RecipeHolder<R> holder : source) {
                    ids.putIfAbsent(holder.value(), holder.id());
                }
                current = new Snapshot<>(source, ids);
                snapshot = current;
            }
            return current.ids().get(recipe);
        }
    }
}
