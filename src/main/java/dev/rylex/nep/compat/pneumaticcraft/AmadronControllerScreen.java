package dev.rylex.nep.compat.pneumaticcraft;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class AmadronControllerScreen extends PneumaticControllerScreen {

    AmadronControllerScreen(PneumaticControllerMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title, ControllerKind.AMADRON, "gui.nep.amadron_controller.title");
    }

    @Override
    protected void addHelp() {
        addHelpButton("nep/pneumaticcraft/amadron-controller.md");
    }
}
