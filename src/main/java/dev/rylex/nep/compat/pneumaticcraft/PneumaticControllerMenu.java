package dev.rylex.nep.compat.pneumaticcraft;

import dev.rylex.nep.menu.MachineMenu;
import dev.rylex.nep.menu.MachineSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public class PneumaticControllerMenu extends MachineMenu {

    static final int BUTTON_CLEAR_PENDING = 1;
    static final int BUTTON_CLEAR_BUFFER = 3;

    static final int WIDTH = 248;
    static final int HEIGHT = 222;

    static final int INPUT_X = 8;
    static final int INPUT_Y = 70;
    static final int INPUT_COLUMNS = 9;
    static final int INPUT_ROWS = 3;
    static final int OUTPUT_X = 185;
    static final int OUTPUT_Y = 70;
    static final int OUTPUT_COLUMNS = 3;
    static final int INV_X = 44;
    static final int INV_Y = 138;

    @Nullable
    private final PneumaticControllerBlockEntity controller;

    public PneumaticControllerMenu(int windowId, Inventory playerInv, BlockPos pos) {
        super(NepPneumaticContent.CONTROLLER_MENU.get(), windowId);
        this.controller =
                playerInv.player.level().getBlockEntity(pos) instanceof PneumaticControllerBlockEntity be ? be : null;

        IItemHandler input = controller != null
                ? controller.getInputBuffer()
                : new ItemStackHandler(PneumaticControllerBlockEntity.INPUT_SLOTS);
        for (int row = 0; row < INPUT_ROWS; row++) {
            for (int col = 0; col < INPUT_COLUMNS; col++) {
                addSlot(new MachineSlot(input, row * INPUT_COLUMNS + col, INPUT_X + col * 18, INPUT_Y + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return controller != null && controller.manualDemandFor(stack) > 0;
                    }

                    @Override
                    public int getMaxStackSize(ItemStack stack) {
                        return controller == null
                                ? super.getMaxStackSize(stack)
                                : Math.min(
                                        super.getMaxStackSize(stack),
                                        getItem().getCount() + controller.manualDemandFor(stack));
                    }
                });
            }
        }

        IItemHandler output = controller != null
                ? controller.getOutputBuffer()
                : new ItemStackHandler(PneumaticControllerBlockEntity.OUTPUT_SLOTS);
        for (int col = 0; col < PneumaticControllerBlockEntity.OUTPUT_SLOTS; col++) {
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
    PneumaticControllerBlockEntity controller() {
        return controller;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (controller == null) {
            return false;
        }
        if (id == BUTTON_CLEAR_PENDING) {
            controller.clearPending();
            return true;
        }
        if (id == BUTTON_CLEAR_BUFFER) {
            controller.clearBufferTo(player);
            return true;
        }
        return false;
    }

    @Override
    protected boolean movePlayerStackIntoMachine(ItemStack stack) {
        return controller != null && moveItemStackTo(stack, 0, PneumaticControllerBlockEntity.INPUT_SLOTS, false);
    }

    @Override
    public boolean stillValid(Player player) {
        return withinReach(player, controller);
    }
}
