package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.GameTestFixtures;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.pattern.EtchingPattern;
import dev.rylex.nep.pattern.FluidMixingPattern;
import dev.rylex.nep.pattern.PressureChamberPattern;
import dev.rylex.nep.pattern.ThermopneumaticPattern;
import dev.rylex.nep.pattern.encoding.EncodedIngredients;
import java.util.ArrayList;
import java.util.List;
import me.desht.pneumaticcraft.api.crafting.recipe.FluidMixerRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.PressureChamberRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.ThermoPlantRecipe;
import me.desht.pneumaticcraft.common.block.entity.compressor.CreativeCompressorBlockEntity;
import me.desht.pneumaticcraft.common.registry.ModBlocks;
import me.desht.pneumaticcraft.common.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Nep.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PressureMatrixGameTest {

    private static final String TEMPLATE = "empty_9x6x9";
    private static final String BATCH = "nep_pneumaticcraft_pressure_matrix";

    private static final BlockPos MATRIX = new BlockPos(3, 1, 4);
    private static final BlockPos ME_CONTROLLER = MATRIX.south();
    private static final BlockPos ENERGY = ME_CONTROLLER.above();
    private static final BlockPos COMPRESSOR = MATRIX.east();

    private static final int BOOT_TICKS = 60;
    private static final float SUPPLY_BAR = 15.0F;
    private static final double HOT_KELVIN = 803.0;
    private static final int HOT_ETCH_TICKS = 650;

    private PressureMatrixGameTest() {}

    private record Picked(ResourceLocation id, List<GenericStack> inputs, List<GenericStack> outputs) {}

    private static Picked pressureChamberRecipe(GameTestHelper helper) {
        Picked best = null;
        for (RecipeHolder<PressureChamberRecipe> holder : PneumaticRecipeResolver.pressureChambers(helper.getLevel())) {
            if (holder.value().getPressure() <= 0.0F) {
                continue;
            }
            Picked picked = firstOptions(holder.id(), PneumaticRecipeIngredients.pressureChamber(holder.value()));
            if (picked != null && (best == null || holder.id().compareTo(best.id()) < 0)) {
                best = picked;
            }
        }
        helper.assertTrue(best != null, "no positive-pressure Pressure Chamber recipe was loaded");
        return best;
    }

    private static Picked fluidMixerRecipe(GameTestHelper helper) {
        Picked best = null;
        for (RecipeHolder<FluidMixerRecipe> holder : PneumaticRecipeResolver.fluidMixers(helper.getLevel())) {
            Picked picked = firstOptions(holder.id(), PneumaticRecipeIngredients.fluidMixer(holder.value()));
            if (picked != null
                    && picked.outputs().get(0).what() instanceof AEFluidKey
                    && (best == null || holder.id().compareTo(best.id()) < 0)) {
                best = picked;
            }
        }
        helper.assertTrue(best != null, "no Fluid Mixer recipe with a fluid result was loaded");
        return best;
    }

    private static RecipeHolder<FluidMixerRecipe> slowMixer(GameTestHelper helper) {
        RecipeHolder<FluidMixerRecipe> best = null;
        for (RecipeHolder<FluidMixerRecipe> holder : PneumaticRecipeResolver.fluidMixers(helper.getLevel())) {
            Picked picked = firstOptions(holder.id(), PneumaticRecipeIngredients.fluidMixer(holder.value()));
            if (picked != null
                    && picked.outputs().get(0).what() instanceof AEFluidKey
                    && holder.value().getProcessingTime() > NepConfig.pneumaticcraftMatrixCraftTicks() + 40
                    && (best == null || holder.id().compareTo(best.id()) < 0)) {
                best = holder;
            }
        }
        helper.assertTrue(best != null, "no Fluid Mixer recipe slower than a craft was loaded");
        return best;
    }

    private static RecipeHolder<ThermoPlantRecipe> thermoRecipe(GameTestHelper helper) {
        RecipeHolder<ThermoPlantRecipe> best = null;
        for (RecipeHolder<ThermoPlantRecipe> holder : PneumaticRecipeResolver.thermoPlants(helper.getLevel())) {
            ThermoPlantRecipe recipe = holder.value();
            boolean fits = recipe.getRequiredPressure() >= 0.0F
                    && recipe.getRequiredPressure() < SUPPLY_BAR
                    && recipe.getOperatingTemperature().hasMin()
                    && recipe.getOperatingTemperature().getMin() > 330
                    && (!recipe.getOperatingTemperature().hasMax()
                            || recipe.getOperatingTemperature().getMax()
                                    > recipe.getOperatingTemperature().getMin() + 10)
                    && firstOptions(holder.id(), PneumaticRecipeIngredients.thermoPlant(recipe)) != null;
            if (fits && (best == null || holder.id().compareTo(best.id()) < 0)) {
                best = holder;
            }
        }
        helper.assertTrue(best != null, "no Thermopneumatic recipe with a minimum temperature was loaded");
        return best;
    }

    private static void holdTemperature(GameTestHelper helper, double[] kelvin) {
        helper.onEachTick(() -> {
            if (kelvin[0] > 0 && helper.getBlockEntity(MATRIX) instanceof PressureMatrixBlockEntity matrix) {
                matrix.heatExchanger().setTemperature(kelvin[0]);
            }
        });
    }

    private static ItemStack etchingPattern(GameTestHelper helper) {
        PcbEtching.Board board = PcbEtching.byInput(new ItemStack(ModItems.EMPTY_PCB.get()));
        helper.assertTrue(board != null, "the Empty PCB is not known as an etchable board");
        return EtchingPattern.encode(
                board.id(),
                List.of(new GenericStack(AEItemKey.of(board.item()), 1), PcbEtching.acidPerBoard()),
                GenericStack.fromItemStack(board.success()),
                List.of());
    }

    private static int boards(PressureMatrixBlockEntity matrix) {
        return GameTestFixtures.countIn(matrix.getOutputBuffer(), ModItems.UNASSEMBLED_PCB.get())
                + GameTestFixtures.countIn(matrix.getOutputBuffer(), ModItems.FAILED_PCB.get());
    }

    private static Picked firstOptions(ResourceLocation id, EncodedIngredients unit) {
        if (unit == null) {
            return null;
        }
        List<GenericStack> inputs = new ArrayList<>();
        for (List<GenericStack> options : unit.inputs()) {
            if (options.isEmpty()) {
                return null;
            }
            inputs.add(options.get(0));
        }
        return new Picked(id, inputs, unit.outputs());
    }

    private static IPatternDetails decode(GameTestHelper helper, ItemStack encoded) {
        IPatternDetails details = PatternDetailsHelper.decodePattern(encoded, helper.getLevel());
        helper.assertTrue(details != null, "the pattern did not decode");
        return details;
    }

    private static IPatternDetails chamberPattern(GameTestHelper helper, Picked picked) {
        return decode(
                helper,
                PressureChamberPattern.encode(
                        picked.id(),
                        picked.inputs(),
                        picked.outputs().get(0),
                        new ArrayList<>(
                                picked.outputs().subList(1, picked.outputs().size()))));
    }

    private static IPatternDetails mixerPattern(GameTestHelper helper, Picked picked) {
        return decode(
                helper,
                FluidMixingPattern.encode(
                        picked.id(),
                        picked.inputs(),
                        picked.outputs().get(0),
                        new ArrayList<>(
                                picked.outputs().subList(1, picked.outputs().size()))));
    }

    private static void build(GameTestHelper helper, Block matrix, boolean air) {
        GameTestFixtures.powerUp(helper, ME_CONTROLLER, ENERGY);
        helper.setBlock(MATRIX, matrix);
        if (air) {
            helper.setBlock(COMPRESSOR, ModBlocks.CREATIVE_COMPRESSOR.get());
            CreativeCompressorBlockEntity compressor = helper.getBlockEntity(COMPRESSOR);
            CompoundTag tag = compressor.saveWithoutMetadata(helper.getLevel().registryAccess());
            tag.putFloat("setpoint", SUPPLY_BAR);
            compressor.loadWithComponents(tag, helper.getLevel().registryAccess());
        }
    }

    private static boolean push(PressureMatrixBlockEntity matrix, IPatternDetails details) {
        return matrix.pushMatrixPattern(details, GameTestFixtures.inputsOf(details), Direction.NORTH);
    }

    private static int mixerTicks(GameTestHelper helper, Picked picked) {
        for (RecipeHolder<FluidMixerRecipe> holder : PneumaticRecipeResolver.fluidMixers(helper.getLevel())) {
            if (holder.id().equals(picked.id())) {
                return NepConfig.pneumaticcraftMatrixMixerRecipeTime()
                        ? holder.value().getProcessingTime()
                        : NepConfig.pneumaticcraftMatrixCraftTicks();
            }
        }
        return NepConfig.pneumaticcraftMatrixCraftTicks();
    }

    private static int finishTicks() {
        return NepConfig.pneumaticcraftMatrixCraftTicks() + 40;
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 400)
    public static void aPressureChamberRecipeCraftsWithAirBeside(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, NepPneumaticContent.PRESSURE_MATRIX.get(), true))
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    Picked picked = pressureChamberRecipe(helper);
                    helper.assertTrue(
                            push(matrix, chamberPattern(helper, picked)),
                            "the Pressure Matrix refused " + picked.id() + ": " + matrix.refusal());
                })
                .thenIdle(finishTicks())
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    Picked picked = pressureChamberRecipe(helper);
                    AEItemKey result = (AEItemKey) picked.outputs().get(0).what();
                    helper.assertTrue(!matrix.hasPending(), "the craft never finished, stalled on " + matrix.stall());
                    helper.assertTrue(
                            GameTestFixtures.countIn(matrix.getOutputBuffer(), result.getItem())
                                    >= picked.outputs().get(0).amount(),
                            "the result of " + picked.id() + " is not in the output buffer");
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 300)
    public static void aMatrixWithNoAirStallsAndKeepsTheJob(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, NepPneumaticContent.PRESSURE_MATRIX.get(), false))
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    helper.assertTrue(
                            push(matrix, chamberPattern(helper, pressureChamberRecipe(helper))),
                            "the Pressure Matrix refused a Pressure Chamber pattern: " + matrix.refusal());
                })
                .thenIdle(finishTicks())
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    helper.assertTrue(matrix.hasPending(), "the craft finished with no air supply");
                    helper.assertTrue(
                            matrix.stall() == PressureMatrixBlockEntity.Stall.NO_AIR,
                            "expected a NO_AIR stall, got " + matrix.stall());
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 600)
    public static void aFluidMixerRecipeFillsTheOutputTank(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, NepPneumaticContent.PRESSURE_MATRIX.get(), true))
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    Picked picked = fluidMixerRecipe(helper);
                    helper.assertTrue(
                            push(matrix, mixerPattern(helper, picked)),
                            "the Pressure Matrix refused " + picked.id() + ": " + matrix.refusal());
                })
                .thenIdle(mixerTicks(helper, fluidMixerRecipe(helper)) + 40)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    Picked picked = fluidMixerRecipe(helper);
                    AEFluidKey result = (AEFluidKey) picked.outputs().get(0).what();
                    long held = 0;
                    for (int tank = 0; tank < matrix.outputTanks().getTanks(); tank++) {
                        FluidStack fluid = matrix.outputTanks().getFluidInTank(tank);
                        if (result.matches(fluid)) {
                            held += fluid.getAmount();
                        }
                    }
                    helper.assertTrue(!matrix.hasPending(), "the mix never finished, stalled on " + matrix.stall());
                    helper.assertTrue(
                            held >= picked.outputs().get(0).amount(),
                            "the output tank holds " + held + "mB of " + result + " after " + picked.id());
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 800)
    public static void anEtchingPatternTurnsOutABoard(GameTestHelper helper) {
        double[] kelvin = {HOT_KELVIN};
        helper.startSequence()
                .thenExecute(() -> build(helper, NepPneumaticContent.PRESSURE_MATRIX.get(), true))
                .thenExecute(() -> holdTemperature(helper, kelvin))
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    helper.assertTrue(
                            push(matrix, decode(helper, etchingPattern(helper))),
                            "the Pressure Matrix refused an Etching Pattern: " + matrix.refusal());
                })
                .thenIdle(HOT_ETCH_TICKS)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    int whole = GameTestFixtures.countIn(matrix.getOutputBuffer(), ModItems.UNASSEMBLED_PCB.get());
                    int failed = GameTestFixtures.countIn(matrix.getOutputBuffer(), ModItems.FAILED_PCB.get());
                    helper.assertTrue(
                            whole + failed == 1,
                            "expected one etched board, found " + whole + " whole and " + failed + " failed");
                    helper.assertTrue(
                            whole == 1 ? !matrix.hasPending() : matrix.hasPending(),
                            "the job ledger does not match the board that came out");
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 800)
    public static void severalBoardsEtchAtOnceAndLeaveWhenDone(GameTestHelper helper) {
        double[] kelvin = {HOT_KELVIN};
        helper.startSequence()
                .thenExecute(() -> build(helper, NepPneumaticContent.PRESSURE_MATRIX.get(), true))
                .thenExecute(() -> holdTemperature(helper, kelvin))
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    for (int i = 0; i < 3; i++) {
                        helper.assertTrue(
                                push(matrix, decode(helper, etchingPattern(helper))),
                                "the Pressure Matrix refused an Etching Pattern: " + matrix.refusal());
                    }
                })
                .thenIdle(300)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    helper.assertTrue(
                            matrix.etchingCount() == 3, "expected 3 boards etching, found " + matrix.etchingCount());
                    helper.assertTrue(boards(matrix) == 0, "a board left before it was etched");
                })
                .thenIdle(HOT_ETCH_TICKS - 300)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    helper.assertTrue(boards(matrix) == 3, "expected 3 boards out, found " + boards(matrix));
                    helper.assertTrue(matrix.etchingCount() == 0, "the bay still holds a board");
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 800)
    public static void aColdMatrixEtchesTooSlowlyToFinishInTheHotTime(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, NepPneumaticContent.PRESSURE_MATRIX.get(), true))
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    matrix.heatExchanger().setTemperature(matrix.heatExchanger().getAmbientTemperature());
                    helper.assertTrue(
                            push(matrix, decode(helper, etchingPattern(helper))),
                            "the Pressure Matrix refused an Etching Pattern: " + matrix.refusal());
                })
                .thenIdle(HOT_ETCH_TICKS)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    helper.assertTrue(boards(matrix) == 0, "a cold board finished in the time a hot one takes");
                    helper.assertTrue(matrix.etchingCount() == 1, "the board is not etching");
                    helper.assertTrue(matrix.etchingProgress() > 0.0F, "the cold board made no progress");
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 800)
    public static void aThermopneumaticRecipeStallsColdAndRunsInsideItsRange(GameTestHelper helper) {
        double[] kelvin = {0.0};
        helper.startSequence()
                .thenExecute(() -> build(helper, NepPneumaticContent.PRESSURE_MATRIX.get(), true))
                .thenExecute(() -> holdTemperature(helper, kelvin))
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    RecipeHolder<ThermoPlantRecipe> holder = thermoRecipe(helper);
                    Picked picked = firstOptions(holder.id(), PneumaticRecipeIngredients.thermoPlant(holder.value()));
                    IPatternDetails details = decode(
                            helper,
                            ThermopneumaticPattern.encode(
                                    picked.id(),
                                    picked.inputs(),
                                    picked.outputs().get(0),
                                    new ArrayList<>(picked.outputs()
                                            .subList(1, picked.outputs().size()))));
                    helper.assertTrue(
                            push(matrix, details),
                            "the Pressure Matrix refused " + picked.id() + ": " + matrix.refusal());
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    helper.assertTrue(matrix.hasPending(), "the craft finished while the Matrix was cold");
                    helper.assertTrue(
                            matrix.stall() == PressureMatrixBlockEntity.Stall.TOO_COLD,
                            "expected a TOO_COLD stall, got " + matrix.stall());
                    kelvin[0] = thermoRecipe(helper)
                                    .value()
                                    .getOperatingTemperature()
                                    .getMin()
                            + 5;
                })
                .thenWaitUntil(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    helper.assertTrue(
                            !matrix.hasPending(),
                            "the craft never finished inside its range, stalled on " + matrix.stall());
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 600)
    public static void aFluidMixerCraftTakesTheRecipeProcessingTime(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, NepPneumaticContent.PRESSURE_MATRIX.get(), true))
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    RecipeHolder<FluidMixerRecipe> holder = slowMixer(helper);
                    Picked picked = firstOptions(holder.id(), PneumaticRecipeIngredients.fluidMixer(holder.value()));
                    helper.assertTrue(
                            push(matrix, mixerPattern(helper, picked)),
                            "the Pressure Matrix refused " + picked.id() + ": " + matrix.refusal());
                })
                .thenIdle(slowMixer(helper).value().getProcessingTime() - 20)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    helper.assertTrue(matrix.hasPending(), "the mix finished before the recipe's processing time");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    PressureMatrixBlockEntity matrix = helper.getBlockEntity(MATRIX);
                    helper.assertTrue(!matrix.hasPending(), "the mix never finished, stalled on " + matrix.stall());
                })
                .thenSucceed();
    }
}
