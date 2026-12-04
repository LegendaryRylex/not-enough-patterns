package dev.rylex.nep.compat.occultism;

import appeng.api.stacks.GenericStack;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepIcons;
import dev.rylex.nep.client.GuiTheme;
import dev.rylex.nep.client.MatrixScreen;
import dev.rylex.nep.client.ReadoutButton;
import dev.rylex.nep.util.MissingStacks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class BoundSpiritMatrixScreen extends MatrixScreen<BoundSpiritMatrixMenu> {

    private static final ResourceLocation TEXTURE = Nep.id("textures/gui/bound_spirit_matrix.png");

    private static final String THEME = "bound_spirit_matrix";
    private static final int TEXT_X = 14;
    private static final int ROW_ONE = 23;
    private static final int ROW_TWO = 33;
    private static final int ROW_THREE = 43;
    private static final int BUTTON_Y = 5;
    private static final int BAR_TOP = 53;
    private static final int BAR_THICK = 2;

    private static int labelColour() {
        return GuiTheme.label(THEME, 0xF0F2F6);
    }

    private static int textColour() {
        return GuiTheme.readout(THEME, 0xF2E8D0);
    }

    private static int dimColour() {
        return GuiTheme.colour(THEME, "readout_dim", 0xC8A882);
    }

    private static int barTrack() {
        return GuiTheme.colour(THEME, "bar_track", 0x18300A);
    }

    private static int craftFill() {
        return GuiTheme.colour(THEME, "bar_fill", 0x9BE03F);
    }

    @Nullable
    private ReadoutButton clearPending;

    public BoundSpiritMatrixScreen(BoundSpiritMatrixMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = BoundSpiritMatrixMenu.WIDTH;
        this.imageHeight = BoundSpiritMatrixMenu.HEIGHT;
    }

    @Override
    protected ResourceLocation texture() {
        return TEXTURE;
    }

    @Override
    protected int readoutRight() {
        return imageWidth - TEXT_X;
    }

    @Override
    protected void drawProgressBar(GuiGraphics graphics, float progress, int track, int fill) {
        int width = readoutRight() - TEXT_X;
        graphics.fill(TEXT_X, BAR_TOP, TEXT_X + width, BAR_TOP + BAR_THICK, 0xFF000000 | track);
        int filled = Math.round(width * clamp01(progress));
        if (filled > 0) {
            graphics.fill(TEXT_X, BAR_TOP, TEXT_X + filled, BAR_TOP + BAR_THICK, 0xFF000000 | fill);
        }
    }

    @Override
    protected void init() {
        super.init();
        resetButtons();
        addHelpButton("nep/occultism/bound-spirit-matrix.md");
        clearPending = addRightButton(
                2,
                NepIcons.REMOVE,
                "gui.nep.clear_pending",
                "gui.nep.clear_pending.hint",
                () -> sendButton(BoundSpiritMatrixMenu.BUTTON_CLEAR_PENDING));
        addRightButton(
                3,
                NepIcons.DOWN,
                "gui.nep.clear_buffer",
                "gui.nep.clear_buffer.hint",
                () -> sendButton(BoundSpiritMatrixMenu.BUTTON_CLEAR_BUFFER));
        seatButtons();
    }

    private void seatButtons() {
        for (GuiEventListener child : children()) {
            if (child instanceof ReadoutButton button) {
                button.setY(topPos + BUTTON_Y);
            }
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        BoundSpiritMatrixBlockEntity matrix = menu.matrix();
        if (clearPending != null) {
            clearPending.active = matrix != null
                    && (matrix.hasPending() || matrix.refusal() != BoundSpiritMatrixBlockEntity.Refusal.NONE);
        }
        tickButtons();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(
                font, Component.translatable("gui.nep.bound_spirit_matrix.title"), 8, 7, labelColour(), false);
        graphics.drawString(
                font,
                Component.translatable("gui.nep.bound_spirit_matrix.input"),
                BoundSpiritMatrixMenu.INPUT_X,
                BoundSpiritMatrixMenu.INPUT_Y - 11,
                labelColour(),
                false);
        graphics.drawString(
                font,
                Component.translatable("container.inventory"),
                BoundSpiritMatrixMenu.INV_X,
                BoundSpiritMatrixMenu.INV_Y - 11,
                labelColour(),
                false);

        BoundSpiritMatrixBlockEntity matrix = menu.matrix();
        if (matrix == null) {
            return;
        }

        graphics.drawString(font, statusLine(matrix), TEXT_X, ROW_ONE, statusColour(matrix), false);

        ItemStack making = matrix.activeResult();
        Component craftingLabel = Component.translatable("gui.nep.bound_spirit_matrix.crafting");
        graphics.drawString(font, craftingLabel, TEXT_X, ROW_TWO, dimColour(), false);
        int craftingX = TEXT_X + font.width(craftingLabel) + 4;
        long queued = matrix.pendingJobs();
        Component queuedText =
                queued > 0 ? Component.translatable("gui.nep.bound_spirit_matrix.queued", queued) : Component.empty();
        int nameLimit = readoutRight() - craftingX - (queued > 0 ? font.width(queuedText) + 6 : 0);
        Component craftingName = making.isEmpty()
                ? Component.translatable("gui.nep.bound_spirit_matrix.crafting.idle")
                : making.getHoverName();
        String craftingText = trim(craftingName, nameLimit);
        graphics.drawString(
                font, craftingText, craftingX, ROW_TWO, making.isEmpty() ? dimColour() : textColour(), false);
        if (queued > 0) {
            drawTrailing(graphics, queuedText, ROW_TWO, craftingX + font.width(craftingText), dimColour());
        }

        Component workLine = Component.translatable(
                making.isEmpty()
                        ? (matrix.hasChannelFault() || matrix.hasPowerFault()
                                ? "gui.nep.bound_spirit_matrix.work.offline"
                                : "gui.nep.bound_spirit_matrix.work.idle")
                        : "gui.nep.bound_spirit_matrix.work."
                                + matrix.activeKind().id());
        graphics.drawString(font, workLine, TEXT_X, ROW_THREE, dimColour(), false);
        if (!making.isEmpty()) {
            drawTrailing(
                    graphics,
                    Component.translatable("gui.nep.bound_spirit_matrix.craft_time", matrix.craftTicks()),
                    ROW_THREE,
                    TEXT_X + font.width(workLine),
                    dimColour());
        }

        drawProgressBar(graphics, matrix.craftProgress(), barTrack(), craftFill());
    }

    private static Component faultLine(
            BoundSpiritMatrixBlockEntity.Stall stall, BoundSpiritMatrixBlockEntity.Refusal refusal) {
        String key =
                switch (stall) {
                    case NONE -> null;
                    case INGREDIENTS -> "gui.nep.bound_spirit_matrix.stall.ingredients";
                    case NO_SPIRIT -> "gui.nep.bound_spirit_matrix.stall.no_spirit";
                    case OUTPUT_FULL -> "gui.nep.bound_spirit_matrix.output_blocked";
                    case NO_RECIPE -> "gui.nep.bound_spirit_matrix.stall.no_recipe";
                };
        if (key != null) {
            return Component.translatable(key);
        }
        String refused =
                switch (refusal) {
                    case NONE -> null;
                    case NO_ITEM_OUTPUT -> "gui.nep.bound_spirit_matrix.refused.no_item_output";
                    case ONE_INPUT_ONLY -> "gui.nep.bound_spirit_matrix.refused.one_input_only";
                    case ITEMS_ONLY -> "gui.nep.bound_spirit_matrix.refused.items_only";
                    case UNKNOWN_RECIPE -> "gui.nep.bound_spirit_matrix.refused.unknown_recipe";
                    case NEEDS_CRUSHER -> "gui.nep.bound_spirit_matrix.refused.needs_crusher";
                    case NEEDS_CRYSTALLIZER -> "gui.nep.bound_spirit_matrix.refused.needs_crystallizer";
                    case SPIRIT_TOO_WEAK -> "gui.nep.bound_spirit_matrix.refused.spirit_too_weak";
                    case MIXED_RECIPES -> "gui.nep.bound_spirit_matrix.refused.mixed_recipes";
                    case BUFFER_FULL -> "gui.nep.bound_spirit_matrix.refused.buffer_full";
                };
        return refused == null
                ? Component.translatable("gui.nep.bound_spirit_matrix.idle")
                : Component.translatable(refused);
    }

    private static List<Component> statusHint(BoundSpiritMatrixBlockEntity matrix) {
        if (matrix.hasChannelFault()) {
            return List.of(Component.translatable("gui.nep.bound_spirit_matrix.no_network_channels.hint")
                    .withStyle(ChatFormatting.GRAY));
        }
        if (matrix.hasPowerFault()) {
            return List.of(Component.translatable("gui.nep.bound_spirit_matrix.stall.no_me_power.hint")
                    .withStyle(ChatFormatting.GRAY));
        }
        String key =
                switch (matrix.stall()) {
                    case NONE -> null;
                    case INGREDIENTS -> "gui.nep.bound_spirit_matrix.stall.ingredients.hint";
                    case NO_SPIRIT -> "gui.nep.bound_spirit_matrix.stall.no_spirit.hint";
                    case OUTPUT_FULL -> "gui.nep.bound_spirit_matrix.stall.output_full.hint";
                    case NO_RECIPE -> "gui.nep.bound_spirit_matrix.stall.no_recipe.hint";
                };
        if (key == null) {
            key = switch (matrix.refusal()) {
                case NONE -> null;
                case NEEDS_CRUSHER, NEEDS_CRYSTALLIZER, SPIRIT_TOO_WEAK ->
                    "gui.nep.bound_spirit_matrix.refused.spirit.hint";
                default -> "gui.nep.bound_spirit_matrix.refused.hint";
            };
        }
        if (key == null && matrix.isOutputBlocked()) {
            key = "gui.nep.bound_spirit_matrix.stall.output_full.hint";
        }
        return key == null ? List.of() : List.of(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }

    private static Component statusLine(BoundSpiritMatrixBlockEntity matrix) {
        if (matrix.hasChannelFault()) {
            return Component.translatable("gui.nep.bound_spirit_matrix.no_network_channels");
        }
        if (matrix.hasPowerFault()) {
            return Component.translatable("gui.nep.bound_spirit_matrix.no_network_power");
        }
        if (matrix.stall() != BoundSpiritMatrixBlockEntity.Stall.NONE
                || matrix.refusal() != BoundSpiritMatrixBlockEntity.Refusal.NONE) {
            return faultLine(matrix.stall(), matrix.refusal());
        }
        if (matrix.isOutputBlocked()) {
            return Component.translatable("gui.nep.bound_spirit_matrix.output_blocked");
        }
        if (!matrix.missingInputs().isEmpty()) {
            return Component.translatable("gui.nep.bound_spirit_matrix.missing");
        }
        if (matrix.activeResult().isEmpty()) {
            return Component.translatable("gui.nep.bound_spirit_matrix.idle");
        }
        return Component.translatable("gui.nep.bound_spirit_matrix.crafting_now");
    }

    private static boolean faulted(BoundSpiritMatrixBlockEntity matrix) {
        return matrix.stall() != BoundSpiritMatrixBlockEntity.Stall.NONE
                || matrix.refusal() != BoundSpiritMatrixBlockEntity.Refusal.NONE
                || matrix.isOutputBlocked()
                || matrix.hasPowerFault()
                || matrix.hasChannelFault()
                || !matrix.missingInputs().isEmpty();
    }

    private static int statusColour(BoundSpiritMatrixBlockEntity matrix) {
        if (faulted(matrix)) {
            return READOUT_WARN;
        }
        return matrix.activeResult().isEmpty() ? dimColour() : textColour();
    }

    @Override
    protected void renderReadoutTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        BoundSpiritMatrixBlockEntity matrix = menu.matrix();
        if (matrix == null) {
            return;
        }
        if (bookSlotTooltip(graphics, matrix, BoundSpirit.Work.CRUSHER, BoundSpiritMatrixMenu.CRUSHER_Y, mouseX, mouseY)
                || bookSlotTooltip(
                        graphics,
                        matrix,
                        BoundSpirit.Work.CRYSTALLIZER,
                        BoundSpiritMatrixMenu.CRYSTALLIZER_Y,
                        mouseX,
                        mouseY)) {
            return;
        }
        if (!within(mouseX, mouseY, TEXT_X, ROW_ONE - 1, barWidth(), READOUT_HEIGHT)) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(statusLine(matrix));
        lines.addAll(statusHint(matrix));
        ItemStack making = matrix.activeResult();
        if (!making.isEmpty()) {
            lines.add(Component.translatable("gui.nep.bound_spirit_matrix.crafting_tooltip", making.getHoverName())
                    .withStyle(ChatFormatting.GRAY));
        }
        long queued = matrix.pendingJobs();
        if (queued > 0) {
            lines.add(Component.translatable("gui.nep.bound_spirit_matrix.queued_tooltip", queued)
                    .withStyle(ChatFormatting.GRAY));
        }
        List<GenericStack> missing = matrix.missingInputs();
        if (!missing.isEmpty()) {
            lines.add(Component.translatable("gui.nep.bound_spirit_matrix.missing"));
            for (GenericStack stack : missing) {
                lines.add(MissingStacks.describe(stack).withStyle(ChatFormatting.GRAY));
            }
        }
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    private boolean bookSlotTooltip(
            GuiGraphics graphics,
            BoundSpiritMatrixBlockEntity matrix,
            BoundSpirit.Work work,
            int y,
            int mouseX,
            int mouseY) {
        if (matrix.spirit(work) != null || !within(mouseX, mouseY, BoundSpiritMatrixMenu.BOOK_X, y, 16, 16)) {
            return false;
        }
        graphics.renderComponentTooltip(
                font,
                List.of(
                        Component.translatable("gui.nep.bound_spirit_matrix.book." + work.getSerializedName()),
                        Component.translatable("gui.nep.bound_spirit_matrix.book." + work.getSerializedName() + ".hint")
                                .withStyle(ChatFormatting.GRAY)),
                mouseX,
                mouseY);
        return true;
    }
}
