package dev.rylex.nep.client;

import dev.rylex.nep.NepIcons;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

public abstract class MatrixScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {

    protected static final int READOUT_WARN = 0xFF7A4A;

    protected static final int READOUT_X = 12;
    protected static final int LINE_ONE_Y = 22;
    protected static final int READOUT_HEIGHT = 32;
    protected static final int LINE_TWO_Y = 32;
    protected static final int LINE_THREE_Y = 42;
    protected static final int BAR_X = 12;
    protected static final int BAR_Y = 52;
    protected static final int BAR_HEIGHT = 4;

    public static final int HELP_BUTTON_INDEX = 1;

    private final List<ReadoutButton> buttons = new ArrayList<>();

    protected MatrixScreen(T menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
    }

    protected abstract ResourceLocation texture();

    protected int sheetHeight() {
        return 256;
    }

    protected abstract void renderReadoutTooltips(GuiGraphics graphics, int mouseX, int mouseY);

    public List<Rect2i> extraAreas() {
        return List.of();
    }

    protected void resetButtons() {
        buttons.clear();
    }

    protected void tickButtons() {
        for (ReadoutButton button : buttons) {
            button.tick();
        }
    }

    protected int borderWidth() {
        return 4;
    }

    protected int readoutRight() {
        return imageWidth - 12;
    }

    protected int barWidth() {
        return readoutRight() - READOUT_X;
    }

    protected ReadoutButton addRightButton(
            int index, Component glyph, String nameKey, String hintKey, Runnable action) {
        ReadoutButton button = addRenderableWidget(new ReadoutButton(
                leftPos + imageWidth - index * ReadoutButton.SIZE - borderWidth() - 4 * index,
                topPos + borderWidth(),
                glyph,
                Component.translatable(nameKey),
                Component.translatable(hintKey),
                action));
        buttons.add(button);
        return button;
    }

    protected ReadoutButton addHelpButton(String page) {
        return addRightButton(
                HELP_BUTTON_INDEX, NepIcons.HELP, "gui.nep.help", "gui.nep.help.hint", () -> NepGuide.open(page));
    }

    protected void sendButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    protected static float clamp01(float value) {
        return Math.min(1.0F, Math.max(0.0F, value));
    }

    protected void drawTrailing(GuiGraphics graphics, Component text, int y, int occupiedUntil, int colour) {
        int x = readoutRight() - font.width(text);
        if (x < occupiedUntil + 6) {
            return;
        }
        graphics.drawString(font, text, x, y, colour, false);
    }

    protected String trim(Component text, int width) {
        String plain = text.getString();
        if (font.width(plain) <= width) {
            return plain;
        }
        return font.plainSubstrByWidth(plain, Math.max(0, width - font.width("…"))) + "…";
    }

    protected void drawProgressBar(GuiGraphics graphics, float progress, int track, int fill) {
        graphics.fill(BAR_X, BAR_Y, BAR_X + barWidth(), BAR_Y + BAR_HEIGHT, 0xFF000000 | track);
        int filled = Math.round(barWidth() * clamp01(progress));
        if (filled > 0) {
            graphics.fill(BAR_X, BAR_Y, BAR_X + filled, BAR_Y + BAR_HEIGHT, 0xFF000000 | fill);
        }
    }

    protected boolean within(int mouseX, int mouseY, int x, int y, int width, int height) {
        int localX = mouseX - leftPos;
        int localY = mouseY - topPos;
        return localX >= x && localX < x + width && localY >= y && localY < y + height;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(texture(), leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, sheetHeight());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        renderReadoutTooltips(graphics, mouseX, mouseY);
    }
}
