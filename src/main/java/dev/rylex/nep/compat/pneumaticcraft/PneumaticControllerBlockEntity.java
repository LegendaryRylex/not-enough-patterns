package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.compat.pneumaticcraft.PneumaticControllerBlock.ControllerStatus;
import dev.rylex.nep.linker.LinkedController;
import dev.rylex.nep.machine.BufferedMatrixBlockEntity;
import dev.rylex.nep.machine.DemandTally;
import dev.rylex.nep.machine.MatrixGridNode;
import dev.rylex.nep.util.EnumNames;
import dev.rylex.nep.util.ItemCounts;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class PneumaticControllerBlockEntity extends BufferedMatrixBlockEntity implements LinkedController {

    static final int INPUT_SLOTS = 27;
    static final int OUTPUT_SLOTS = 9;

    private static final int RESTOCK_INTERVAL = 10;
    private static final int RUNNING_GRACE_TICKS = 10;
    private static final int REFUSAL_MEMORY_TICKS = 200;
    private static final int PROGRESS_STEPS = 64;

    private static final String INPUT_KEY = "Input";
    private static final String OUTPUT_KEY = "Output";
    private static final String OWED_KEY = "Owed";
    private static final String RETURN_KEY = "ToReturn";
    private static final String RETURN_DIRS_KEY = "ReturnDirs";
    private static final String TEMPLATE_KEY = "Template";
    private static final String NODE_KEY = "Node";
    private static final String ACTIVE_KEY = "Active";
    private static final String MISSING_KEY = "Missing";
    private static final String BLOCKED_KEY = "Blocked";
    private static final String POWER_FAULT_KEY = "PowerFault";
    private static final String STALL_KEY = "Stall";
    private static final String REFUSAL_KEY = "Refusal";
    private static final String REFUSAL_TICKS_KEY = "RefusalTicks";
    private static final String LINK_KEY = "Link";

    enum Stall {
        NONE,
        OUTPUT_FULL,
        NO_LINK,
        UNLOADED,
        MISSING_TARGET,
        NOT_FORMED,
        NO_IMPORT_INTERFACE,
        NO_EXPORT_INTERFACE,
        LOW_PRESSURE,
        NO_RECIPE,
        OFFER_GONE,
        OUT_OF_STOCK,
        AWAITING_DRONE
    }

    enum Refusal {
        NONE,
        NO_ITEM_OUTPUT,
        ITEMS_ONLY,
        UNKNOWN_RECIPE,
        MIXED_RECIPES,
        TOO_MANY_INPUTS,
        BUFFER_FULL,
        NOT_LINKED
    }

    record Planned(ResourceLocation recipe, long batch, Map<AEItemKey, Long> inputs, Map<AEItemKey, Long> outputs) {

        @Nullable
        static Planned of(@Nullable PneumaticRecipeResolver.Plan<?> plan) {
            if (plan == null) {
                return null;
            }
            Map<AEItemKey, Long> inputs = new LinkedHashMap<>();
            for (GenericStack input : plan.inputs()) {
                if (!(input.what() instanceof AEItemKey item)) {
                    return null;
                }
                inputs.merge(item, input.amount(), Long::sum);
            }
            Map<AEItemKey, Long> outputs = new LinkedHashMap<>();
            for (GenericStack output : plan.outputs()) {
                if (!(output.what() instanceof AEItemKey item) || output.amount() % plan.batch() != 0) {
                    return null;
                }
                outputs.merge(item, output.amount() / plan.batch(), Long::sum);
            }
            return new Planned(plan.holder().id(), plan.batch(), inputs, outputs);
        }
    }

    protected final ControllerKind kind;
    protected final Map<AEItemKey, ControllerTemplate> templates = new LinkedHashMap<>();
    private final IItemHandler outputView = new OutputView();

    @Nullable
    protected BlockPos link;

    private Stall stall = Stall.NONE;
    private Refusal refusal = Refusal.NONE;
    private int refusalTicks;

    protected PneumaticControllerBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state, ControllerKind kind, String label) {
        super(
                type,
                pos,
                state,
                INPUT_SLOTS,
                OUTPUT_SLOTS,
                kind.item().get(),
                NepConfig.pneumaticcraftControllerIdleMeDrain(),
                NepConfig.pneumaticcraftControllerChannels(),
                label);
        this.kind = kind;
    }

    public static void serverTick(
            Level level, BlockPos pos, BlockState state, PneumaticControllerBlockEntity controller) {
        controller.tick(level);
    }

    @Nullable
    protected abstract Planned plan(Level level, IPatternDetails pattern);

    protected Refusal admit(Level level, Planned planned) {
        return Refusal.NONE;
    }

    protected abstract boolean linkRequired();

    protected abstract boolean isLinkTarget(Level level, BlockPos pos);

    protected abstract void work(Level level);

    protected abstract boolean busy();

    protected abstract void recall(Level level);

    protected abstract Component detailLine();

    void onPlacedBy(Player player) {}

    protected int extraSignature() {
        return 0;
    }

    protected void saveExtra(CompoundTag tag, HolderLookup.Provider registries) {}

    protected void loadExtra(CompoundTag tag, HolderLookup.Provider registries) {}

    private void tick(Level level) {
        if (runningGrace > 0) {
            runningGrace--;
        }
        if (refusalTicks > 0 && --refusalTicks == 0) {
            refusal = Refusal.NONE;
        }
        flushOutput(level);
        if (!kind.enabled()) {
            setPowerFault(false);
            refreshComparator(level);
            refreshVisualState(level);
            syncIfChanged(level);
            return;
        }
        power.create(level, getBlockPos());

        long beat = level.getGameTime() + getBlockPos().hashCode();
        if (Math.floorMod(beat, RESTOCK_INTERVAL) == 0) {
            if (owed.isEmpty()) {
                setMissingInputs(List.of());
            } else {
                autoRequest(level);
            }
        }
        if (power.isPowered()) {
            power.clearStarved();
            Stall linkFault = linkFault(level);
            if (linkFault != Stall.NONE) {
                setStall(linkFault);
            } else {
                work(level);
            }
            if (busy()) {
                drawActivePower();
                runningGrace = RUNNING_GRACE_TICKS;
            }
        }
        if (owed.isEmpty() && !busy() && stall != Stall.NO_LINK) {
            setStall(Stall.NONE);
        }
        setPowerFault(!power.hasUsablePower());
        refreshComparator(level);
        refreshVisualState(level);
        syncIfChanged(level);
    }

    private Stall linkFault(Level level) {
        if (!linkRequired()) {
            return Stall.NONE;
        }
        if (link == null) {
            return owed.isEmpty() ? Stall.NONE : Stall.NO_LINK;
        }
        if (!level.isLoaded(link)) {
            return Stall.UNLOADED;
        }
        return isLinkTarget(level, link) ? Stall.NONE : Stall.MISSING_TARGET;
    }

    private void drawActivePower() {
        double extra = NepConfig.pneumaticcraftControllerMeDrain() - NepConfig.pneumaticcraftControllerIdleMeDrain();
        if (extra > 0) {
            power.extractPower(extra);
        }
    }

    boolean readyForPatterns() {
        Level level = getLevel();
        return kind.enabled() && level != null && !level.isClientSide && (!linkRequired() || link != null);
    }

    boolean pushControllerPattern(IPatternDetails pattern, KeyCounter[] inputs, Direction ejectionDirection) {
        Level level = getLevel();
        if (level == null || level.isClientSide || !kind.enabled()) {
            return false;
        }
        if (linkRequired() && link == null) {
            return reject(Refusal.NOT_LINKED, "controller is not linked");
        }
        List<GenericStack> outputs = pattern.getOutputs();
        if (outputs.isEmpty() || !(outputs.get(0).what() instanceof AEItemKey primary)) {
            return reject(Refusal.NO_ITEM_OUTPUT, "pattern has no item output");
        }
        Planned planned = plan(level, pattern);
        if (planned == null) {
            return reject(Refusal.UNKNOWN_RECIPE, "no recipe matches the pattern");
        }
        Refusal admitted = admit(level, planned);
        if (admitted != Refusal.NONE) {
            return reject(admitted, "the target cannot run " + planned.recipe());
        }
        ControllerTemplate existing = templates.get(primary);
        if (existing != null && !planned.recipe().equals(existing.recipe())) {
            return reject(
                    Refusal.MIXED_RECIPES,
                    "a craft for " + primary + " from " + existing.recipe() + " is already queued");
        }
        Map<AEItemKey, Long> items = new HashMap<>();
        for (KeyCounter counter : inputs) {
            for (var entry : counter) {
                if (!(entry.getKey() instanceof AEItemKey itemKey) || entry.getLongValue() <= 0) {
                    return reject(Refusal.ITEMS_ONLY, "this controller takes items only");
                }
                items.merge(itemKey, entry.getLongValue(), Long::sum);
            }
        }
        if (items.size() > MatrixGridNode.TRACKER_SIZE) {
            return reject(
                    Refusal.TOO_MANY_INPUTS,
                    "pattern needs more than " + MatrixGridNode.TRACKER_SIZE + " distinct inputs");
        }
        if (!bufferAll(items)) {
            return reject(Refusal.BUFFER_FULL, "controller buffer is full");
        }
        for (AEItemKey output : planned.outputs().keySet()) {
            returnDirections.record(output, ejectionDirection);
        }
        templates.put(primary, ControllerTemplate.of(planned.recipe(), planned.inputs(), planned.outputs()));
        owed.merge(primary, planned.batch(), Long::sum);
        pushingCpus.record();
        clearRefusal();
        markScanNeeded();
        setChanged();
        if (NepConfig.debugLogging()) {
            Nep.LOGGER.info(
                    "{} {} accepted {} craft(s) of {}", kind.id(), getBlockPos(), planned.batch(), planned.recipe());
        }
        return true;
    }

    private boolean reject(Refusal kind, String reason) {
        if (refusal != kind) {
            refusal = kind;
            setChanged();
        }
        refusalTicks = REFUSAL_MEMORY_TICKS;
        if (NepConfig.debugLogging()) {
            Nep.LOGGER.info("{} {} rejected pattern: {}", this.kind.id(), getBlockPos(), reason);
        }
        return false;
    }

    private void clearRefusal() {
        if (refusal != Refusal.NONE) {
            refusal = Refusal.NONE;
            setChanged();
        }
        refusalTicks = 0;
    }

    protected void completeCrafts(AEItemKey primary, long crafts) {
        ControllerTemplate template = templates.get(primary);
        if (template == null || crafts <= 0) {
            return;
        }
        long settled = Math.min(crafts, owed.getOrDefault(primary, 0L));
        if (settled > 0) {
            decrement(owed, primary, settled);
            for (Map.Entry<AEItemKey, Long> output : template.outputMap().entrySet()) {
                toReturn.merge(output.getKey(), output.getValue() * settled, Long::sum);
            }
        }
        if (!owed.containsKey(primary)) {
            templates.remove(primary);
        }
        if (owed.isEmpty()) {
            pushingCpus.clear();
        }
        if (NepConfig.debugLogging()) {
            Nep.LOGGER.info(
                    "{} {} finished {} craft(s) of {} ({} still owed)",
                    kind.id(),
                    getBlockPos(),
                    settled,
                    primary,
                    owed.getOrDefault(primary, 0L));
        }
        markScanNeeded();
        setChanged();
    }

    protected boolean takeIntoOutput(ItemStack stack) {
        if (!fitsInOutput(stack)) {
            outputBlocked = true;
            return false;
        }
        ItemHandlerHelper.insertItem(outputBuffer, stack.copy(), false);
        outputBlocked = false;
        return true;
    }

    protected long takeFromInput(AEItemKey key, long wanted) {
        long taken = 0;
        for (int slot = 0; slot < inputBuffer.getSlots() && taken < wanted; slot++) {
            ItemStack stack = inputBuffer.getStackInSlot(slot);
            if (!stack.isEmpty() && key.matches(stack)) {
                int amount = (int) Math.min(wanted - taken, stack.getCount());
                inputBuffer.extractItem(slot, amount, false);
                taken += amount;
            }
        }
        return taken;
    }

    protected long buffered(AEItemKey key) {
        long total = 0;
        for (int slot = 0; slot < inputBuffer.getSlots(); slot++) {
            ItemStack stack = inputBuffer.getStackInSlot(slot);
            if (!stack.isEmpty() && key.matches(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    protected void restoreToInput(Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack leftover = ItemHandlerHelper.insertItem(inputBuffer, stack.copy(), false);
        if (!leftover.isEmpty()) {
            Containers.dropItemStack(
                    level,
                    getBlockPos().getX(),
                    getBlockPos().getY(),
                    getBlockPos().getZ(),
                    leftover);
        }
    }

    private void autoRequest(Level level) {
        if (!NepConfig.pneumaticcraftControllerAutoRequest()) {
            setMissingInputs(List.of());
            return;
        }
        DemandTally tally = new DemandTally();
        for (Map.Entry<AEItemKey, Long> entry : owed.entrySet()) {
            ControllerTemplate template = templates.get(entry.getKey());
            if (template != null) {
                template.addDemand(tally, entry.getValue());
            }
        }
        setMissingInputs(tally.isEmpty() ? List.of() : tally.restock(level, power));
    }

    int manualDemandFor(ItemStack stack) {
        AEItemKey key = AEItemKey.of(stack);
        if (key == null) {
            return 0;
        }
        long target = 0;
        for (Map.Entry<AEItemKey, Long> entry : owed.entrySet()) {
            ControllerTemplate template = templates.get(entry.getKey());
            if (template != null) {
                target += template.input(key) * entry.getValue();
            }
        }
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, target - bufferedAmount(key)));
    }

    @Override
    public void onGridStateChanged() {
        markScanNeeded();
        setChanged();
    }

    boolean applyLink(@Nullable BlockPos target) {
        if (busy()) {
            return false;
        }
        link = target == null ? null : target.immutable();
        setStall(Stall.NONE);
        markScanNeeded();
        setChanged();
        return true;
    }

    @Nullable
    BlockPos link() {
        return link;
    }

    @Override
    public List<Line> linkLines() {
        return link == null ? List.of() : List.of(new Line(link, Role.OTHER));
    }

    protected void setStall(Stall reason) {
        if (stall != reason) {
            stall = reason;
            setChanged();
        }
    }

    Stall stall() {
        return stall;
    }

    Refusal refusal() {
        return refusal;
    }

    ControllerKind kind() {
        return kind;
    }

    @Override
    protected int readoutSignature() {
        int hash = activeResult.isEmpty() ? 0 : activeResult.getItem().hashCode();
        hash = 31 * hash + Math.round(craftProgress() * PROGRESS_STEPS);
        hash = 31 * hash + Boolean.hashCode(outputBlocked);
        hash = 31 * hash + Boolean.hashCode(powerFault);
        hash = 31 * hash + missingInputs.hashCode();
        hash = 31 * hash + stall.ordinal();
        hash = 31 * hash + refusal.ordinal();
        hash = 31 * hash + Long.hashCode(pendingJobs());
        hash = 31 * hash + (link == null ? 0 : link.hashCode());
        hash = 31 * hash + Boolean.hashCode(busy());
        return 31 * hash + extraSignature();
    }

    private void refreshVisualState(Level level) {
        BlockState state = getBlockState();
        if (!state.hasProperty(PneumaticControllerBlock.STATUS)) {
            return;
        }
        ControllerStatus desired = stall != Stall.NONE || refusal != Refusal.NONE
                ? ControllerStatus.STALLED
                : runningGrace > 0 || busy() ? ControllerStatus.RUNNING : ControllerStatus.IDLE;
        if (state.getValue(PneumaticControllerBlock.STATUS) != desired) {
            level.setBlock(
                    getBlockPos(), state.setValue(PneumaticControllerBlock.STATUS, desired), Block.UPDATE_CLIENTS);
        }
    }

    void clearPending() {
        clearRefusal();
        Level level = getLevel();
        if (level != null) {
            recall(level);
        }
        if (owed.isEmpty() && templates.isEmpty()) {
            return;
        }
        int cancelled = pushingCpus.cancelJobsFor(power.grid(), Set.copyOf(templates.keySet()));
        if (NepConfig.debugLogging()) {
            Nep.LOGGER.info(
                    "{} {} cleared {} pending craft(s) and cancelled {} network job(s)",
                    kind.id(),
                    getBlockPos(),
                    owed.size(),
                    cancelled);
        }
        owed.clear();
        manualOwed.clear();
        templates.clear();
        pushingCpus.clear();
        power.cancelRequests();
        setMissingInputs(List.of());
        setStall(Stall.NONE);
        setChanged();
    }

    void clearBufferTo(Player player) {
        emptyHandlerTo(player, inputBuffer);
        emptyHandlerTo(player, outputBuffer);
        setChanged();
    }

    IItemHandler itemHandlerForSide(@Nullable Direction side) {
        return outputView;
    }

    void dropBuffers(Level level, BlockPos pos) {
        recall(level);
        for (int slot = 0; slot < inputBuffer.getSlots(); slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inputBuffer.getStackInSlot(slot));
        }
        for (int slot = 0; slot < outputBuffer.getSlots(); slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), outputBuffer.getStackInSlot(slot));
        }
        clearContent();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(INPUT_KEY, inputBuffer.serializeNBT(registries));
        tag.put(OUTPUT_KEY, outputBuffer.serializeNBT(registries));
        tag.put(OWED_KEY, ItemCounts.save(owed, registries));
        tag.put(RETURN_KEY, ItemCounts.save(toReturn, registries));
        tag.put(RETURN_DIRS_KEY, returnDirections.save(registries));
        tag.put(TEMPLATE_KEY, ControllerTemplate.save(templates, registries));
        if (!activeResult.isEmpty()) {
            tag.put(ACTIVE_KEY, activeResult.save(registries));
        }
        tag.putBoolean(BLOCKED_KEY, outputBlocked);
        tag.putBoolean(POWER_FAULT_KEY, powerFault);
        tag.putString(STALL_KEY, stall.name());
        tag.putString(REFUSAL_KEY, refusal.name());
        tag.putInt(REFUSAL_TICKS_KEY, refusalTicks);
        if (link != null) {
            tag.putLong(LINK_KEY, link.asLong());
        }
        ListTag missing = new ListTag();
        for (GenericStack stack : missingInputs) {
            missing.add(GenericStack.writeTag(registries, stack));
        }
        tag.put(MISSING_KEY, missing);
        pushingCpus.save(tag);
        CompoundTag node = new CompoundTag();
        power.save(node);
        tag.put(NODE_KEY, node);
        saveExtra(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loadBuffer(inputBuffer, registries, tag.getCompound(INPUT_KEY));
        loadBuffer(outputBuffer, registries, tag.getCompound(OUTPUT_KEY));
        ItemCounts.load(owed, tag, OWED_KEY, registries);
        ItemCounts.load(toReturn, tag, RETURN_KEY, registries);
        returnDirections.load(tag, RETURN_DIRS_KEY, "ReturnDir", toReturn.keySet(), registries);
        ControllerTemplate.load(templates, tag.getList(TEMPLATE_KEY, Tag.TAG_COMPOUND), registries);
        activeResult = tag.contains(ACTIVE_KEY)
                ? ItemStack.parse(registries, tag.getCompound(ACTIVE_KEY)).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
        outputBlocked = tag.getBoolean(BLOCKED_KEY);
        powerFault = tag.getBoolean(POWER_FAULT_KEY);
        stall = EnumNames.byName(Stall.values(), tag.getString(STALL_KEY), Stall.NONE);
        refusal = EnumNames.byName(Refusal.values(), tag.getString(REFUSAL_KEY), Refusal.NONE);
        refusalTicks = refusal == Refusal.NONE
                ? 0
                : Math.max(1, Math.min(REFUSAL_MEMORY_TICKS, tag.getInt(REFUSAL_TICKS_KEY)));
        link = tag.contains(LINK_KEY) ? BlockPos.of(tag.getLong(LINK_KEY)) : null;
        missingInputs.clear();
        ListTag missing = tag.getList(MISSING_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < missing.size(); i++) {
            GenericStack stack = GenericStack.readTag(registries, missing.getCompound(i));
            if (stack != null) {
                missingInputs.add(stack);
            }
        }
        pushingCpus.load(tag);
        power.load(tag.getCompound(NODE_KEY));
        loadExtra(tag, registries);
        markScanNeeded();
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int windowId, Inventory inventory, Player player) {
        return new PneumaticControllerMenu(windowId, inventory, getBlockPos());
    }

    private final class OutputView implements IItemHandler {
        @Override
        public int getSlots() {
            return outputBuffer.getSlots();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return outputBuffer.getStackInSlot(slot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack stack = outputBuffer.getStackInSlot(slot);
            AEItemKey key = AEItemKey.of(stack);
            if (key == null || toReturn.getOrDefault(key, 0L) > 0) {
                return ItemStack.EMPTY;
            }
            return outputBuffer.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return outputBuffer.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return false;
        }
    }
}
