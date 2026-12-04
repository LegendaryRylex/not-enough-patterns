package dev.rylex.nep.compat.pneumaticcraft;

import static dev.rylex.nep.GameTestFixtures.inputsOf;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.GameTestFixtures;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepItems;
import dev.rylex.nep.pattern.RecipePattern;
import dev.rylex.nep.pattern.encoding.EncodedIngredients;
import dev.rylex.nep.pattern.encoding.PatternConverters;
import dev.rylex.nep.pattern.encoding.PatternOrigin;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import me.desht.pneumaticcraft.api.crafting.recipe.FluidMixerRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.RefineryRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.ThermoPlantRecipe;
import me.desht.pneumaticcraft.common.block.entity.processing.FluidMixerBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.RefineryControllerBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.ThermoPlantBlockEntity;
import me.desht.pneumaticcraft.common.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Nep.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PneumaticCraftingMachineGameTest {

    private static final String TEMPLATE = "empty_9x6x9";
    private static final String BATCH = "nep_pneumaticcraft";

    private static final BlockPos MACHINE = new BlockPos(4, 1, 4);

    private PneumaticCraftingMachineGameTest() {}

    private record Picked<R extends Recipe<?>>(RecipeHolder<R> holder, EncodedIngredients unit) {}

    private static <R extends Recipe<?>> Picked<R> pick(
            GameTestHelper helper,
            List<RecipeHolder<R>> candidates,
            Function<R, EncodedIngredients> unitOf,
            Predicate<R> wanted,
            String what) {
        Picked<R> best = null;
        for (RecipeHolder<R> holder : candidates) {
            EncodedIngredients unit = unitOf.apply(holder.value());
            if (unit == null || !wanted.test(holder.value())) {
                continue;
            }
            if (best == null || holder.id().compareTo(best.holder().id()) < 0) {
                best = new Picked<>(holder, unit);
            }
        }
        helper.assertTrue(best != null, "no " + what + " recipe was loaded");
        return best;
    }

    private static List<GenericStack> firstOptions(EncodedIngredients unit) {
        List<GenericStack> inputs = new ArrayList<>();
        for (List<GenericStack> slot : unit.inputs()) {
            inputs.add(slot.get(0));
        }
        return inputs;
    }

    private static IPatternDetails processing(GameTestHelper helper, EncodedIngredients unit) {
        IPatternDetails details = PatternDetailsHelper.decodePattern(
                PatternDetailsHelper.encodeProcessingPattern(firstOptions(unit), unit.outputs()), helper.getLevel());
        helper.assertTrue(details != null, "the processing pattern did not decode");
        return details;
    }

    private static ICraftingMachine machine(GameTestHelper helper, String name) {
        PneumaticCraftingMachine.clearCache();
        PneumaticRecipeResolver.clearCache();
        return GameTestFixtures.craftingMachine(helper, MACHINE, name + " exposed no crafting machine capability");
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void thermoPlantTakesFluidAndItemInOnePush(GameTestHelper helper) {
        Picked<ThermoPlantRecipe> picked = pick(
                helper,
                PneumaticRecipeResolver.thermoPlants(helper.getLevel()),
                PneumaticRecipeIngredients::thermoPlant,
                recipe -> recipe.getInputFluid().isPresent()
                        && recipe.getInputItem().isPresent()
                        && !recipe.getInputItem().get().isEmpty(),
                "fluid and item thermopneumatic");
        helper.setBlock(
                MACHINE, ModBlocks.THERMOPNEUMATIC_PROCESSING_PLANT.get().defaultBlockState());
        ICraftingMachine machine = machine(helper, "the Thermopneumatic Processing Plant");
        IPatternDetails pattern = processing(helper, picked.unit());

        helper.assertTrue(machine.pushPattern(pattern, inputsOf(pattern), Direction.UP), "the plant refused the push");

        ThermoPlantBlockEntity plant = (ThermoPlantBlockEntity) helper.getBlockEntity(MACHINE);
        helper.assertFalse(plant.getInputTank().getFluid().isEmpty(), "the input tank stayed empty");
        helper.assertFalse(plant.getInputItemHandler().getStackInSlot(0).isEmpty(), "the input slot stayed empty");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void thermoPlantWaitsWhileItsTankHoldsAnotherFluid(GameTestHelper helper) {
        Picked<ThermoPlantRecipe> picked = pick(
                helper,
                PneumaticRecipeResolver.thermoPlants(helper.getLevel()),
                PneumaticRecipeIngredients::thermoPlant,
                recipe -> recipe.getInputFluid().isPresent()
                        && !recipe.getInputFluid().get().test(new FluidStack(Fluids.WATER, 1000)),
                "non-water thermopneumatic");
        helper.setBlock(
                MACHINE, ModBlocks.THERMOPNEUMATIC_PROCESSING_PLANT.get().defaultBlockState());
        ICraftingMachine machine = machine(helper, "the Thermopneumatic Processing Plant");
        ThermoPlantBlockEntity plant = (ThermoPlantBlockEntity) helper.getBlockEntity(MACHINE);
        int water = plant.getInputTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(water > 0, "the plant takes no water, so this test cannot stage a foreign fluid");
        IPatternDetails pattern = processing(helper, picked.unit());

        helper.assertFalse(
                machine.pushPattern(pattern, inputsOf(pattern), Direction.UP),
                "the plant took a push while its tank held water");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void fluidMixerPutsEachFluidInItsOwnTank(GameTestHelper helper) {
        Picked<FluidMixerRecipe> picked = pick(
                helper,
                PneumaticRecipeResolver.fluidMixers(helper.getLevel()),
                PneumaticRecipeIngredients::fluidMixer,
                recipe -> true,
                "fluid mixer");
        helper.setBlock(MACHINE, ModBlocks.FLUID_MIXER.get().defaultBlockState());
        ICraftingMachine machine = machine(helper, "the Fluid Mixer");
        IPatternDetails pattern = processing(helper, picked.unit());

        helper.assertTrue(machine.pushPattern(pattern, inputsOf(pattern), Direction.UP), "the mixer refused the push");

        FluidMixerBlockEntity mixer = (FluidMixerBlockEntity) helper.getBlockEntity(MACHINE);
        FluidStack first = mixer.getInputTank1().getFluid();
        FluidStack second = mixer.getInputTank2().getFluid();
        helper.assertFalse(first.isEmpty() || second.isEmpty(), "both input tanks should hold a fluid");
        helper.assertFalse(FluidStack.isSameFluidSameComponents(first, second), "both fluids landed in the same tank");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void refineryHoldsAPatternBackUntilItsStackIsTall(GameTestHelper helper) {
        Picked<RefineryRecipe> picked = pick(
                helper,
                PneumaticRecipeResolver.refineries(helper.getLevel()),
                PneumaticRecipeIngredients::refinery,
                recipe -> recipe.getOutputs().size() == 2,
                "two-output refinery");
        helper.setBlock(MACHINE, ModBlocks.REFINERY.get().defaultBlockState());
        ICraftingMachine machine = machine(helper, "the Refinery Controller");
        IPatternDetails pattern = processing(helper, picked.unit());

        helper.assertFalse(
                machine.pushPattern(pattern, inputsOf(pattern), Direction.UP),
                "a Refinery with no outputs took a two-output recipe");

        helper.setBlock(MACHINE.above(), ModBlocks.REFINERY_OUTPUT.get().defaultBlockState());
        helper.setBlock(MACHINE.above(2), ModBlocks.REFINERY_OUTPUT.get().defaultBlockState());
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(
                    machine.pushPattern(pattern, inputsOf(pattern), Direction.UP),
                    "a Refinery with two outputs refused a two-output recipe");
            RefineryControllerBlockEntity refinery = (RefineryControllerBlockEntity) helper.getBlockEntity(MACHINE);
            helper.assertFalse(refinery.getInputTank().getFluid().isEmpty(), "the input tank stayed empty");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void aNamedRecipeEncodesWithItsByproducts(GameTestHelper helper) {
        Picked<FluidMixerRecipe> picked = pick(
                helper,
                PneumaticRecipeResolver.fluidMixers(helper.getLevel()),
                PneumaticRecipeIngredients::fluidMixer,
                recipe -> !recipe.getOutputFluid().isEmpty()
                        && !recipe.getOutputItem().isEmpty(),
                "fluid and item fluid mixer");
        ItemStack bare = PatternDetailsHelper.encodeProcessingPattern(
                firstOptions(picked.unit()), picked.unit().outputs());

        ItemStack converted = PatternConverters.convertQuietly(
                PatternOrigin.ofRecipe(picked.holder().id()), bare, helper.getLevel());

        helper.assertTrue(
                converted != null && converted.is(NepItems.FLUID_MIXING_PATTERN.get()),
                "the recipe did not encode a Fluid Mixing Pattern: " + converted);
        IPatternDetails details = PatternDetailsHelper.decodePattern(converted, helper.getLevel());
        helper.assertTrue(details instanceof RecipePattern, "the Fluid Mixing Pattern did not decode");
        helper.assertTrue(
                details.getOutputs().size() == 2
                        && details.getOutputs().get(0).what() instanceof AEFluidKey
                        && details.getOutputs().get(1).what() instanceof AEItemKey,
                "the pattern should promise the fluid and then the item: " + details.getOutputs());
        helper.succeed();
    }
}
