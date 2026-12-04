package dev.rylex.nep.client;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepIcons;
import dev.rylex.nep.hub.HubFilter;
import dev.rylex.nep.hub.HubRole;
import dev.rylex.nep.hub.MachineHubMenu;
import dev.rylex.nep.hub.MachineHubState;
import dev.rylex.nep.mixin.SlotAccessor;
import dev.rylex.nep.net.HubLinkEditPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public class MachineHubScreen extends MatrixScreen<MachineHubMenu> {

    private static final ResourceLocation TEXTURE = Nep.id("textures/gui/machine_hub.png");

    private static final int TITLE_ON_PANEL = 0x3A2E1C;
    private static final int READOUT_TEXT = 0xF2E8D0;
    private static final int READOUT_DIM = 0xC8A882;
    private static final int READOUT_ERROR = 0xFF5555;
    private static final int SCROLL_TRACK = 0xFF15141C;
    private static final int SCROLL_THUMB = 0xFFA6A8C4;

    private static final int SLOT_BORDER = 0xFF413F54;
    private static final int SLOT_FACE = 0xFF9A9FB4;
    private static final int SLOT_HIGHLIGHT = 0xFFF2F2F2;
    private static final int CHIP_FACE = 0xFF34344A;
    private static final int CHIP_HOVER = 0xFF4A4A64;
    private static final int PANEL_BACKDROP = 0xFF1D1C27;
    private static final int FILTER_BACKDROP = 0xA01D1C27;

    private static final int ROLE_X = 12;
    private static final int ICON_X = 25;
    private static final int NAME_X = 45;
    private static final int CONFIG_X = 171;
    private static final int REMOVE_X = 187;
    private static final int GLYPH_WIDTH = 12;
    private static final int MINIMUM_THUMB = 12;

    private static final int MINIMUM_HEIGHT = 240;
    private static final String SCREEN = "machine_hub";
    private static final int MAXIMUM_EXTRA_ROWS = 8;
    private static final int BAND_TOP = 40;
    private static final int BAND_BOTTOM = 190;
    private static final int COMPACT_SHIFT = 3;

    private static final int PANEL_LEFT = 9;
    private static final int PANEL_RIGHT = 207;
    private static final int PANEL_TOP = 20;
    private static final int PANEL_BOTTOM = 201;
    private static final int PANEL_LABEL_X = 15;
    private static final int PANEL_VALUE_X = 81;
    private static final int PANEL_HEADER_Y = 24;
    private static final int PANEL_COORDS_Y = 42;
    private static final int INVENTORY_LABEL_GAP = 12;

    private static final int CHIP_WIDTH = 108;
    private static final int CHIP_HEIGHT = 12;
    private static final int STEP_WIDTH = 12;
    private static final int PRIORITY_WIDTH = 72;
    private static final int PRIORITY_X = PANEL_VALUE_X + (CHIP_WIDTH - PRIORITY_WIDTH) / 2;
    private static final int PRIORITY_DOWN_X = PRIORITY_X;
    private static final int PRIORITY_CENTRE_X = PRIORITY_X + PRIORITY_WIDTH / 2;
    private static final int PRIORITY_UP_X = PRIORITY_X + PRIORITY_WIDTH - STEP_WIDTH;
    private static final int MODE_WIDTH = 36;
    private static final int MODE_X = PANEL_RIGHT - 4 - MODE_WIDTH;
    private static final int BACK_WIDTH = 48;
    private static final int COMPACT_BACK_X = PANEL_RIGHT - 4 - BACK_WIDTH;
    private static final int FILTER_SLOT = 18;
    private static final int FILTER_X = MachineHubMenu.PLAYER_INVENTORY_X;

    private static final int PRIORITY_STEP = 1;
    private static final int PRIORITY_FAST_STEP = 10;

    private MachineHubState state = MachineHubState.empty();
    private int scroll;
    private boolean draggingThumb;

    @Nullable
    private BlockPos panelPos;

    @Nullable
    private ReadoutButton clearButton;

    @Nullable
    private ReadoutButton scanButton;

    private final int[] slotBaseY;
    private int visibleRows = MachineHubMenu.VISIBLE_ROWS;
    private int scrollHeight = MachineHubMenu.SCROLL_HEIGHT;
    private PanelLayout panel = PanelLayout.full(PANEL_BOTTOM);
    private List<FilterSection> filterSections = filterSections(panel);

    public MachineHubScreen(MachineHubMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = MachineHubMenu.WIDTH;
        this.imageHeight = MachineHubMenu.HEIGHT;
        this.inventoryLabelX = MachineHubMenu.PLAYER_INVENTORY_X;
        this.inventoryLabelY = MachineHubMenu.PLAYER_INVENTORY_Y - INVENTORY_LABEL_GAP;
        this.slotBaseY = menu.slots.stream().mapToInt(slot -> slot.y).toArray();
    }

    private record PanelLayout(
            boolean compact,
            int bottom,
            int roleY,
            int faceY,
            int priorityY,
            int insertLabelY,
            int insertSlotsY,
            int returnLabelY,
            int returnSlotsY,
            int backX,
            int backY) {

        static PanelLayout full(int bottom) {
            return new PanelLayout(false, bottom, 56, 72, 86, 104, 122, 146, 164, PANEL_LABEL_X, 186);
        }

        static PanelLayout compact(int bottom) {
            return new PanelLayout(true, bottom, 37, 50, 63, 78, 90, 110, 122, COMPACT_BACK_X, PANEL_HEADER_Y - 2);
        }
    }

    private static int rowsAt(int panelHeight) {
        int shift = MachineHubMenu.HEIGHT - panelHeight;
        return Math.max(1, (MachineHubMenu.SCROLL_HEIGHT - shift) / MachineHubMenu.ROW_HEIGHT);
    }

    private int fittedHeight() {
        int tallest = MachineHubMenu.HEIGHT + MAXIMUM_EXTRA_ROWS * MachineHubMenu.ROW_HEIGHT;
        int extraRows = Math.max(0, state.entries().size() - rowsAt(MINIMUM_HEIGHT));
        int wanted = MINIMUM_HEIGHT + extraRows * MachineHubMenu.ROW_HEIGHT;
        return Math.max(MINIMUM_HEIGHT, Math.min(wanted, Math.min(tallest, height)));
    }

    private void applyLayout() {
        imageHeight = fittedHeight();
        int shift = MachineHubMenu.HEIGHT - imageHeight;
        visibleRows = rowsAt(imageHeight);
        scrollHeight = visibleRows * MachineHubMenu.ROW_HEIGHT;
        inventoryLabelY = MachineHubMenu.PLAYER_INVENTORY_Y - INVENTORY_LABEL_GAP - shift;
        for (int index = 0; index < slotBaseY.length; index++) {
            ((SlotAccessor) menu.slots.get(index)).nep$setY(slotBaseY[index] - shift);
        }
        int bottom = PANEL_BOTTOM - shift;
        panel = shift > COMPACT_SHIFT ? PanelLayout.compact(bottom) : PanelLayout.full(bottom);
        filterSections = filterSections(panel);
        scroll = Math.min(scroll, maxScroll());
    }

    public void acceptState(MachineHubState state) {
        this.state = state;
        if (minecraft != null && fittedHeight() != imageHeight) {
            rebuildWidgets();
        }
        scroll = Math.min(scroll, maxScroll());
        if (panelEntry() == null) {
            panelPos = null;
        }
    }

    @Override
    protected ResourceLocation texture() {
        return TEXTURE;
    }

    @Override
    protected int sheetHeight() {
        return MachineHubMenu.SHEET_HEIGHT;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int bottomRows = MachineHubMenu.HEIGHT - BAND_BOTTOM;
        int bandEnd = imageHeight - bottomRows;
        blitRows(graphics, 0, 0, BAND_TOP);
        for (int y = BAND_TOP; y < bandEnd; y += BAND_BOTTOM - BAND_TOP) {
            blitRows(graphics, y, BAND_TOP, Math.min(BAND_BOTTOM - BAND_TOP, bandEnd - y));
        }
        blitRows(graphics, bandEnd, BAND_BOTTOM, bottomRows);
    }

    private void blitRows(GuiGraphics graphics, int y, int sheetY, int rows) {
        graphics.blit(TEXTURE, leftPos, topPos + y, 0, sheetY, imageWidth, rows, 256, MachineHubMenu.SHEET_HEIGHT);
    }

    @Override
    protected void init() {
        applyLayout();
        super.init();
        resetButtons();
        addHelpButton("nep/machine-hub.md");
        clearButton = addRightButton(
                2,
                NepIcons.REMOVE,
                "gui.nep.machine_hub.clear",
                "gui.nep.machine_hub.clear.hint",
                () -> sendButton(MachineHubMenu.BUTTON_CLEAR));
        scanButton = addRightButton(
                3,
                NepIcons.SCAN,
                "gui.nep.machine_hub.scan",
                "gui.nep.machine_hub.scan.hint",
                () -> sendButton(MachineHubMenu.BUTTON_SCAN));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        tickButtons();
        boolean listing = panelPos == null;
        if (clearButton != null) {
            clearButton.visible = listing;
        }
        if (scanButton != null) {
            scanButton.visible = listing;
        }
    }

    @Nullable
    private MachineHubState.Entry panelEntry() {
        if (panelPos == null) {
            return null;
        }
        for (MachineHubState.Entry entry : state.entries()) {
            if (entry.pos().equals(panelPos)) {
                return entry;
            }
        }
        return null;
    }

    private int panelIndex() {
        if (panelPos == null) {
            return -1;
        }
        List<MachineHubState.Entry> entries = state.entries();
        for (int index = 0; index < entries.size(); index++) {
            if (entries.get(index).pos().equals(panelPos)) {
                return index;
            }
        }
        return -1;
    }

    private void sendEdit(HubLinkEditPayload.Action action, int value, @Nullable AEKey key) {
        sendEdit(panelIndex(), action, value, key);
    }

    private void sendEdit(int index, HubLinkEditPayload.Action action, int value, @Nullable AEKey key) {
        if (index >= 0) {
            PacketDistributor.sendToServer(new HubLinkEditPayload(index, action, value, key));
        }
    }

    private int maxScroll() {
        return Math.max(0, state.entries().size() - visibleRows);
    }

    private int shownRows() {
        return Math.min(state.entries().size(), visibleRows);
    }

    private static int ink() {
        return GuiTheme.label(SCREEN, TITLE_ON_PANEL);
    }

    private static int text() {
        return GuiTheme.readout(SCREEN, READOUT_TEXT);
    }

    private static int dim() {
        return GuiTheme.colour(SCREEN, "dim", READOUT_DIM);
    }

    private static int argb(String key, int fallbackArgb) {
        return 0xFF000000 | GuiTheme.colour(SCREEN, key, fallbackArgb & 0xFFFFFF);
    }

    private int thumbHeight() {
        int total = state.entries().size();
        if (total <= visibleRows) {
            return scrollHeight;
        }
        return Math.max(MINIMUM_THUMB, scrollHeight * visibleRows / total);
    }

    private int thumbY() {
        int max = maxScroll();
        if (max == 0) {
            return MachineHubMenu.ROW_Y;
        }
        return MachineHubMenu.ROW_Y + (scrollHeight - thumbHeight()) * scroll / max;
    }

    private void scrollTo(double mouseY) {
        int max = maxScroll();
        if (max == 0) {
            return;
        }
        int travel = scrollHeight - thumbHeight();
        double top = mouseY - topPos - MachineHubMenu.ROW_Y - thumbHeight() / 2.0;
        scroll = Math.max(0, Math.min(max, (int) Math.round(top / travel * max)));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        MachineHubState.Entry entry = panelEntry();
        if (entry != null) {
            if (clickPanel(entry, (int) mouseX, (int) mouseY, button)) {
                return true;
            }
            if (within(
                    (int) mouseX,
                    (int) mouseY,
                    PANEL_LEFT,
                    PANEL_TOP,
                    PANEL_RIGHT - PANEL_LEFT,
                    panel.bottom() - PANEL_TOP)) {
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (button == 0) {
            if (maxScroll() > 0
                    && within(
                            (int) mouseX,
                            (int) mouseY,
                            MachineHubMenu.SCROLL_X,
                            MachineHubMenu.ROW_Y,
                            MachineHubMenu.SCROLL_WIDTH,
                            scrollHeight)) {
                draggingThumb = true;
                scrollTo(mouseY);
                return true;
            }
            for (int row = 0; row < shownRows(); row++) {
                int y = MachineHubMenu.ROW_Y + row * MachineHubMenu.ROW_HEIGHT;
                if (within((int) mouseX, (int) mouseY, ROLE_X, y, GLYPH_WIDTH, MachineHubMenu.ROW_HEIGHT)) {
                    sendEdit(
                            scroll + row,
                            HubLinkEditPayload.Action.SET_ROLE,
                            stepRole(state.entries().get(scroll + row).role(), hasShiftDown()),
                            null);
                    return true;
                }
                if (within((int) mouseX, (int) mouseY, CONFIG_X, y, GLYPH_WIDTH, MachineHubMenu.ROW_HEIGHT)) {
                    panelPos = state.entries().get(scroll + row).pos();
                    return true;
                }
                if (within((int) mouseX, (int) mouseY, REMOVE_X, y, GLYPH_WIDTH, MachineHubMenu.ROW_HEIGHT)) {
                    sendButton(MachineHubMenu.BUTTON_REMOVE + scroll + row);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private record PanelHit(int x, int y, int width, int height, Runnable action) {}

    private record PanelTip(int x, int y, int width, int height, String key) {}

    private record FilterSection(
            String labelKey,
            int labelY,
            int slotsY,
            HubLinkEditPayload.Action filterAction,
            HubLinkEditPayload.Action modeAction,
            Function<MachineHubState.Entry, HubFilter> filter,
            Predicate<MachineHubState.Entry> used) {}

    private static List<FilterSection> filterSections(PanelLayout layout) {
        return List.of(
                new FilterSection(
                        "gui.nep.machine_hub.panel.insert_filter",
                        layout.insertLabelY(),
                        layout.insertSlotsY(),
                        HubLinkEditPayload.Action.SET_INSERT_FILTER,
                        HubLinkEditPayload.Action.TOGGLE_INSERT_MODE,
                        MachineHubState.Entry::insertFilter,
                        entry -> entry.role().accepts()),
                new FilterSection(
                        "gui.nep.machine_hub.panel.return_filter",
                        layout.returnLabelY(),
                        layout.returnSlotsY(),
                        HubLinkEditPayload.Action.SET_RETURN_FILTER,
                        HubLinkEditPayload.Action.TOGGLE_RETURN_MODE,
                        MachineHubState.Entry::returnFilter,
                        entry -> entry.role().provides()));
    }

    private PanelTip faceTip() {
        return new PanelTip(PANEL_VALUE_X, panel.faceY(), CHIP_WIDTH, CHIP_HEIGHT, "gui.nep.machine_hub.face.hint");
    }

    private PanelTip priorityTip() {
        return new PanelTip(
                PRIORITY_X, panel.priorityY(), PRIORITY_WIDTH, CHIP_HEIGHT, "gui.nep.machine_hub.priority.hint");
    }

    private PanelTip roleTip() {
        return new PanelTip(PANEL_VALUE_X, panel.roleY(), CHIP_WIDTH, CHIP_HEIGHT, "gui.nep.machine_hub.role.hint");
    }

    private List<PanelHit> panelHits(MachineHubState.Entry entry) {
        List<PanelHit> hits = new ArrayList<>();
        hits.add(new PanelHit(panel.backX(), panel.backY(), BACK_WIDTH, CHIP_HEIGHT, () -> panelPos = null));
        hits.add(new PanelHit(
                PANEL_VALUE_X,
                panel.roleY(),
                CHIP_WIDTH,
                CHIP_HEIGHT,
                () -> sendEdit(HubLinkEditPayload.Action.SET_ROLE, stepRole(entry.role(), hasShiftDown()), null)));
        hits.add(new PanelHit(
                PANEL_VALUE_X,
                panel.faceY(),
                CHIP_WIDTH,
                CHIP_HEIGHT,
                () -> sendEdit(HubLinkEditPayload.Action.SET_FACE, stepFace(entry.face(), hasShiftDown()), null)));
        hits.add(new PanelHit(
                PRIORITY_DOWN_X,
                panel.priorityY(),
                STEP_WIDTH,
                CHIP_HEIGHT,
                () -> sendEdit(HubLinkEditPayload.Action.SET_PRIORITY, entry.priority() - priorityStep(), null)));
        hits.add(new PanelHit(
                PRIORITY_UP_X,
                panel.priorityY(),
                STEP_WIDTH,
                CHIP_HEIGHT,
                () -> sendEdit(HubLinkEditPayload.Action.SET_PRIORITY, entry.priority() + priorityStep(), null)));
        for (FilterSection section : filterSections) {
            hits.add(new PanelHit(
                    MODE_X, section.labelY(), MODE_WIDTH, CHIP_HEIGHT, () -> sendEdit(section.modeAction(), 0, null)));
        }
        return hits;
    }

    private boolean clickPanel(MachineHubState.Entry entry, int mouseX, int mouseY, int button) {
        if (button != 0 && button != 1) {
            return false;
        }
        if (button == 0) {
            for (PanelHit hit : panelHits(entry)) {
                if (within(mouseX, mouseY, hit.x(), hit.y(), hit.width(), hit.height())) {
                    hit.action().run();
                    return true;
                }
            }
        }
        for (FilterSection section : filterSections) {
            int slot = filterSlotAt(mouseX, mouseY, section.slotsY());
            if (slot >= 0) {
                sendEdit(section.filterAction(), slot, keyFromCursor(button));
                return true;
            }
        }
        return false;
    }

    private int priorityStep() {
        return hasShiftDown() ? PRIORITY_FAST_STEP : PRIORITY_STEP;
    }

    @Nullable
    private AEKey keyFromCursor(int button) {
        if (button == 1) {
            return null;
        }
        GenericStack carried = GenericStack.fromItemStack(menu.getCarried());
        return carried == null ? null : carried.what();
    }

    public List<GhostTarget> ghostTargets() {
        MachineHubState.Entry entry = panelEntry();
        if (entry == null) {
            return List.of();
        }
        List<GhostTarget> targets = new ArrayList<>();
        for (FilterSection section : filterSections) {
            addGhostTargets(
                    targets,
                    section.slotsY(),
                    section.filterAction(),
                    section.used().test(entry));
        }
        return targets;
    }

    private void addGhostTargets(List<GhostTarget> out, int slotsY, HubLinkEditPayload.Action action, boolean used) {
        if (!used) {
            return;
        }
        for (int slot = 0; slot < HubFilter.SIZE; slot++) {
            int index = slot;
            out.add(new GhostTarget(
                    new Rect2i(leftPos + FILTER_X + slot * FILTER_SLOT, topPos + slotsY, FILTER_SLOT, FILTER_SLOT),
                    key -> sendEdit(action, index, key)));
        }
    }

    private int filterSlotAt(int mouseX, int mouseY, int slotsY) {
        for (int slot = 0; slot < HubFilter.SIZE; slot++) {
            if (within(mouseX, mouseY, FILTER_X + slot * FILTER_SLOT, slotsY, FILTER_SLOT, FILTER_SLOT)) {
                return slot;
            }
        }
        return -1;
    }

    private static int stepFace(@Nullable Direction face, boolean back) {
        if (back) {
            return face == null ? Direction.values().length - 1 : face.ordinal() - 1;
        }
        return face == null ? 0 : face.ordinal() + 1;
    }

    private static int stepRole(HubRole role, boolean back) {
        return (back ? role.previous() : role.next()).ordinal();
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingThumb && button == 0) {
            scrollTo(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            draggingThumb = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = maxScroll();
        if (panelPos == null
                && max > 0
                && scrollY != 0
                && within(
                        (int) mouseX,
                        (int) mouseY,
                        MachineHubMenu.ROW_X,
                        MachineHubMenu.ROW_Y,
                        MachineHubMenu.SCROLL_X + MachineHubMenu.SCROLL_WIDTH - MachineHubMenu.ROW_X,
                        scrollHeight)) {
            scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (panelPos != null && minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            panelPos = null;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, Component.translatable("gui.nep.machine_hub.title"), 11, 6, ink(), false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, ink(), false);

        MachineHubState.Entry panel = panelEntry();
        if (panel != null) {
            drawPanel(graphics, panel, mouseX, mouseY);
            return;
        }
        drawList(graphics);
    }

    private void drawList(GuiGraphics graphics) {
        List<MachineHubState.Entry> entries = state.entries();
        Component error = state.status().message();
        if (!state.enabled()) {
            graphics.drawString(
                    font,
                    Component.translatable("gui.nep.machine_hub.disabled"),
                    READOUT_X,
                    LINE_ONE_Y,
                    READOUT_WARN,
                    false);
        } else if (error != null) {
            graphics.drawString(font, error, READOUT_X, LINE_ONE_Y, READOUT_ERROR, false);
        } else if (entries.isEmpty()) {
            graphics.drawString(
                    font, Component.translatable("gui.nep.machine_hub.empty"), READOUT_X, LINE_ONE_Y, dim(), false);
        } else if (maxScroll() > 0) {
            graphics.drawString(
                    font,
                    Component.translatable(
                            "gui.nep.machine_hub.linked_scrolled", scroll + 1, scroll + shownRows(), entries.size()),
                    READOUT_X,
                    LINE_ONE_Y,
                    dim(),
                    false);
        } else {
            graphics.drawString(
                    font,
                    Component.translatable("gui.nep.machine_hub.linked", entries.size()),
                    READOUT_X,
                    LINE_ONE_Y,
                    dim(),
                    false);
        }

        for (int row = 0; row < shownRows(); row++) {
            drawRow(graphics, entries.get(scroll + row), MachineHubMenu.ROW_Y + row * MachineHubMenu.ROW_HEIGHT);
        }
        if (maxScroll() > 0) {
            drawScrollbar(graphics);
        }
    }

    private void drawScrollbar(GuiGraphics graphics) {
        int x = MachineHubMenu.SCROLL_X;
        int right = x + MachineHubMenu.SCROLL_WIDTH;
        graphics.fill(x, MachineHubMenu.ROW_Y, right, MachineHubMenu.ROW_Y + scrollHeight, argb("track", SCROLL_TRACK));
        int top = thumbY();
        graphics.fill(x + 1, top, right - 1, top + thumbHeight(), argb("thumb", SCROLL_THUMB));
    }

    private static Component entryName(MachineHubState.Entry entry) {
        return entry.icon().isEmpty()
                ? Component.translatable("gui.nep.machine_hub.unknown_block")
                : entry.icon().getHoverName();
    }

    private void drawRow(GuiGraphics graphics, MachineHubState.Entry entry, int y) {
        graphics.drawString(font, entry.role().glyph(), ROLE_X, y + 3, text(), false);
        if (!entry.icon().isEmpty()) {
            graphics.renderFakeItem(entry.icon(), ICON_X, y);
        }
        Component name = entryName(entry);
        int colour = entry.healthy() ? text() : READOUT_WARN;
        graphics.drawString(font, trim(name, CONFIG_X - NAME_X - 4), NAME_X, y + 3, colour, false);
        boolean configured = !entry.insertFilter().isEmpty()
                || !entry.returnFilter().isEmpty()
                || entry.face() != null
                || entry.priority() != 0;
        graphics.drawString(
                font, NepIcons.CONFIG, CONFIG_X, y + 3, configured ? argb("thumb", SCROLL_THUMB) : dim(), false);
        graphics.drawString(font, NepIcons.REMOVE, REMOVE_X, y + 3, dim(), false);
    }

    private void drawPanel(GuiGraphics graphics, MachineHubState.Entry entry, int mouseX, int mouseY) {
        graphics.fill(PANEL_LEFT, PANEL_TOP, PANEL_RIGHT, panel.bottom(), argb("backdrop", PANEL_BACKDROP));

        if (!entry.icon().isEmpty()) {
            graphics.renderFakeItem(entry.icon(), PANEL_LABEL_X, PANEL_HEADER_Y - 2);
        }
        Component name = entryName(entry);
        graphics.drawString(
                font,
                trim(name, nameRight() - PANEL_LABEL_X - 26),
                PANEL_LABEL_X + 20,
                PANEL_HEADER_Y + 2,
                text(),
                false);
        if (!panel.compact()) {
            graphics.drawString(font, coords(entry), PANEL_LABEL_X, PANEL_COORDS_Y, dim(), false);
        }

        drawLabel(graphics, "gui.nep.machine_hub.panel.role", panel.roleY());
        drawChip(
                graphics, PANEL_VALUE_X, panel.roleY(), CHIP_WIDTH, entry.role().displayName(), mouseX, mouseY);
        graphics.drawString(font, entry.role().glyph(), PANEL_LABEL_X + 48, panel.roleY() + 2, text(), false);

        drawLabel(graphics, "gui.nep.machine_hub.panel.face", panel.faceY());
        drawChip(graphics, PANEL_VALUE_X, panel.faceY(), CHIP_WIDTH, faceName(entry.face()), mouseX, mouseY);

        drawLabel(graphics, "gui.nep.machine_hub.panel.priority", panel.priorityY());
        drawChip(graphics, PRIORITY_DOWN_X, panel.priorityY(), STEP_WIDTH, Component.literal("−"), mouseX, mouseY);
        String priority = String.valueOf(entry.priority());
        graphics.drawString(
                font, priority, PRIORITY_CENTRE_X - font.width(priority) / 2, panel.priorityY() + 2, text(), false);
        drawChip(graphics, PRIORITY_UP_X, panel.priorityY(), STEP_WIDTH, Component.literal("+"), mouseX, mouseY);

        for (FilterSection section : filterSections) {
            drawFilter(graphics, entry, section, mouseX, mouseY);
        }

        drawChip(
                graphics,
                panel.backX(),
                panel.backY(),
                BACK_WIDTH,
                Component.translatable("gui.nep.machine_hub.panel.back"),
                mouseX,
                mouseY);
    }

    private int nameRight() {
        return panel.compact() ? panel.backX() + 6 : PANEL_RIGHT;
    }

    private static Component coords(MachineHubState.Entry entry) {
        BlockPos pos = entry.pos();
        return Component.translatable("gui.nep.coords", pos.getX(), pos.getY(), pos.getZ());
    }

    private void drawFilter(
            GuiGraphics graphics, MachineHubState.Entry entry, FilterSection section, int mouseX, int mouseY) {
        HubFilter filter = section.filter().apply(entry);
        String labelKey = section.labelKey();
        int labelY = section.labelY();
        int slotsY = section.slotsY();
        boolean used = section.used().test(entry);
        graphics.drawString(
                font, Component.translatable(labelKey), PANEL_LABEL_X, labelY + 2, used ? text() : dim(), false);
        drawChip(
                graphics,
                MODE_X,
                labelY,
                MODE_WIDTH,
                Component.translatable(
                        filter.allow() ? "gui.nep.machine_hub.panel.allow" : "gui.nep.machine_hub.panel.deny"),
                mouseX,
                mouseY);
        for (int slot = 0; slot < HubFilter.SIZE; slot++) {
            int x = FILTER_X + slot * FILTER_SLOT;
            graphics.fill(x, slotsY, x + FILTER_SLOT, slotsY + FILTER_SLOT, argb("slot_border", SLOT_BORDER));
            graphics.fill(
                    x + 1, slotsY + 1, x + FILTER_SLOT, slotsY + FILTER_SLOT, argb("slot_highlight", SLOT_HIGHLIGHT));
            graphics.fill(
                    x + 1, slotsY + 1, x + FILTER_SLOT - 1, slotsY + FILTER_SLOT - 1, argb("slot_face", SLOT_FACE));
            AEKey key = filter.keys().get(slot);
            if (key != null) {
                graphics.renderFakeItem(display(key), x + 1, slotsY + 1);
            }
        }
        if (!used) {
            graphics.fill(
                    FILTER_X,
                    slotsY,
                    FILTER_X + HubFilter.SIZE * FILTER_SLOT,
                    slotsY + FILTER_SLOT,
                    (0xA0000000 | GuiTheme.colour(SCREEN, "backdrop", PANEL_BACKDROP & 0xFFFFFF)));
        }
    }

    private void drawLabel(GuiGraphics graphics, String key, int y) {
        graphics.drawString(font, Component.translatable(key), PANEL_LABEL_X, y + 2, dim(), false);
    }

    private void drawChip(GuiGraphics graphics, int x, int y, int width, Component text, int mouseX, int mouseY) {
        boolean hovered = within(mouseX, mouseY, x, y, width, CHIP_HEIGHT);
        graphics.fill(
                x,
                y,
                x + width,
                y + CHIP_HEIGHT,
                hovered ? argb("chip_hover", CHIP_HOVER) : argb("chip_face", CHIP_FACE));
        String plain = trim(text, width - 6);
        graphics.drawString(font, plain, x + (width - font.width(plain)) / 2, y + 2, text(), false);
    }

    private static ItemStack display(AEKey key) {
        return key instanceof AEItemKey itemKey ? itemKey.toStack(1) : GenericStack.wrapInItemStack(key, 1);
    }

    private static Component faceName(@Nullable Direction face) {
        return face == null
                ? Component.translatable("gui.nep.machine_hub.face.any")
                : Component.translatable("gui.nep.machine_hub.face." + face.getSerializedName());
    }

    @Override
    protected void renderReadoutTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineHubState.Entry panel = panelEntry();
        if (panel != null) {
            renderPanelTooltips(graphics, panel, mouseX, mouseY);
            return;
        }
        List<MachineHubState.Entry> entries = state.entries();
        for (int row = 0; row < shownRows(); row++) {
            int y = MachineHubMenu.ROW_Y + row * MachineHubMenu.ROW_HEIGHT;
            if (!within(mouseX, mouseY, MachineHubMenu.ROW_X, y, MachineHubMenu.ROW_WIDTH, MachineHubMenu.ROW_HEIGHT)) {
                continue;
            }
            graphics.renderComponentTooltip(
                    font, rowTooltip(entries.get(scroll + row), mouseX - leftPos), mouseX, mouseY);
            return;
        }
    }

    private void renderPanelTooltips(GuiGraphics graphics, MachineHubState.Entry entry, int mouseX, int mouseY) {
        if (panel.compact()
                && within(mouseX, mouseY, PANEL_LABEL_X, PANEL_HEADER_Y - 2, nameRight() - 6 - PANEL_LABEL_X, 16)) {
            graphics.renderComponentTooltip(
                    font, List.of(coords(entry).copy().withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return;
        }
        if (hintTooltip(graphics, faceTip(), mouseX, mouseY) || hintTooltip(graphics, priorityTip(), mouseX, mouseY)) {
            return;
        }
        for (FilterSection section : filterSections) {
            if (filterTooltip(
                    graphics,
                    section.filter().apply(entry),
                    section.slotsY(),
                    section.used().test(entry),
                    mouseX,
                    mouseY)) {
                return;
            }
        }
        hintTooltip(graphics, roleTip(), mouseX, mouseY);
    }

    private boolean hintTooltip(GuiGraphics graphics, PanelTip tip, int mouseX, int mouseY) {
        if (!within(mouseX, mouseY, tip.x(), tip.y(), tip.width(), tip.height())) {
            return false;
        }
        graphics.renderComponentTooltip(
                font, List.of(Component.translatable(tip.key()).withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        return true;
    }

    private boolean filterTooltip(
            GuiGraphics graphics, HubFilter filter, int slotsY, boolean used, int mouseX, int mouseY) {
        int slot = filterSlotAt(mouseX, mouseY, slotsY);
        if (slot < 0) {
            return false;
        }
        List<Component> lines = new ArrayList<>();
        AEKey key = filter.keys().get(slot);
        if (key != null) {
            lines.add(key.getDisplayName());
        }
        if (!used) {
            lines.add(
                    Component.translatable("gui.nep.machine_hub.filter.unused").withStyle(ChatFormatting.RED));
        }
        lines.add(Component.translatable("gui.nep.machine_hub.filter.hint").withStyle(ChatFormatting.DARK_GRAY));
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        return true;
    }

    private List<Component> rowTooltip(MachineHubState.Entry entry, int localX) {
        List<Component> lines = new ArrayList<>();
        BlockPos pos = entry.pos();
        lines.add(Component.translatable(
                "gui.nep.machine_hub.entry",
                entryName(entry),
                Component.translatable("gui.nep.coords", pos.getX(), pos.getY(), pos.getZ())));
        lines.add(
                Component.translatable("gui.nep.machine_hub.role", entry.role().displayName())
                        .withStyle(ChatFormatting.GRAY));
        lines.add(contents(entry).withStyle(ChatFormatting.DARK_GRAY));
        if (entry.face() != null) {
            lines.add(Component.translatable("gui.nep.machine_hub.face", faceName(entry.face()))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        if (entry.priority() != 0) {
            lines.add(Component.translatable("gui.nep.machine_hub.priority", entry.priority())
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        switch (entry.issue()) {
            case NO_INVENTORY ->
                lines.add(Component.translatable("gui.nep.machine_hub.issue.no_inventory")
                        .withStyle(ChatFormatting.RED));
            case OUT_OF_RANGE ->
                lines.add(Component.translatable("gui.nep.machine_hub.issue.out_of_range")
                        .withStyle(ChatFormatting.RED));
            default -> {}
        }
        if (localX >= ROLE_X && localX < ROLE_X + GLYPH_WIDTH) {
            lines.add(Component.translatable("gui.nep.machine_hub.role.hint").withStyle(ChatFormatting.DARK_GRAY));
        } else if (localX >= CONFIG_X && localX < CONFIG_X + GLYPH_WIDTH) {
            lines.add(Component.translatable("gui.nep.machine_hub.config.hint").withStyle(ChatFormatting.DARK_GRAY));
        } else if (localX >= REMOVE_X) {
            lines.add(Component.translatable("gui.nep.machine_hub.remove.hint").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    private static MutableComponent contents(MachineHubState.Entry entry) {
        if (entry.items() && entry.fluids()) {
            return Component.translatable("gui.nep.machine_hub.holds.both");
        }
        if (entry.items()) {
            return Component.translatable("gui.nep.machine_hub.holds.items");
        }
        if (entry.fluids()) {
            return Component.translatable("gui.nep.machine_hub.holds.fluids");
        }
        return Component.translatable("gui.nep.machine_hub.holds.nothing");
    }
}
