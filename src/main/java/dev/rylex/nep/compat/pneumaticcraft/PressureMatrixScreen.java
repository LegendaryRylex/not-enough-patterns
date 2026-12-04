package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.stacks.GenericStack;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepIcons;
import dev.rylex.nep.client.FluidGauge;
import dev.rylex.nep.client.GuiTheme;
import dev.rylex.nep.client.MatrixScreen;
import dev.rylex.nep.client.ReadoutButton;
import dev.rylex.nep.compat.pneumaticcraft.PressureMatrixBlockEntity.Refusal;
import dev.rylex.nep.compat.pneumaticcraft.PressureMatrixBlockEntity.Stall;
import dev.rylex.nep.machine.MatrixFluidBuffer;
import dev.rylex.nep.util.MissingStacks;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import me.desht.pneumaticcraft.api.pressure.PressureTier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

final class PressureMatrixScreen extends MatrixScreen<PressureMatrixMenu> {

    private static final String KEY = "gui.nep.pressure_matrix.";
    private static final int TITLE_ON_PANEL = 0x26292B;
    private static final int READOUT_TEXT = 0xE8ECEE;
    private static final int READOUT_DIM = 0xA4AEB4;
    private static final int KELVIN_OFFSET = 273;
    private static final int LINE_ONE_Y = 25;
    private static final int LINE_TWO_Y = 35;
    private static final int LINE_THREE_Y = 45;
    private static final int BAR_Y = 55;
    private static final int READOUT_RIGHT = 164;
    private static final String THEME = PressureMatrixBlockEntity.ID;

    private static final int BAR_TRACK = 0x1E2427;
    private static final int PROGRESS_FILL = 0x4FC04A;

    private static final int DIAL_X = 222;
    private static final int DIAL_Y = 98;
    private static final int DIAL_RADIUS = 13;
    private static final int NEEDLE_LENGTH = 10;
    private static final int TICK_INNER = 8;
    private static final int TICK_OUTER = 11;
    private static final int NEEDLE = 0x1E1E1E;
    private static final int TARGET = 0x2F5FA8;
    private static final float MIN_PRESSURE = -1.0F;
    private static final float SWEEP_START_DEGREES = 240.0F;
    private static final float SWEEP_DEGREES = 300.0F;
    private static final float DIAL_ZERO = 1.0F / 8.0F;
    private static final float DIAL_DANGER = 6.0F / 8.0F;
    private static final int HEAT_X = 206;
    private static final int HEAT_Y = 120;
    private static final int HEAT_WIDTH = 33;
    private static final int HEAT_HEIGHT = 5;
    private static final int HEAT_TARGET_HEIGHT = 2;
    private static final int HEAT_FRAME = 2;
    private static final int HEAT_AMBIENT_COLUMN = 8;
    private static final int HEAT_COLD = 173;
    private static final int HEAT_AMBIENT = 300;
    private static final int HEAT_HOT = 873;

    private final ResourceLocation texture;
    private final Component panelTitle;

    @Nullable
    private ReadoutButton clearPending;

    PressureMatrixScreen(PressureMatrixMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = PressureMatrixMenu.WIDTH;
        this.imageHeight = PressureMatrixMenu.HEIGHT;
        this.texture = Nep.id("textures/gui/" + PressureMatrixBlockEntity.ID + ".png");
        this.panelTitle = Component.translatable("gui.nep." + PressureMatrixBlockEntity.ID + ".title");
    }

