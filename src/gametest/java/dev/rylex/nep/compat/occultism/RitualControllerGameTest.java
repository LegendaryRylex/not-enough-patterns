package dev.rylex.nep.compat.occultism;

import appeng.api.AECapabilities;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.core.definitions.AEBlocks;
import com.klikli_dev.modonomicon.api.multiblock.Multiblock;
import com.klikli_dev.occultism.common.blockentity.GoldenSacrificialBowlBlockEntity;
import com.klikli_dev.occultism.crafting.recipe.RitualRecipe;
import com.klikli_dev.occultism.registry.OccultismBlocks;
import com.klikli_dev.occultism.registry.OccultismEntities;
import com.klikli_dev.occultism.registry.OccultismItems;
import dev.rylex.nep.Nep;
import dev.rylex.nep.machine.IncidentalComponents;
import dev.rylex.nep.pattern.RitualPattern;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

@GameTestHolder(Nep.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RitualControllerGameTest {

    private static final String TEMPLATE = "empty_9x6x9";
    private static final String BATCH = "nep_ritual_controller";

    private static final BlockPos CENTRE = new BlockPos(4, 1, 4);
    private static final BlockPos CONTROLLER = new BlockPos(4, 4, 4);
    private static final BlockPos ME_CONTROLLER = CONTROLLER.east();
    private static final BlockPos ENERGY = ME_CONTROLLER.above();
    private static final List<BlockPos> BOWLS = List.of(
            new BlockPos(0, 1, 0),
            new BlockPos(1, 1, 0),
            new BlockPos(7, 1, 0),
            new BlockPos(8, 1, 0),
            new BlockPos(0, 1, 8),
            new BlockPos(8, 1, 8));

    private static final ResourceLocation CRUSHER_BOOK = Nep.id("ritual/infuse_foliot_crusher");
    private static final ResourceLocation MATRIX = Nep.id("ritual/bound_spirit_matrix");
    private static final ResourceLocation BUDDING_AMETHYST =
            ResourceLocation.fromNamespaceAndPath("occultism", "ritual/misc_budding_amethyst");
    private static final ResourceLocation SUMMON_CRUSHER =
            ResourceLocation.fromNamespaceAndPath("occultism", "ritual/summon_foliot_crusher");
    private static final ResourceLocation SUMMON_LUMBERJACK =
            ResourceLocation.fromNamespaceAndPath("occultism", "ritual/summon_foliot_lumberjack");
    private static final ResourceLocation BAT_FAMILIAR =
            ResourceLocation.fromNamespaceAndPath("occultism", "ritual/familiar_bat");
    private static final ResourceLocation RANDOM_ANIMAL =
            ResourceLocation.fromNamespaceAndPath("occultism", "ritual/possess_random_animal_common");
    private static final TagKey<EntityType<?>> PIGS =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "pigs"));

    private static final int BOOT_TICKS = 60;

    private RitualControllerGameTest() {}

    private static RitualControllerBlockEntity controller(GameTestHelper helper, BoundSpirit.Tier tier) {
        helper.setBlock(CONTROLLER, NepOccultismContent.CONTROLLER.get());
        helper.setBlock(ME_CONTROLLER, AEBlocks.CONTROLLER.block());
        helper.setBlock(ENERGY, AEBlocks.CREATIVE_ENERGY_CELL.block());
        RitualControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
        if (tier != null) {
            controller
                    .book()
                    .setStackInSlot(0, SpiritInfusedBookItem.of(new BoundSpirit(tier, BoundSpirit.Work.CRUSHER)));
        }
        return controller;
    }

    private static void pentacle(GameTestHelper helper, ResourceLocation ritual) {
        RecipeHolder<RitualRecipe> holder = OccultismRituals.byId(helper.getLevel(), ritual);
        helper.assertTrue(holder != null, ritual + " is not loaded");
        Multiblock pentacle = holder.value().getPentacle();
        pentacle.place(helper.getLevel(), helper.absolutePos(CENTRE), Rotation.NONE);
        for (BlockPos bowl : BOWLS) {
            helper.setBlock(bowl, OccultismBlocks.SACRIFICIAL_BOWL.get().defaultBlockState());
        }
    }

    private static List<ItemStack> crusherBookInputs() {
        return List.of(
                new ItemStack(OccultismItems.BOOK_OF_BINDING_BOUND_FOLIOT.get()),
                new ItemStack(Items.IRON_INGOT),
                new ItemStack(Items.GOLD_INGOT),
                new ItemStack(Items.COPPER_INGOT),
                new ItemStack(OccultismItems.SILVER_INGOT.get()),
                new ItemStack(OccultismItems.BOOK_OF_BINDING_EMPTY.get()));
    }

    private static IPatternDetails ritualPattern(
            GameTestHelper helper, ResourceLocation ritual, List<GenericStack> template, ItemStack result) {
        ItemStack encoded = RitualPattern.encode(ritual, template, GenericStack.fromItemStack(result));
        IPatternDetails pattern = PatternDetailsHelper.decodePattern(encoded, helper.getLevel());
        helper.assertTrue(pattern instanceof RitualPattern, "the test ritual pattern did not decode");
        return pattern;
    }

    private static boolean push(
            GameTestHelper helper, ResourceLocation ritual, List<ItemStack> stacks, ItemStack result) {
        List<GenericStack> template = new ArrayList<>();
        for (ItemStack stack : stacks) {
            template.add(new GenericStack(AEItemKey.of(stack), stack.getCount()));
        }
        IPatternDetails pattern = ritualPattern(helper, ritual, template, result);
        ICraftingMachine machine = helper.getLevel()
                .getCapability(AECapabilities.CRAFTING_MACHINE, helper.absolutePos(CONTROLLER), Direction.NORTH);
        helper.assertTrue(machine != null, "the Ritual Controller offers no crafting machine");
        KeyCounter inputs = new KeyCounter();
        for (ItemStack stack : stacks) {
            inputs.add(AEItemKey.of(stack.copy()), stack.getCount());
        }
        return machine.pushPattern(pattern, new KeyCounter[] {inputs}, Direction.NORTH);
    }

    private static ItemStack crusherBook(BoundSpirit.Tier tier) {
        return SpiritInfusedBookItem.of(new BoundSpirit(tier, BoundSpirit.Work.CRUSHER));
    }

    private static boolean outputHolds(RitualControllerBlockEntity controller, BoundSpirit expected) {
        for (int slot = 0; slot < controller.getOutputBuffer().getSlots(); slot++) {
            if (expected.equals(
                    controller.getOutputBuffer().getStackInSlot(slot).get(NepOccultismContent.BOUND_SPIRIT.get()))) {
                return true;
            }
        }
        return false;
    }

    private static boolean outputHoldsStack(RitualControllerBlockEntity controller, ItemStack expected) {
        for (int slot = 0; slot < controller.getOutputBuffer().getSlots(); slot++) {
            if (ItemStack.isSameItemSameComponents(controller.getOutputBuffer().getStackInSlot(slot), expected)) {
                return true;
            }
        }
        return false;
    }

    private static ItemStack soulGem(EntityType<?> held) {
        ItemStack gem = new ItemStack(OccultismItems.SOUL_GEM_ITEM.get());
        CompoundTag entity = new CompoundTag();
        entity.putString("id", EntityType.getKey(held).toString());
        gem.set(DataComponents.ENTITY_DATA, CustomData.of(entity));
        return gem;
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 1600)
    public static void controllerRunsARitualPatternOnTheRealPentacle(GameTestHelper helper) {
        pentacle(helper, CRUSHER_BOOK);
        RitualControllerBlockEntity controller = controller(helper, BoundSpirit.Tier.MARID);
        BoundSpirit expected = new BoundSpirit(BoundSpirit.Tier.FOLIOT, BoundSpirit.Work.CRUSHER);
        helper.startSequence()
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> helper.assertTrue(
                        push(helper, CRUSHER_BOOK, crusherBookInputs(), crusherBook(BoundSpirit.Tier.FOLIOT)),
                        "the Controller refused a foliot ritual with a marid book bound"))
                .thenWaitUntil(() -> helper.assertTrue(
                        outputHolds(controller, expected),
                        "the Controller has not collected the foliot crusher book yet; stall " + controller.stall()
                                + ", refusal " + controller.refusal()))
                .thenExecute(() -> {
                    helper.assertTrue(controller.pendingJobs() == 0, "the finished ritual is still owed");
                    helper.assertTrue(
                            helper.getBlockEntity(CENTRE) instanceof GoldenSacrificialBowlBlockEntity golden
                                    && golden.getCurrentRitualRecipe() == null,
                            "the golden bowl is still running a ritual");
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 1600)
    public static void controllerSummonsASpiritForAFlameOfAutomation(GameTestHelper helper) {
        pentacle(helper, SUMMON_CRUSHER);
        RitualControllerBlockEntity controller = controller(helper, BoundSpirit.Tier.MARID);
        RecipeHolder<RitualRecipe> summon = OccultismRituals.byId(helper.getLevel(), SUMMON_CRUSHER);
        helper.assertTrue(summon != null, "the foliot crusher summoning is not loaded");
        ItemStack flame = OccultismRituals.output(summon.value(), helper.getLevel());
        helper.assertTrue(
                flame.is(OccultismItems.FLAME_AUTOMATION.get()),
                "a summoning ritual did not promise a Flame of Automation");
        List<ItemStack> inputs = List.of(
                new ItemStack(OccultismItems.BOOK_OF_BINDING_BOUND_FOLIOT.get()),
                new ItemStack(Items.IRON_INGOT),
                new ItemStack(Items.GOLD_INGOT),
                new ItemStack(Items.COPPER_INGOT),
                new ItemStack(OccultismItems.SILVER_INGOT.get()));
        helper.startSequence()
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> helper.assertTrue(
                        push(helper, SUMMON_CRUSHER, inputs, flame),
                        "the Controller refused a summoning pattern; refusal " + controller.refusal()))
                .thenWaitUntil(() -> helper.assertTrue(
                        outputHoldsStack(controller, flame),
                        "the Controller has not collected the Flame of Automation yet; stall " + controller.stall()
                                + ", refusal " + controller.refusal()))
                .thenExecute(() -> {
                    helper.assertTrue(controller.pendingJobs() == 0, "the finished summoning is still owed");
                    helper.assertEntityPresent(OccultismEntities.FOLIOT.get());
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 1600)
    public static void aBookOfCallingFromAGoldenBowlGoesToTheNetwork(GameTestHelper helper) {
        summonLumberjack(helper, null);
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 400)
    public static void aBookOfCallingFromAChaliceGoesToTheNetwork(GameTestHelper helper) {
        summonLumberjack(helper, OccultismBlocks.ELDRITCH_CHALICE.get());
    }

    private static void summonLumberjack(GameTestHelper helper, @Nullable Block centre) {
        pentacle(helper, SUMMON_LUMBERJACK);
        if (centre != null) {
            helper.setBlock(CENTRE, centre);
        }
        RitualControllerBlockEntity controller = controller(helper, BoundSpirit.Tier.MARID);
        RecipeHolder<RitualRecipe> summon = OccultismRituals.byId(helper.getLevel(), SUMMON_LUMBERJACK);
        helper.assertTrue(summon != null, "the foliot lumberjack summoning is not loaded");
        ItemStack flame = OccultismRituals.output(summon.value(), helper.getLevel());
        List<ItemStack> inputs = new ArrayList<>();
        inputs.add(new ItemStack(OccultismItems.BOOK_OF_BINDING_BOUND_FOLIOT.get()));
        for (Ingredient ingredient : summon.value().getIngredients()) {
            inputs.add(ingredient.getItems()[0].copyWithCount(1));
        }
        helper.startSequence()
                .thenIdle(BOOT_TICKS)
                .thenExecute(() -> helper.assertTrue(
                        push(helper, SUMMON_LUMBERJACK, inputs, flame),
                        "the Controller refused the lumberjack summoning; refusal " + controller.refusal()))
                .thenWaitUntil(() -> helper.assertTrue(
                        outputHoldsStack(controller, flame),
                        "the Controller has not collected the Flame of Automation yet; stall " + controller.stall()))
                .thenExecute(() -> {
                    helper.assertTrue(
                            controller.heldExtras().stream()
                                    .anyMatch(
                                            stack -> stack.is(OccultismItems.BOOK_OF_CALLING_FOLIOT_LUMBERJACK.get())),
                            "the Book of Calling did not reach the Controller; it holds " + controller.heldExtras());
                    helper.assertItemEntityNotPresent(OccultismItems.BOOK_OF_CALLING_FOLIOT_LUMBERJACK.get());
                    helper.assertEntityPresent(OccultismEntities.FOLIOT.get());
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void flamesOfTwoSummoningsStayApart(GameTestHelper helper) {
        RecipeHolder<RitualRecipe> crusher = OccultismRituals.byId(helper.getLevel(), SUMMON_CRUSHER);
        RecipeHolder<RitualRecipe> smelter = OccultismRituals.byId(
                helper.getLevel(), ResourceLocation.fromNamespaceAndPath("occultism", "ritual/summon_foliot_smelter"));
        helper.assertTrue(crusher != null && smelter != null, "the foliot summonings are not loaded");
        AEItemKey crusherFlame = AEItemKey.of(OccultismRituals.output(crusher.value(), helper.getLevel()));
        AEItemKey smelterFlame = AEItemKey.of(OccultismRituals.output(smelter.value(), helper.getLevel()));
        helper.assertFalse(crusherFlame.equals(smelterFlame), "two summonings promised the same flame");
        helper.assertFalse(
                IncidentalComponents.equivalent(crusherFlame, smelterFlame),
                "the flames of two summonings were treated as the same item");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void familiarsAndItemUseRitualsStayUnpatternable(GameTestHelper helper) {
        for (ResourceLocation id : List.of(BAT_FAMILIAR, RANDOM_ANIMAL)) {
            RecipeHolder<RitualRecipe> holder = OccultismRituals.byId(helper.getLevel(), id);
            helper.assertTrue(holder != null, id + " is not loaded");
            helper.assertFalse(
                    OccultismRituals.patternable(holder.value(), helper.getLevel()), id + " was offered as a pattern");
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void aRitualAboveTheBoundSpiritsTierIsRefused(GameTestHelper helper) {
        RitualControllerBlockEntity controller = controller(helper, BoundSpirit.Tier.FOLIOT);
        RecipeHolder<RitualRecipe> matrix = OccultismRituals.byId(helper.getLevel(), MATRIX);
        helper.assertTrue(matrix != null, "the Bound Spirit Matrix ritual is not loaded");
        List<ItemStack> inputs = new ArrayList<>();
        inputs.add(new ItemStack(OccultismItems.BOOK_OF_BINDING_BOUND_AFRIT.get()));
        for (Ingredient ingredient : matrix.value().getIngredients()) {
            inputs.add(ingredient.getItems()[0].copyWithCount(1));
        }
        helper.assertFalse(
                push(helper, MATRIX, inputs, new ItemStack(NepOccultismContent.MATRIX_ITEM.get())),
                "a foliot book let the Controller take an afrit ritual");
        helper.assertTrue(
                controller.refusal() == RitualControllerBlockEntity.Refusal.TIER_TOO_LOW,
                "the refusal was " + controller.refusal() + " rather than the spirit's tier");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 200)
    public static void anIdleControllerShowsTheBowlItWillDrive(GameTestHelper helper) {
        RitualControllerBlockEntity controller = controller(helper, BoundSpirit.Tier.FOLIOT);
        helper.setBlock(CENTRE, OccultismBlocks.GOLDEN_SACRIFICIAL_BOWL.get().defaultBlockState());
        BlockPos golden = helper.absolutePos(CENTRE);
        helper.succeedWhen(() -> helper.assertTrue(
                golden.equals(controller.bowlPos()),
                "an idle Controller reported " + controller.bowlPos() + " instead of the golden bowl at " + golden));
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void aControllerWithoutABookTakesNoPatterns(GameTestHelper helper) {
        RitualControllerBlockEntity controller = controller(helper, null);
        helper.assertFalse(controller.readyForPatterns(), "a Controller with no book offered to take patterns");
        helper.assertFalse(
                push(helper, CRUSHER_BOOK, crusherBookInputs(), crusherBook(BoundSpirit.Tier.FOLIOT)),
                "a Controller with no book took a ritual");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void standInsAnswerOnlyForTheirOwnSacrifice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(
                SacrificeStandIns.accepts(level, PIGS, new ItemStack(Items.PIG_SPAWN_EGG)),
                "a pig spawn egg did not stand in for a pig");
        helper.assertTrue(
                SacrificeStandIns.accepts(level, PIGS, soulGem(EntityType.PIG)),
                "a soul gem holding a pig was refused");
        helper.assertFalse(
                SacrificeStandIns.accepts(level, PIGS, soulGem(EntityType.COW)), "a soul gem holding a cow stood in");
        helper.assertFalse(
                SacrificeStandIns.accepts(level, PIGS, new ItemStack(OccultismItems.SOUL_GEM_ITEM.get())),
                "an empty soul gem stood in");
        helper.assertFalse(
                SacrificeStandIns.accepts(level, PIGS, new ItemStack(Items.COW_SPAWN_EGG)),
                "a cow spawn egg stood in for a pig");
        ItemStack leftover = SacrificeStandIns.leftover(soulGem(EntityType.PIG));
        helper.assertTrue(
                leftover.is(OccultismItems.SOUL_GEM_ITEM.get()) && !leftover.has(DataComponents.ENTITY_DATA),
                "a spent soul gem did not come back empty");
        helper.assertTrue(
                SacrificeStandIns.leftover(new ItemStack(Items.PIG_SPAWN_EGG)).isEmpty(),
                "a spent spawn egg came back");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void aSacrificeRitualPlansOnlyWithAStandIn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeHolder<RitualRecipe> amethyst = OccultismRituals.byId(level, BUDDING_AMETHYST);
        helper.assertTrue(amethyst != null, "Occultism's budding amethyst ritual is not loaded");
        helper.assertTrue(amethyst.value().requiresSacrifice(), "the budding amethyst ritual no longer wants a pig");
        List<GenericStack> inputs = new ArrayList<>();
        inputs.add(GenericStack.fromItemStack(
                amethyst.value().getActivationItem().getItems()[0].copyWithCount(1)));
        for (Ingredient ingredient : amethyst.value().getIngredients()) {
            inputs.add(GenericStack.fromItemStack(ingredient.getItems()[0].copyWithCount(1)));
        }
        GenericStack result = GenericStack.fromItemStack(amethyst.value().getResultItem(level.registryAccess()));
        helper.assertTrue(
                OccultismRituals.plan(level, amethyst.value(), inputs, result) == null,
                "the ritual planned without anything standing in for its pig");
        List<GenericStack> withEgg = new ArrayList<>(inputs);
        withEgg.add(GenericStack.fromItemStack(new ItemStack(Items.PIG_SPAWN_EGG)));
        helper.assertTrue(
                OccultismRituals.plan(level, amethyst.value(), withEgg, result) != null,
                "a pig spawn egg did not complete the ritual's plan");
        helper.assertTrue(
                OccultismRituals.ingredients(level, amethyst.value()) != null,
                "the recipe viewer could not encode the sacrifice ritual");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void aRitualPatternTakesABookUnderAnyName(GameTestHelper helper) {
        List<GenericStack> template = new ArrayList<>();
        for (ItemStack stack : crusherBookInputs()) {
            template.add(GenericStack.fromItemStack(stack));
        }
        IPatternDetails pattern = ritualPattern(helper, CRUSHER_BOOK, template, crusherBook(BoundSpirit.Tier.FOLIOT));
        AEItemKey otherName = AEItemKey.of(new ItemStack(OccultismItems.BOOK_OF_BINDING_BOUND_FOLIOT.get()));
        boolean accepted = false;
        for (IPatternDetails.IInput input : pattern.getInputs()) {
            if (input.getPossibleInputs()[0].what() instanceof AEItemKey key
                    && key.getItem() == OccultismItems.BOOK_OF_BINDING_BOUND_FOLIOT.get()) {
                helper.assertFalse(key.equals(otherName), "two bound books drew the same spirit name");
                accepted = input.isValid(otherName, helper.getLevel());
                helper.assertFalse(
                        input.isValid(AEItemKey.of(Items.BOOK), helper.getLevel()),
                        "a plain book passed for a bound one");
            }
        }
        helper.assertTrue(accepted, "the pattern turned away a bound book carrying another spirit's name");
        helper.succeed();
    }
}
