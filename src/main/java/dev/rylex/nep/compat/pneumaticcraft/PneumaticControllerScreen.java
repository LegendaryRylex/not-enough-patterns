package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.stacks.GenericStack;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepIcons;
import dev.rylex.nep.client.GuiTheme;
import dev.rylex.nep.client.MatrixScreen;
import dev.rylex.nep.client.ReadoutButton;
import dev.rylex.nep.compat.pneumaticcraft.PneumaticControllerBlockEntity.Refusal;
import dev.rylex.nep.compat.pneumaticcraft.PneumaticControllerBlockEntity.Stall;
import dev.rylex.nep.util.MissingStacks;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

abstract class PneumaticControllerScreen extends MatrixScreen<PneumaticControllerMenu> {

    private static final String KEY = "gui.nep.pneumatic_controller.";

    private static final int TITLE_ON_PANEL = 0x26292B;
    private static final int READOUT_TEXT = 0xE8ECEE;
    private static final int READOUT_DIM = 0xA4AEB4;

    private static final int LINE_ONE_Y = 25;
    private static final int LINE_TWO_Y = 35;
    private static final int LINE_THREE_Y = 45;
    private static final int BAR_Y = 55;

    private static final int BAR_TRACK = 0x1E2427;
    private static final int PROGRESS_FILL = 0x4FC04A;

    private final ResourceLocation texture;
    private final Component panelTitle;
    private final String themeId;

    @Nullable
    private ReadoutButton clearPending;

    PneumaticControllerScreen(
            PneumaticControllerMenu menu, Inventory playerInv, Component title, ControllerKind kind, String titleKey) {
        super(menu, playerInv, title);
        this.imageWidth = PneumaticControllerMenu.WIDTH;
        this.imageHeight = PneumaticControllerMenu.HEIGHT;
        this.themeId = kind.id();
        this.texture = Nep.id("textures/gui/" + kind.id() + ".png");
        this.panelTitle = Component.translatable(titleKey);
    }

    static PneumaticControllerScreen create(PneumaticControllerMenu menu, Inventory playerInv, Component title) {
        PneumaticControllerBlockEntity controller = menu.controller();
        ControllerKind kind = controller == null ? ControllerKind.PRESSURE_CHAMBER : controller.kind();
        return switch (kind) {
            case PRESSURE_CHAMBER -> new PressureChamberControllerScreen(menu, playerInv, title);
            case AMADRON -> new AmadronControllerScreen(menu, playerInv, title);
        };
    }

    protected abstract void addHelp();

    @Override
    protected ResourceLocation texture() {
        return texture;
    }

    @Override
    protected void init() {
        super.init();
        resetButtons();
        addHelp();
        clearPending = addRightButton(
                2,
                NepIcons.REMOVE,
                "gui.nep.clear_pending",
                "gui.nep.clear_pending.hint",
                () -> sendButton(PneumaticControllerMenu.BUTTON_CLEAR_PENDING));
        addRightButton(
                3,
                NepIcons.DOWN,
                "gui.nep.clear_buffer",
                "gui.nep.clear_buffer.hint",
                () -> sendButton(PneumaticControllerMenu.BUTTON_CLEAR_BUFFER));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        PneumaticControllerBlockEntity controller = menu.controller();
        if (clearPending != null) {
            clearPending.active =
                    controller != null && (controller.hasPending() || controller.refusal() != Refusal.NONE);
        }
        tickButtons();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        PneumaticControllerBlockEntity controller = menu.controller();
        int label = GuiTheme.label(themeId, TITLE_ON_PANEL);
        int readoutText = GuiTheme.readout(themeId, READOUT_TEXT);
        int readoutDim = GuiTheme.colour(themeId, "readout_dim", READOUT_DIM);
        graphics.drawString(font, panelTitle, 8, 7, label, false);
        graphics.drawString(
                font,
                Component.translatable("container.inventory"),
                PneumaticControllerMenu.INV_X,
                PneumaticControllerMenu.INV_Y - 11,
                label,
                false);
        if (controller == null) {
            return;
        }

        graphics.drawString(
                font,
                statusLine(controller),
                READOUT_X,
                LINE_ONE_Y,
                statusColour(controller, readoutText, readoutDim),
                false);

        ItemStack making = controller.activeResult();
        Component craftingLabel = Component.translatable(KEY + "crafting");
        graphics.drawString(font, craftingLabel, READOUT_X, LINE_TWO_Y, readoutDim, false);
        int craftingX = READOUT_X + font.width(craftingLabel) + 4;
        long queued = controller.pendingJobs();
        Component queuedText = queued > 0 ? Component.translatable(KEY + "queued", queued) : Component.empty();
        int nameLimit = readoutRight() - craftingX - (queued > 0 ? font.width(queuedText) + 6 : 0);
        Component craftingName =
                making.isEmpty() ? Component.translatable(KEY + "crafting.idle") : making.getHoverName();
        String craftingText = trim(craftingName, nameLimit);
        graphics.drawString(
                font, craftingText, craftingX, LINE_TWO_Y, making.isEmpty() ? readoutDim : readoutText, false);
        if (queued > 0) {
            drawTrailing(graphics, queuedText, LINE_TWO_Y, craftingX + font.width(craftingText), readoutDim);
        }

        graphics.drawString(
                font,
                trim(controller.detailLine(), readoutRight() - READOUT_X),
                READOUT_X,
                LINE_THREE_Y,
                readoutDim,
                false);
        drawBar(
                graphics,
                controller.craftProgress(),
                GuiTheme.colour(themeId, "bar_track", BAR_TRACK),
                GuiTheme.colour(themeId, "bar_fill", PROGRESS_FILL));
    }

