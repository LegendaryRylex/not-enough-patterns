package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import dev.rylex.nep.GameTestFixtures;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepItems;
import dev.rylex.nep.pattern.AssemblyLinePattern;
import dev.rylex.nep.pattern.encoding.EncodedIngredients;
import dev.rylex.nep.provider.ImportUpgradeHost;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import me.desht.pneumaticcraft.api.crafting.recipe.AssemblyRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.AssemblyRecipe.AssemblyProgramType;
import me.desht.pneumaticcraft.common.block.entity.processing.AssemblyControllerBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.AssemblyIOUnitBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.AssemblyPlatformBlockEntity;
import me.desht.pneumaticcraft.common.registry.ModBlocks;
import me.desht.pneumaticcraft.common.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder(Nep.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AssemblyLineGameTest {

    private static final String TEMPLATE = "empty_9x6x9";
    private static final String BATCH = "nep_pneumaticcraft_assembly_line";

    private static final BlockPos PLATFORM = new BlockPos(4, 1, 4);
    private static final BlockPos IMPORT = PLATFORM.west();
    private static final BlockPos EXPORT = PLATFORM.east();
    private static final BlockPos DRILL = PLATFORM.north();
    private static final BlockPos CONTROLLER = PLATFORM.south();
    private static final BlockPos CHEST = EXPORT.east();
    private static final BlockPos PROVIDER = CONTROLLER.south();
    private static final BlockPos ME_CONTROLLER = PROVIDER.south();
    private static final BlockPos ENERGY = ME_CONTROLLER.west();
    private static final BlockPos CPU = ME_CONTROLLER.east();
    private static final BlockPos DRIVE = ME_CONTROLLER.above();

    private static final int SETTLE_TICKS = 20;
    private static final int AIR = 500;
    private static final float PRESSURE = 4.5F;

    private AssemblyLineGameTest() {}

    private record Picked(RecipeHolder<AssemblyRecipe> holder, EncodedIngredients unit) {}

    private static Picked pick(GameTestHelper helper, AssemblyProgramType type) {
        Picked best = null;
        for (RecipeHolder<AssemblyRecipe> holder : PneumaticRecipeResolver.assemblies(helper.getLevel())) {
            if (holder.value().getProgramType() != type) {
                continue;
            }
            EncodedIngredients unit = PneumaticRecipeIngredients.assembly(holder.value());
            if (unit == null || !(unit.inputs().get(0).get(0).what() instanceof AEItemKey)) {
                continue;
            }
            if (best == null || holder.id().compareTo(best.holder().id()) < 0) {
                best = new Picked(holder, unit);
            }
        }
        helper.assertTrue(best != null, "no " + type + " assembly recipe was loaded");
        return best;
    }

    private static ItemStack encode(Picked picked) {
        List<GenericStack> inputs = List.of(picked.unit().inputs().get(0).get(0));
        List<GenericStack> outputs = picked.unit().outputs();
        return AssemblyLinePattern.encode(
                picked.holder().id(), inputs, outputs.get(0), new ArrayList<>(outputs.subList(1, outputs.size())));
    }

    private static IPatternDetails decode(GameTestHelper helper, Picked picked) {
        IPatternDetails details = PatternDetailsHelper.decodePattern(encode(picked), helper.getLevel());
        helper.assertTrue(details != null, "the Assembly Line pattern did not decode");
        return details;
    }

    private static boolean push(GameTestHelper helper, IPatternDetails details) {
        AssemblyControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
        return new AssemblyLineCraftingMachine(controller)
                .pushPattern(details, GameTestFixtures.inputsOf(details), Direction.NORTH);
    }

    private static GameTestSequence build(GameTestHelper helper, Item program, boolean air) {
        return helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(PLATFORM, ModBlocks.ASSEMBLY_PLATFORM.get());
                    helper.setBlock(IMPORT, ModBlocks.ASSEMBLY_IO_UNIT_IMPORT.get());
                    helper.setBlock(EXPORT, ModBlocks.ASSEMBLY_IO_UNIT_EXPORT.get());
                    helper.setBlock(DRILL, ModBlocks.ASSEMBLY_DRILL.get());
                    helper.setBlock(CONTROLLER, ModBlocks.ASSEMBLY_CONTROLLER.get());
                    helper.setBlock(CHEST, Blocks.CHEST);
                })
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    AssemblyControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
                    ((ItemStackHandler) controller.getItemHandler(null)).setStackInSlot(0, new ItemStack(program));
                    if (air) {
                        helper.onEachTick(() -> {
                            if (helper.getLevel().getBlockEntity(helper.absolutePos(CONTROLLER))
                                            instanceof AssemblyControllerBlockEntity fed
                                    && fed.getPressure() < PRESSURE) {
                                fed.addAir(AIR);
                            }
                        });
                    }
                })
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    AssemblyControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
                    helper.assertTrue(
                            controller.curProgram != null, "the Assembly Controller never loaded its program");
                });
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 2400)
    public static void aDrillCraftRunsFromAPushToTheExportChest(GameTestHelper helper) {
        Picked picked = pick(helper, AssemblyProgramType.DRILL);
        GenericStack result = picked.unit().outputs().get(0);
        Item made = ((AEItemKey) result.what()).getItem();
        build(helper, ModItems.ASSEMBLY_PROGRAM_DRILL.get(), true)
                .thenWaitUntil(() -> helper.assertTrue(
                        push(helper, decode(helper, picked)),
                        "the Assembly Controller never took a DRILL pattern while a drill program is installed"))
                .thenExecute(() -> {
                    AssemblyPlatformBlockEntity platform = helper.getBlockEntity(PLATFORM);
                    helper.assertFalse(platform.getHeldStack().isEmpty(), "the input never reached the Platform");
                    helper.assertFalse(
                            push(helper, decode(helper, picked)), "a second craft was pushed onto a busy line");
                })
                .thenWaitUntil(() -> {
                    ChestBlockEntity chest = helper.getBlockEntity(CHEST);
                    int found = 0;
                    for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                        if (chest.getItem(slot).is(made)) {
                            found += chest.getItem(slot).getCount();
                        }
                    }
                    AssemblyPlatformBlockEntity platform = helper.getBlockEntity(PLATFORM);
                    AssemblyControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
                    helper.assertValueEqual(
                            (long) found,
                            result.amount(),
                            "results in the export chest (Platform holds " + platform.getHeldStack()
                                    + ", export unit holds "
                                    + ((AssemblyIOUnitBlockEntity) helper.getBlockEntity(EXPORT))
                                            .getItemHandler(null)
                                            .getStackInSlot(0)
                                    + ", "
                                    + controller.getPressure() + " bar, problem " + controller.hasProblem + ")");
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 300)
    public static void aLaserPatternIsRefusedWhileADrillProgramRuns(GameTestHelper helper) {
        build(helper, ModItems.ASSEMBLY_PROGRAM_DRILL.get(), true)
                .thenExecute(() -> {
                    helper.assertFalse(
                            push(helper, decode(helper, pick(helper, AssemblyProgramType.LASER))),
                            "the Assembly Controller took a LASER pattern under a drill program");
                    AssemblyPlatformBlockEntity platform = helper.getBlockEntity(PLATFORM);
                    helper.assertTrue(
                            platform.getHeldStack().isEmpty(), "a refused pattern left an item on the Platform");
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 300)
    public static void aLineWithoutAirTakesNoPattern(GameTestHelper helper) {
        build(helper, ModItems.ASSEMBLY_PROGRAM_DRILL.get(), false)
                .thenExecute(() -> {
                    helper.assertFalse(
                            push(helper, decode(helper, pick(helper, AssemblyProgramType.DRILL))),
                            "the Assembly Controller took a pattern with no air to run it");
                    AssemblyPlatformBlockEntity platform = helper.getBlockEntity(PLATFORM);
                    helper.assertTrue(
                            platform.getHeldStack().isEmpty(), "a refused pattern left an item on the Platform");
                })
                .thenSucceed();
    }

    private static PatternProviderBlockEntity provider(GameTestHelper helper) {
        PatternProviderBlockEntity be = helper.getBlockEntity(PROVIDER);
        helper.assertTrue(be != null, "the pattern provider block entity was missing");
        return be;
    }

    private static IGrid grid(GameTestHelper helper) {
        IGrid grid = provider(helper).getMainNode().getGrid();
        helper.assertTrue(grid != null, "the pattern provider never joined a grid");
        return grid;
    }

    private static long inNetwork(GameTestHelper helper, AEItemKey key) {
        return grid(helper)
                .getStorageService()
                .getInventory()
                .extract(key, Long.MAX_VALUE, Actionable.SIMULATE, IActionSource.empty());
    }

    private static void network(GameTestHelper helper) {
        helper.setBlock(CHEST, Blocks.AIR);
        helper.setBlock(PROVIDER, AEBlocks.PATTERN_PROVIDER.block());
        helper.setBlock(ME_CONTROLLER, AEBlocks.CONTROLLER.block());
        helper.setBlock(ENERGY, AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(CPU, AEBlocks.CRAFTING_STORAGE_1K.block());
        helper.setBlock(DRIVE, AEBlocks.DRIVE.block());
    }

    private static void outfit(GameTestHelper helper, Picked picked) {
        DriveBlockEntity drive = helper.getBlockEntity(DRIVE);
        helper.assertTrue(
                drive.getInternalInventory()
                        .addItems(AEItems.ITEM_CELL_1K.stack())
                        .isEmpty(),
                "the ME drive refused the storage cell");
        PatternProviderBlockEntity be = provider(helper);
        helper.assertTrue(
                ((ImportUpgradeHost) be)
                        .nepImportUpgrades()
                        .addItems(new ItemStack(NepItems.IMPORT_CARD.get()))
                        .isEmpty(),
                "the pattern provider refused the import card");
        helper.assertTrue(
                be.getLogic().getPatternInv().addItems(encode(picked)).isEmpty(),
                "the provider refused the Assembly Line pattern");
    }

    private static void stock(GameTestHelper helper, Picked picked) {
        GenericStack input = picked.unit().inputs().get(0).get(0);
        helper.assertValueEqual(
                grid(helper)
                        .getStorageService()
                        .getInventory()
                        .insert(input.what(), input.amount(), Actionable.MODULATE, IActionSource.empty()),
                input.amount(),
                "the input " + input + " the network accepted (grid of "
                        + grid(helper).size() + " nodes, booting "
                        + grid(helper).getPathingService().isNetworkBooting() + ", controller "
                        + grid(helper).getPathingService().getControllerState() + ", drive cell "
                        + ((DriveBlockEntity) helper.getBlockEntity(DRIVE)).getCellStatus(0) + ")");
    }

    private static Future<ICraftingPlan> plan(GameTestHelper helper, AEItemKey result, long amount) {
        IGridNode node = provider(helper).getMainNode().getNode();
        helper.assertTrue(node != null, "the pattern provider had no grid node to plan from");
        ICraftingSimulationRequester requester = new ICraftingSimulationRequester() {
            @Override
            public IActionSource getActionSource() {
                return IActionSource.empty();
            }

            @Override
            public IGridNode getGridNode() {
                return node;
            }
        };
        helper.assertTrue(
                grid(helper).getCraftingService().isCraftable(result),
                "the network never saw the Assembly result as craftable");
        return grid(helper)
                .getCraftingService()
                .beginCraftingCalculation(
                        helper.getLevel(), requester, result, amount, CalculationStrategy.REPORT_MISSING_ITEMS);
    }

    private static void submit(GameTestHelper helper, Future<ICraftingPlan> future) {
        helper.assertTrue(future.isDone(), "the crafting calculation had not finished in time");
        ICraftingPlan computed;
        try {
            computed = future.get();
        } catch (Exception e) {
            throw new AssertionError("the crafting calculation failed: " + e, e);
        }
        helper.assertTrue(!computed.simulation(), "the plan was missing ingredients the network should have had");
        ICraftingSubmitResult submitted =
                grid(helper).getCraftingService().submitJob(computed, null, null, false, IActionSource.empty());
        helper.assertTrue(submitted.successful(), "the crafting job was refused: " + submitted.errorCode());
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 2400)
    public static void anImportCardCollectsTheResultWithoutTheExportUnitsHelp(GameTestHelper helper) {
        Picked picked = pick(helper, AssemblyProgramType.DRILL);
        GenericStack result = picked.unit().outputs().get(0);
        AEItemKey made = (AEItemKey) result.what();
        AtomicReference<Future<ICraftingPlan>> pending = new AtomicReference<>();
        AtomicLong started = new AtomicLong();
        build(helper, ModItems.ASSEMBLY_PROGRAM_DRILL.get(), true)
                .thenExecute(() -> network(helper))
                .thenIdle(SETTLE_TICKS * 3)
                .thenExecute(() -> outfit(helper, picked))
                .thenIdle(SETTLE_TICKS * 3)
                .thenExecute(() -> stock(helper, picked))
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> pending.set(plan(helper, made, result.amount())))
                .thenIdle(SETTLE_TICKS * 3)
                .thenExecute(() -> {
                    submit(helper, pending.get());
                    started.set(helper.getTick());
                })
                .thenWaitUntil(() -> {
                    AssemblyPlatformBlockEntity platform = helper.getBlockEntity(PLATFORM);
                    AssemblyIOUnitBlockEntity export = helper.getBlockEntity(EXPORT);
                    helper.assertValueEqual(
                            inNetwork(helper, made),
                            result.amount(),
                            "results back in the network (Platform holds " + platform.getHeldStack()
                                    + ", export unit holds "
                                    + export.getItemHandler(null).getStackInSlot(0) + ")");
                })
                .thenExecute(() -> Nep.LOGGER.info(
                        "Assembly Line craft returned through the Import Card {} ticks after the job was submitted",
                        helper.getTick() - started.get()))
                .thenWaitUntil(() -> {
                    AssemblyIOUnitBlockEntity export = helper.getBlockEntity(EXPORT);
                    helper.assertTrue(
                            export.isIdle(),
                            "the export IO Unit never went back to idle after the card took the result");
                    helper.assertTrue(
                            export.getItemHandler(null).getStackInSlot(0).isEmpty(),
                            "the export IO Unit is holding an item");
                })
                .thenSucceed();
    }
}