    private void addHelp() {
        addHelpButton("nep/pneumaticcraft/pressure-matrix.md");
    }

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
                () -> sendButton(PressureMatrixMenu.BUTTON_CLEAR_PENDING));
        addRightButton(
                3,
                NepIcons.DOWN,
                "gui.nep.clear_buffer",
                "gui.nep.clear_buffer.hint",
                () -> sendButton(PressureMatrixMenu.BUTTON_CLEAR_BUFFER));
    }

    @Override
    protected int readoutRight() {
        return READOUT_RIGHT;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        PressureMatrixBlockEntity matrix = menu.matrix();
        if (clearPending != null) {
            clearPending.active = matrix != null && (matrix.hasPending() || matrix.refusal() != Refusal.NONE);
        }
        tickButtons();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        PressureMatrixBlockEntity matrix = menu.matrix();
        if (matrix == null) {
            return;
        }
        for (int tank = 0; tank < tankCount(matrix); tank++) {
            FluidGauge.draw(
                    graphics,
                    tankFluid(matrix, tank),
                    leftPos + PressureMatrixMenu.TANK_X + tank * PressureMatrixMenu.TANK_STEP,
                    topPos + PressureMatrixMenu.TANK_Y + PressureMatrixMenu.TANK_HEIGHT,
                    PressureMatrixMenu.TANK_WIDTH,
                    PressureMatrixMenu.TANK_HEIGHT,
                    tankCapacity(matrix));
        }
        drawDial(graphics, matrix);
        drawHeatGauge(graphics, matrix);
    }

    private void drawDial(GuiGraphics graphics, PressureMatrixBlockEntity matrix) {
        PressureTier tier = dialTier(matrix);
        int cx = leftPos + DIAL_X;
        int cy = topPos + DIAL_Y;
        float needed = matrix.pressureNeeded();
        if (needed > 0.0F) {
            double target = dialAngle(needed, tier);
            line(
                    graphics,
                    cx + (int) Math.round(Math.cos(target) * TICK_INNER),
                    cy - (int) Math.round(Math.sin(target) * TICK_INNER),
                    cx + (int) Math.round(Math.cos(target) * TICK_OUTER),
                    cy - (int) Math.round(Math.sin(target) * TICK_OUTER),
                    0xFF000000 | GuiTheme.colour(THEME, "dial_target", TARGET));
        }
        double angle = dialAngle(matrix.pressure(), tier);
        line(
                graphics,
                cx,
                cy,
                cx + (int) Math.round(Math.cos(angle) * NEEDLE_LENGTH),
                cy - (int) Math.round(Math.sin(angle) * NEEDLE_LENGTH),
                0xFF000000 | GuiTheme.colour(THEME, "dial_needle", NEEDLE));
    }

    private void drawHeatGauge(GuiGraphics graphics, PressureMatrixBlockEntity matrix) {
        int x = leftPos + HEAT_X;
        int y = topPos + HEAT_Y;
        if (matrix.thermoActive()) {
            int target = 0xFF000000 | GuiTheme.colour(THEME, "heat_target", TARGET);
            for (int kelvin : new int[] {matrix.rangeMin(), matrix.rangeMax()}) {
                if (kelvin >= 0) {
                    int column = x + heatColumn(kelvin);
                    graphics.fill(column, y, column + 1, y + HEAT_TARGET_HEIGHT, target);
                }
            }
        }
        int column = x + heatColumn(matrix.temperature());
        graphics.fill(
                column, y, column + 1, y + HEAT_HEIGHT, 0xFF000000 | GuiTheme.colour(THEME, "heat_marker", NEEDLE));
    }

    private static int heatColumn(int kelvin) {
        if (kelvin <= HEAT_AMBIENT) {
            float cold = (float) (Math.max(kelvin, HEAT_COLD) - HEAT_COLD) / (HEAT_AMBIENT - HEAT_COLD);
            return Math.round(HEAT_AMBIENT_COLUMN * cold);
        }
        float hot = (float) (Math.min(kelvin, HEAT_HOT) - HEAT_AMBIENT) / (HEAT_HOT - HEAT_AMBIENT);
        return HEAT_AMBIENT_COLUMN + Math.round((HEAT_WIDTH - 1 - HEAT_AMBIENT_COLUMN) * hot);
    }

    private static PressureTier dialTier(PressureMatrixBlockEntity matrix) {
        float highest = Math.max(Math.abs(matrix.pressure()), Math.abs(matrix.pressureNeeded()));
        return highest > PressureTier.TIER_ONE.getCriticalPressure() ? PressureTier.TIER_TWO : PressureTier.TIER_ONE;
    }

    private static double dialAngle(float pressure, PressureTier tier) {
        float danger = tier.getDangerPressure();
        float critical = tier.getCriticalPressure();
        float fraction;
        if (pressure < 0.0F) {
            fraction = DIAL_ZERO * (Math.max(pressure, MIN_PRESSURE) - MIN_PRESSURE) / -MIN_PRESSURE;
        } else if (pressure < danger) {
            fraction = DIAL_ZERO + (DIAL_DANGER - DIAL_ZERO) * pressure / danger;
        } else {
            fraction = Math.min(1.0F, DIAL_DANGER + (1.0F - DIAL_DANGER) * (pressure - danger) / (critical - danger));
        }
        return Math.toRadians(SWEEP_START_DEGREES - SWEEP_DEGREES * fraction);
    }

    private static void line(GuiGraphics graphics, int x0, int y0, int x1, int y1, int colour) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        int x = x0;
        int y = y0;
        while (true) {
            graphics.fill(x, y, x + 1, y + 1, colour);
            if (x == x1 && y == y1) {
                return;
            }
            int step = 2 * err;
            if (step >= dy) {
                err += dy;
                x += sx;
            }
            if (step <= dx) {
                err += dx;
                y += sy;
            }
        }
    }

    private static int tankCount(PressureMatrixBlockEntity matrix) {
        return matrix.inputTanks().getTanks() + matrix.outputTanks().getTanks();
    }

    private static FluidStack tankFluid(PressureMatrixBlockEntity matrix, int tank) {
        MatrixFluidBuffer inputs = matrix.inputTanks();
        return tank < inputs.getTanks()
                ? inputs.getFluidInTank(tank)
                : matrix.outputTanks().getFluidInTank(tank - inputs.getTanks());
    }

    private static int tankCapacity(PressureMatrixBlockEntity matrix) {
        return Math.max(1, matrix.inputTanks().getTankCapacity(0));
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        PressureMatrixBlockEntity matrix = menu.matrix();
        int label = GuiTheme.label(THEME, TITLE_ON_PANEL);
        int readoutText = GuiTheme.readout(THEME, READOUT_TEXT);
        int readoutDim = GuiTheme.colour(THEME, "readout_dim", READOUT_DIM);
        graphics.drawString(font, panelTitle, 8, 7, label, false);
        graphics.drawString(
                font,
                Component.translatable(KEY + "input"),
                PressureMatrixMenu.INPUT_X,
                PressureMatrixMenu.INPUT_LABEL_Y,
                label,
                false);
        graphics.drawString(
                font,
                Component.translatable(KEY + "output"),
                PressureMatrixMenu.OUTPUT_LABEL_X,
                PressureMatrixMenu.OUTPUT_LABEL_Y,
                label,
                false);
        graphics.drawString(
                font,
                Component.translatable("container.inventory"),
                PressureMatrixMenu.INV_X,
                PressureMatrixMenu.INV_LABEL_Y,
                label,
                false);
        if (matrix == null) {
            return;
        }

        graphics.drawString(
                font, statusLine(matrix), READOUT_X, LINE_ONE_Y, statusColour(matrix, readoutText, readoutDim), false);

        List<ItemStack> making = matrix.makingNow();
        Component craftingLabel = Component.translatable(KEY + "crafting");
        graphics.drawString(font, craftingLabel, READOUT_X, LINE_TWO_Y, readoutDim, false);
        int craftingX = READOUT_X + font.width(craftingLabel) + 4;
        long queued = matrix.pendingJobs();
        Component queuedText = queued > 0 ? Component.translatable(KEY + "queued", queued) : Component.empty();
        int nameLimit = readoutRight() - craftingX - (queued > 0 ? font.width(queuedText) + 6 : 0);
        Component craftingName = making.isEmpty()
                ? Component.translatable(KEY + "crafting.idle")
                : making.get(0).getHoverName();
        String craftingText = trim(craftingName, nameLimit);
        graphics.drawString(
                font, craftingText, craftingX, LINE_TWO_Y, making.isEmpty() ? readoutDim : readoutText, false);
        if (queued > 0) {
            drawTrailing(graphics, queuedText, LINE_TWO_Y, craftingX + font.width(craftingText), readoutDim);
        }

        graphics.drawString(
                font,
                trim(pressureWithTemperature(matrix), readoutRight() - READOUT_X),
                READOUT_X,
                LINE_THREE_Y,
                readoutDim,
                false);
        drawBar(
                graphics,
                matrix.craftProgress(),
                GuiTheme.colour(THEME, "bar_track", BAR_TRACK),
                GuiTheme.colour(THEME, "bar_fill", PROGRESS_FILL));
    }

    private void drawBar(GuiGraphics graphics, float progress, int track, int fill) {
        graphics.fill(BAR_X, BAR_Y, BAR_X + barWidth(), BAR_Y + BAR_HEIGHT, 0xFF000000 | track);
        int filled = Math.round(barWidth() * clamp01(progress));
        if (filled > 0) {
            graphics.fill(BAR_X, BAR_Y, BAR_X + filled, BAR_Y + BAR_HEIGHT, 0xFF000000 | fill);
        }
    }

    private static Component pressureLine(PressureMatrixBlockEntity matrix) {
        String current = String.format(Locale.ROOT, "%.1f", matrix.pressure());
        if (matrix.makingNow().isEmpty()) {
            return Component.translatable(KEY + "pressure", current);
        }
        String needed = String.format(Locale.ROOT, "%.1f", matrix.pressureNeeded());
        return Component.translatable(KEY + "pressure_needed", current, needed);
    }

    private static Component temperatureLine(PressureMatrixBlockEntity matrix) {
        return Component.translatable(KEY + "temperature", matrix.temperature() - KELVIN_OFFSET);
    }

    private static Component pressureWithTemperature(PressureMatrixBlockEntity matrix) {
        return Component.translatable(KEY + "pressure_temperature", pressureLine(matrix), temperatureLine(matrix));
    }

    @Nullable
    private static Component rangeLine(PressureMatrixBlockEntity matrix) {
        if (!matrix.thermoActive()) {
            return null;
        }
        int min = matrix.rangeMin() - KELVIN_OFFSET;
        int max = matrix.rangeMax() - KELVIN_OFFSET;
        if (matrix.rangeMin() >= 0 && matrix.rangeMax() >= 0) {
            return Component.translatable(KEY + "needs_range", min, max);
        }
        if (matrix.rangeMin() >= 0) {
            return Component.translatable(KEY + "needs_min", min);
        }
        return matrix.rangeMax() >= 0 ? Component.translatable(KEY + "needs_max", max) : null;
    }

    private static Component statusLine(PressureMatrixBlockEntity matrix) {
        if (matrix.hasChannelFault()) {
            return Component.translatable(KEY + "no_network_channels");
        }
        if (matrix.hasPowerFault()) {
            return Component.translatable(KEY + "no_network_power");
        }
        String fault = faultKey(matrix);
        if (fault != null) {
            return Component.translatable(fault);
        }
        if (matrix.isOutputBlocked()) {
            return Component.translatable(KEY + "stall.output_full");
        }
        if (!matrix.missingInputs().isEmpty()) {
            return Component.translatable(KEY + "missing");
        }
        return Component.translatable(matrix.makingNow().isEmpty() ? KEY + "idle" : KEY + "working");
    }

    @Nullable
    private static String faultKey(PressureMatrixBlockEntity matrix) {
        if (matrix.stall() != Stall.NONE) {
            return KEY + "stall." + matrix.stall().name().toLowerCase(Locale.ROOT);
        }
        if (matrix.refusal() != Refusal.NONE) {
            return KEY + "refused." + matrix.refusal().name().toLowerCase(Locale.ROOT);
        }
        return null;
    }

    private static int statusColour(PressureMatrixBlockEntity matrix, int text, int dim) {
        if (faultKey(matrix) != null
                || matrix.isOutputBlocked()
                || matrix.hasPowerFault()
                || matrix.hasChannelFault()
                || !matrix.missingInputs().isEmpty()) {
            return READOUT_WARN;
        }
        return matrix.makingNow().isEmpty() ? dim : text;
    }

    @Override
    protected void renderReadoutTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        PressureMatrixBlockEntity matrix = menu.matrix();
        if (matrix == null) {
            return;
        }
        if (within(mouseX, mouseY, READOUT_X, LINE_ONE_Y, barWidth(), READOUT_HEIGHT)) {
            graphics.renderComponentTooltip(font, readoutLines(matrix), mouseX, mouseY);
            return;
        }
        if (within(
                mouseX, mouseY, DIAL_X - DIAL_RADIUS, DIAL_Y - DIAL_RADIUS, DIAL_RADIUS * 2 + 1, DIAL_RADIUS * 2 + 1)) {
            graphics.renderComponentTooltip(
                    font,
                    List.of(
                            Component.translatable(KEY + "gauge"),
                            pressureLine(matrix).copy().withStyle(ChatFormatting.GRAY),
                            Component.translatable(KEY + "gauge.hint").withStyle(ChatFormatting.DARK_GRAY)),
                    mouseX,
                    mouseY);
            return;
        }
        if (within(
                mouseX,
                mouseY,
                HEAT_X - HEAT_FRAME,
                HEAT_Y - HEAT_FRAME,
                HEAT_WIDTH + HEAT_FRAME * 2,
                HEAT_HEIGHT + HEAT_FRAME * 2)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(KEY + "heat_gauge"));
            lines.add(temperatureLine(matrix).copy().withStyle(ChatFormatting.GRAY));
            Component range = rangeLine(matrix);
            if (range != null) {
                lines.add(range.copy().withStyle(ChatFormatting.GRAY));
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        int inputs = matrix.inputTanks().getTanks();
        for (int tank = 0; tank < tankCount(matrix); tank++) {
            if (!within(
                    mouseX,
                    mouseY,
                    PressureMatrixMenu.TANK_X + tank * PressureMatrixMenu.TANK_STEP,
                    PressureMatrixMenu.TANK_Y,
                    PressureMatrixMenu.TANK_WIDTH,
                    PressureMatrixMenu.TANK_HEIGHT)) {
                continue;
            }
            FluidStack held = tankFluid(matrix, tank);
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(tank < inputs ? KEY + "tank.input" : KEY + "tank.output"));
            if (held.isEmpty()) {
                lines.add(Component.translatable(KEY + "tank.empty").withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(held.getHoverName().copy().withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable(KEY + "tank.amount", held.getAmount(), tankCapacity(matrix))
                        .withStyle(ChatFormatting.GRAY));
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
    }

    private static List<Component> readoutLines(PressureMatrixBlockEntity matrix) {
        List<Component> lines = new ArrayList<>();
        lines.add(statusLine(matrix));
        String hint = null;
        if (matrix.hasChannelFault()) {
            hint = KEY + "no_network_channels.hint";
        } else if (matrix.hasPowerFault()) {
            hint = KEY + "no_network_power.hint";
        } else if (faultKey(matrix) != null) {
            hint = faultKey(matrix) + ".hint";
        } else if (matrix.isOutputBlocked()) {
            hint = KEY + "stall.output_full.hint";
        }
        if (hint != null) {
            lines.add(Component.translatable(hint).withStyle(ChatFormatting.GRAY));
        }
        lines.add(pressureLine(matrix).copy().withStyle(ChatFormatting.GRAY));
        lines.add(temperatureLine(matrix).copy().withStyle(ChatFormatting.GRAY));
        Component range = rangeLine(matrix);
        if (range != null) {
            lines.add(range.copy().withStyle(ChatFormatting.GRAY));
        }
        if (matrix.etchingCount() > 0) {
            lines.add(Component.translatable(
                            KEY + "etching", matrix.etchingCount(), Math.round(matrix.etchingProgress() * 100.0F))
                    .withStyle(ChatFormatting.GRAY));
        }
        if (matrix.activeBatch() > 1) {
            lines.add(
                    Component.translatable(KEY + "batch", matrix.activeBatch()).withStyle(ChatFormatting.GRAY));
        }
        long queued = matrix.pendingJobs();
        if (queued > 0) {
            lines.add(Component.translatable(KEY + "queued_tooltip", queued).withStyle(ChatFormatting.GRAY));
        }
        List<GenericStack> missing = matrix.missingInputs();
        if (!missing.isEmpty()) {
            lines.add(Component.translatable(KEY + "missing"));
            for (GenericStack stack : missing) {
                lines.add(MissingStacks.describe(stack).withStyle(ChatFormatting.GRAY));
            }
        }
        return lines;
    }
}
