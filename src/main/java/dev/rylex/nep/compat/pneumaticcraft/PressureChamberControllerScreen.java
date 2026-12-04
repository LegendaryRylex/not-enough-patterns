package dev.rylex.nep.compat.pneumaticcraft;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class PressureChamberControllerScreen extends PneumaticControllerScreen {

    PressureChamberControllerScreen(PneumaticControllerMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title, ControllerKind.PRESSURE_CHAMBER, "gui.nep.pressure_chamber_controller.title");
    }

    @Override
    protected void addHelp() {
        addHelpButton("nep/pneumaticcraft/pressure-chamber-controller.md");
    }
}