    private void drawBar(GuiGraphics graphics, float progress, int track, int fill) {
        graphics.fill(BAR_X, BAR_Y, BAR_X + barWidth(), BAR_Y + BAR_HEIGHT, 0xFF000000 | track);
        int filled = Math.round(barWidth() * clamp01(progress));
        if (filled > 0) {
            graphics.fill(BAR_X, BAR_Y, BAR_X + filled, BAR_Y + BAR_HEIGHT, 0xFF000000 | fill);
        }
    }

    private static Component statusLine(PneumaticControllerBlockEntity controller) {
        if (controller.hasChannelFault()) {
            return Component.translatable(KEY + "no_network_channels");
        }
        if (controller.hasPowerFault()) {
            return Component.translatable(KEY + "no_network_power");
        }
        String fault = faultKey(controller);
        if (fault != null) {
            return Component.translatable(fault);
        }
        if (controller.isOutputBlocked()) {
            return Component.translatable(KEY + "stall.output_full");
        }
        if (!controller.missingInputs().isEmpty()) {
            return Component.translatable(KEY + "missing");
        }
        return Component.translatable(controller.activeResult().isEmpty() ? KEY + "idle" : KEY + "working");
    }

    @Nullable
    private static String faultKey(PneumaticControllerBlockEntity controller) {
        if (controller.stall() != Stall.NONE) {
            return KEY + "stall." + controller.stall().name().toLowerCase(Locale.ROOT);
        }
        if (controller.refusal() != Refusal.NONE) {
            return KEY + "refused." + controller.refusal().name().toLowerCase(Locale.ROOT);
        }
        return null;
    }

    private static int statusColour(PneumaticControllerBlockEntity controller, int text, int dim) {
        if (faultKey(controller) != null
                || controller.isOutputBlocked()
                || controller.hasPowerFault()
                || controller.hasChannelFault()
                || !controller.missingInputs().isEmpty()) {
            return READOUT_WARN;
        }
        return controller.activeResult().isEmpty() ? dim : text;
    }

    @Override
    protected void renderReadoutTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        PneumaticControllerBlockEntity controller = menu.controller();
        if (controller == null || !within(mouseX, mouseY, READOUT_X, LINE_ONE_Y, barWidth(), READOUT_HEIGHT)) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(statusLine(controller));
        String hint = null;
        if (controller.hasChannelFault()) {
            hint = KEY + "no_network_channels.hint";
        } else if (controller.hasPowerFault()) {
            hint = KEY + "no_network_power.hint";
        } else if (faultKey(controller) != null) {
            hint = faultKey(controller) + ".hint";
        } else if (controller.isOutputBlocked()) {
            hint = KEY + "stall.output_full.hint";
        }
        if (hint != null) {
            lines.add(Component.translatable(hint).withStyle(ChatFormatting.GRAY));
        }
        lines.add(controller.detailLine().copy().withStyle(ChatFormatting.GRAY));
        long queued = controller.pendingJobs();
        if (queued > 0) {
            lines.add(Component.translatable(KEY + "queued_tooltip", queued).withStyle(ChatFormatting.GRAY));
        }
        List<GenericStack> missing = controller.missingInputs();
        if (!missing.isEmpty()) {
            lines.add(Component.translatable(KEY + "missing"));
            for (GenericStack stack : missing) {
                lines.add(MissingStacks.describe(stack).withStyle(ChatFormatting.GRAY));
            }
        }
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }
}
