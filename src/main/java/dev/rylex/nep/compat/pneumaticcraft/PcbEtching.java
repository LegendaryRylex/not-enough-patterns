package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.Nep;
import dev.rylex.nep.pattern.PatternStacks;
import dev.rylex.nep.pattern.RecipePattern;
import java.util.List;
import me.desht.pneumaticcraft.common.item.EmptyPCBItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

final class PcbEtching {
    private PcbEtching() {}

    private static final String PREFIX = "etching/";

    /** Etching Acid one board uses, in mB; an Etching Tank burns about this much over a board's etch. */
    private static final long ACID_PER_BOARD = 100;

    /** Etching has no data recipe, so each board item stands for one, named {@code nep:etching/<namespace>/<path>}. */
    record Board(EmptyPCBItem item, ResourceLocation id, ItemStack success, ItemStack failed) {}

    record Plan(Board board, long batch, AEItemKey boardKey, AEFluidKey acid, long acidPerBoard) {}

    private static volatile List<Board> boards;

    static List<Board> boards() {
        List<Board> known = boards;
        if (known == null) {
            known = BuiltInRegistries.ITEM.stream()
                    .filter(item -> item instanceof EmptyPCBItem)
                    .map(item -> {
                        EmptyPCBItem board = (EmptyPCBItem) item;
                        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
                        return new Board(
                                board,
                                Nep.id(PREFIX + itemId.getNamespace() + "/" + itemId.getPath()),
                                board.getSuccessItem(),
                                board.getFailedItem());
                    })
                    .filter(board -> !board.success().isEmpty())
                    .toList();
            boards = known;
        }
        return known;
    }

    @Nullable
    static Board byId(ResourceLocation id) {
        for (Board board : boards()) {
            if (board.id().equals(id)) {
                return board;
            }
        }
        return null;
    }

    @Nullable
    static Board byInput(ItemStack stack) {
        for (Board board : boards()) {
            if (stack.is(board.item())) {
                return board;
            }
        }
        return null;
    }

    static boolean isAcid(AEFluidKey key) {
        return key.getFluid().isSame(EmptyPCBItem.getEtchingFluid().getFluid());
    }

    static GenericStack acidPerBoard() {
        return new GenericStack(AEFluidKey.of(EmptyPCBItem.getEtchingFluid().getFluid()), ACID_PER_BOARD);
    }

    @Nullable
    static Plan plan(IPatternDetails pattern) {
        List<GenericStack> inputs = PatternStacks.condensedInputs(pattern);
        List<GenericStack> outputs = pattern.getOutputs();
        if (inputs == null || inputs.size() != 2 || outputs.size() != 1) {
            return null;
        }
        AEItemKey boardKey = null;
        long boards = 0;
        AEFluidKey acid = null;
        long acidTotal = 0;
        for (GenericStack input : inputs) {
            if (input.what() instanceof AEItemKey item) {
                boardKey = item;
                boards = input.amount();
            } else if (input.what() instanceof AEFluidKey fluid && isAcid(fluid)) {
                acid = fluid;
                acidTotal = input.amount();
            }
        }
        if (boardKey == null || acid == null || boards <= 0 || acidTotal % boards != 0) {
            return null;
        }
        Board board = byInput(boardKey.toStack());
        if (board == null) {
            return null;
        }
        ResourceLocation named = pattern instanceof RecipePattern encoded ? encoded.recipe() : null;
        if (named != null && !named.equals(board.id())) {
            return null;
        }
        GenericStack output = outputs.get(0);
        AEItemKey success = AEItemKey.of(board.success());
        if (success == null
                || !output.what().equals(success)
                || output.amount() != board.success().getCount() * boards) {
            return null;
        }
        return new Plan(board, boards, boardKey, acid, acidTotal / boards);
    }
}
