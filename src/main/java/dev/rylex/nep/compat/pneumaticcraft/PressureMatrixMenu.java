package dev.rylex.nep.compat.pneumaticcraft;

import dev.rylex.nep.menu.MachineMenu;
import dev.rylex.nep.menu.MachineSlot;
import dev.rylex.nep.menu.ManualCraftMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public class PressureMatrixMenu extends MachineMenu implements ManualCraftMenu {

    static final int BUTTON_CLEAR_PENDING = 1;
    static final int BUTTON_CLEAR_BUFFER = 3;

    static final int WIDTH = 254;
    static final int HEIGHT = 232;

    static final int INPUT_X = 8;
    static final int INPUT_Y = 80;
    static final int INPUT_COLUMNS = 6;
    static final int INPUT_ROWS = 3;
    static final int TANK_X = 172;
    static final int TANK_Y = 22;
    static final int TANK_WIDTH = 17;
    static final int TANK_HEIGHT = 52;
    static final int TANK_STEP = 19;
    static final int OUTPUT_X = 138;
    static final int OUTPUT_Y = 80;
    static final int OUTPUT_COLUMNS = 3;
    static final int INV_X = 46;
    static final int INV_Y = 150;
    static final int INPUT_LABEL_Y = 65;
    static final int OUTPUT_LABEL_Y = 65;
    static final int OUTPUT_LABEL_X = 135;
    static final int INV_LABEL_Y = 139;

    @Nullable
    private final PressureMatrixBlockEntity matrix;

    private final BlockPos pos;

    public PressureMatrixMenu(int windowId, Inventory playerInv, BlockPos pos) {
        super(NepPneumaticContent.MATRIX_MENU.get(), windowId);
        this.pos = pos;
        this.matrix = playerInv.player.level().getBlockEntity(pos) instanceof PressureMatrixBlockEntity be ? be : null;

        IItemHandler input =
                matrix != null ? matrix.getInputBuffer() : new ItemStackHandler(PressureMatrixBlockEntity.INPUT_SLOTS);
        for (int row = 0; row < INPUT_ROWS; row++) {
            for (int col = 0; col < INPUT_COLUMNS; col++) {
                addSlot(new MachineSlot(input, row * INPUT_COLUMNS + col, INPUT_X + col * 18, INPUT_Y + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return matrix != null && matrix.manualDemandFor(stack) > 0;
                    }

                    @Override
                    public int getMaxStackSize(ItemStack stack) {
                        return matrix == null
                                ? super.getMaxStackSize(stack)
                                : Math.min(
                                        super.getMaxStackSize(stack),
                                        getItem().getCount() + matrix.manualDemandFor(stack));
                    }
                });
            }
        }
        IItemHandler output = matrix != null
                ? matrix.getOutputBuffer()
                : new ItemStackHandler(PressureMatrixBlockEntity.OUTPUT_SLOTS);
        for (int col = 0; col < PressureMatrixBlockEntity.OUTPUT_SLOTS; col++) {
            addSlot(
                    new MachineSlot(
                            output,
                            col,
                            OUTPUT_X + (col % OUTPUT_COLUMNS) * 18,
                            OUTPUT_Y + (col / OUTPUT_COLUMNS) * 18) {
                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            return false;
                        }
                    });
        }

        addPlayerInventory(playerInv, INV_X, INV_Y);
    }

    @Nullable
    PressureMatrixBlockEntity matrix() {
        return matrix;
    }

    @Override
    public BlockPos machinePos() {
        return pos;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (matrix == null) {
            return false;
        }
        if (id == BUTTON_CLEAR_PENDING) {
            matrix.clearPending();
            return true;
        }
        if (id == BUTTON_CLEAR_BUFFER) {
            matrix.clearBufferTo(player);
            return true;
        }
        return false;
    }

    @Override
    protected boolean movePlayerStackIntoMachine(ItemStack stack) {
        return matrix != null && moveItemStackTo(stack, 0, PressureMatrixBlockEntity.INPUT_SLOTS, false);
    }

    @Override
    public boolean stillValid(Player player) {
        return withinReach(player, matrix);
    }
}
