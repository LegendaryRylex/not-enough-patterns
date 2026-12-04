package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import dev.rylex.nep.util.EnumNames;
import dev.rylex.nep.util.ItemCounts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.desht.pneumaticcraft.common.block.entity.processing.PressureChamberInterfaceBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.PressureChamberInterfaceBlockEntity.InterfaceDirection;
import me.desht.pneumaticcraft.common.block.entity.processing.PressureChamberValveBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

public class PressureChamberControllerBlockEntity extends PneumaticControllerBlockEntity {

    private static final String KEY = "gui.nep.pressure_chamber_controller.";
    private static final int PRESSURE_STEPS = 10;

    private static final String PHASE_KEY = "Phase";
    private static final String PRIMARY_KEY = "Primary";
    private static final String CRAFTS_KEY = "Crafts";
    private static final String QUEUE_KEY = "Queue";
    private static final String COLLECTED_KEY = "Collected";
    private static final String PRESSURE_KEY = "Pressure";
    private static final String NEEDED_KEY = "Needed";
    private static final String FORMED_KEY = "Formed";

    enum Phase {
        IDLE,
        FEEDING,
        PRESSING
    }

    private final List<ItemStack> queue = new ArrayList<>();
    private final Map<AEItemKey, Long> collected = new HashMap<>();

    private Phase phase = Phase.IDLE;

    @Nullable
    private AEItemKey primary;

    private long crafts;
    private long batchItems;
    private float pressure;
    private float needed;
    private boolean formed;

    @Nullable
    private BlockPos importPos;

    @Nullable
    private BlockPos exportPos;

    public PressureChamberControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, ControllerKind.PRESSURE_CHAMBER, "Pressure chamber controller");
    }

    @Nullable
    @Override
    protected Planned plan(Level level, IPatternDetails pattern) {
        return Planned.of(PneumaticRecipeResolver.pressureChamber(pattern, level));
    }

    @Override
    protected boolean linkRequired() {
        return true;
    }

    @Override
    protected boolean isLinkTarget(Level level, BlockPos pos) {
        return PressureChamberProbe.isChamberBlock(level, pos);
    }

    @Override
    protected boolean busy() {
        return phase != Phase.IDLE;
    }

    @Override
    protected void work(Level level) {
        PressureChamberValveBlockEntity valve = link == null ? null : PressureChamberProbe.valve(level, link);
        observe(valve);
        if (valve == null) {
            if (busy() || !owed.isEmpty()) {
                setStall(Stall.NOT_FORMED);
            }
            return;
        }
        if (!PressureChamberProbe.isInterface(level, importPos, InterfaceDirection.IMPORT)) {
            importPos = PressureChamberProbe.findInterface(level, valve, InterfaceDirection.IMPORT);
        }
        if (!PressureChamberProbe.isInterface(level, exportPos, InterfaceDirection.EXPORT)) {
            exportPos = PressureChamberProbe.findInterface(level, valve, InterfaceDirection.EXPORT);
        }
        if (!busy() && owed.isEmpty()) {
            setStall(Stall.NONE);
            return;
        }
        if (importPos == null) {
            setStall(Stall.NO_IMPORT_INTERFACE);
            return;
        }
        if (exportPos == null) {
            setStall(Stall.NO_EXPORT_INTERFACE);
            return;
        }
        switch (phase) {
            case IDLE -> begin();
            case FEEDING -> feed(level);
            case PRESSING -> press(level, valve);
        }
    }

    private void observe(@Nullable PressureChamberValveBlockEntity valve) {
        boolean nowFormed = valve != null;
        float nowPressure = valve == null ? 0 : valve.getPressure();
        float nowNeeded = valve == null || !valve.isValidRecipeInChamber ? 0 : valve.recipePressure;
        if (nowFormed != formed
                || Math.round(nowPressure * PRESSURE_STEPS) != Math.round(pressure * PRESSURE_STEPS)
                || nowNeeded != needed) {
            formed = nowFormed;
            pressure = nowPressure;
            needed = nowNeeded;
            setChanged();
        }
    }

    private void begin() {
        for (Map.Entry<AEItemKey, Long> entry : owed.entrySet()) {
            ControllerTemplate template = templates.get(entry.getKey());
            if (template == null) {
                continue;
            }
            long batch = entry.getValue();
            for (Map.Entry<AEItemKey, Long> input : template.inputMap().entrySet()) {
                long per = input.getValue();
                int stackLimit = input.getKey().toStack().getMaxStackSize();
                batch = Math.min(batch, Math.min(buffered(input.getKey()), Math.max(stackLimit, per)) / per);
            }
            if (batch <= 0) {
                continue;
            }
            queue.clear();
            long total = 0;
            for (Map.Entry<AEItemKey, Long> input : template.inputMap().entrySet()) {
                long amount = input.getValue() * batch;
                long taken = takeFromInput(input.getKey(), amount);
                queue.add(input.getKey().toStack((int) taken));
                total += taken;
            }
            primary = entry.getKey();
            crafts = batch;
            batchItems = total;
            collected.clear();
            activeResult = primary.toStack();
            phase = Phase.FEEDING;
            setStall(Stall.NONE);
            setChanged();
            return;
        }
    }

    private void feed(Level level) {
        PressureChamberInterfaceBlockEntity chamberInterface = PressureChamberProbe.interfaceAt(level, importPos);
        if (chamberInterface == null) {
            return;
        }
        if (!chamberInterface.hasEnoughPressure()) {
            setStall(Stall.LOW_PRESSURE);
            return;
        }
        setStall(Stall.NONE);
        IItemHandler handler = chamberInterface.getItemHandler(null);
        while (!queue.isEmpty() && queue.getFirst().isEmpty()) {
            queue.removeFirst();
        }
        if (queue.isEmpty()) {
            phase = Phase.PRESSING;
            setChanged();
            return;
        }
        if (handler == null || !chamberInterface.getStackInInterface().isEmpty()) {
            return;
        }
        ItemStack head = queue.getFirst();
        ItemStack leftover = handler.insertItem(0, head.copy(), false);
        if (leftover.getCount() != head.getCount()) {
            queue.set(0, leftover);
            setChanged();
        }
    }

    private void press(Level level, PressureChamberValveBlockEntity valve) {
        ControllerTemplate template = primary == null ? null : templates.get(primary);
        if (template == null) {
            reset();
            return;
        }
        setStall(
                valve.isValidRecipeInChamber && !valve.isSufficientPressureInChamber ? Stall.LOW_PRESSURE : Stall.NONE);
        PressureChamberInterfaceBlockEntity chamberInterface = PressureChamberProbe.interfaceAt(level, exportPos);
        IItemHandler handler = chamberInterface == null ? null : chamberInterface.getItemHandler(null);
        if (handler != null) {
            ItemStack waiting = handler.extractItem(0, Integer.MAX_VALUE, true);
            if (!waiting.isEmpty()) {
                if (!takeIntoOutput(waiting)) {
                    setStall(Stall.OUTPUT_FULL);
                    return;
                }
                handler.extractItem(0, waiting.getCount(), false);
                AEItemKey key = AEItemKey.of(waiting);
                if (key != null) {
                    collected.merge(key, (long) waiting.getCount(), Long::sum);
                }
                setChanged();
            }
        }
        for (Map.Entry<AEItemKey, Long> output : template.outputMap().entrySet()) {
            if (collected.getOrDefault(output.getKey(), 0L) < output.getValue() * crafts) {
                return;
            }
        }
        AEItemKey finished = primary;
        long done = crafts;
        reset();
        completeCrafts(finished, done);
    }

    private void reset() {
        phase = Phase.IDLE;
        primary = null;
        crafts = 0;
        batchItems = 0;
        queue.clear();
        collected.clear();
        activeResult = ItemStack.EMPTY;
        markScanNeeded();
        setChanged();
    }

    @Override
    protected void recall(Level level) {
        for (ItemStack stack : queue) {
            restoreToInput(level, stack);
        }
        reset();
    }

    @Override
    public long bufferedAmount(AEKey key) {
        long total = super.bufferedAmount(key);
        ControllerTemplate template = primary == null ? null : templates.get(primary);
        if (template != null && busy()) {
            total += template.input(key) * crafts;
        }
        return total;
    }

    @Override
    public float craftProgress() {
        ControllerTemplate template = primary == null ? null : templates.get(primary);
        if (phase == Phase.IDLE || template == null || batchItems <= 0) {
            return 0.0F;
        }
        if (phase == Phase.FEEDING) {
            long left = 0;
            for (ItemStack stack : queue) {
                left += stack.getCount();
            }
            return 0.5F * (batchItems - left) / batchItems;
        }
        long expected = 0;
        long have = 0;
        for (Map.Entry<AEItemKey, Long> output : template.outputMap().entrySet()) {
            long want = output.getValue() * crafts;
            expected += want;
            have += Math.min(want, collected.getOrDefault(output.getKey(), 0L));
        }
        return expected <= 0 ? 0.5F : 0.5F + 0.5F * have / expected;
    }

    @Override
    protected Component detailLine() {
        if (link == null) {
            return Component.translatable(KEY + "unlinked");
        }
        if (!formed) {
            return Component.translatable(KEY + "not_formed");
        }
        String now = String.format("%.1f", pressure);
        return needed != 0
                ? Component.translatable(KEY + "pressure_needed", now, String.format("%.1f", needed))
                : Component.translatable(KEY + "pressure", now);
    }

    @Override
    protected int extraSignature() {
        int hash = phase.ordinal();
        hash = 31 * hash + Math.round(pressure * PRESSURE_STEPS);
        hash = 31 * hash + Float.hashCode(needed);
        return 31 * hash + Boolean.hashCode(formed);
    }

    @Override
    protected void saveExtra(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString(PHASE_KEY, phase.name());
        if (primary != null) {
            CompoundTag primaryTag = new CompoundTag();
            ItemCounts.putKey(primaryTag, primary, registries);
            tag.put(PRIMARY_KEY, primaryTag);
        }
        tag.putLong(CRAFTS_KEY, crafts);
        ListTag queued = new ListTag();
        for (ItemStack stack : queue) {
            if (!stack.isEmpty()) {
                queued.add(stack.save(registries));
            }
        }
        tag.put(QUEUE_KEY, queued);
        tag.put(COLLECTED_KEY, ItemCounts.save(collected, registries));
        tag.putFloat(PRESSURE_KEY, pressure);
        tag.putFloat(NEEDED_KEY, needed);
        tag.putBoolean(FORMED_KEY, formed);
    }

    @Override
    protected void loadExtra(CompoundTag tag, HolderLookup.Provider registries) {
        phase = EnumNames.byName(Phase.values(), tag.getString(PHASE_KEY), Phase.IDLE);
        primary = tag.contains(PRIMARY_KEY)
                ? ItemCounts.key(tag.getCompound(PRIMARY_KEY), ItemCounts.LEGACY_ID_TAG, registries)
                : null;
        crafts = tag.getLong(CRAFTS_KEY);
        queue.clear();
        ListTag queued = tag.getList(QUEUE_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < queued.size(); i++) {
            ItemStack.parse(registries, queued.getCompound(i)).ifPresent(queue::add);
        }
        ItemCounts.load(collected, tag, COLLECTED_KEY, registries);
        pressure = tag.getFloat(PRESSURE_KEY);
        needed = tag.getFloat(NEEDED_KEY);
        formed = tag.getBoolean(FORMED_KEY);
        ControllerTemplate template = primary == null ? null : templates.get(primary);
        batchItems = 0;
        if (template != null) {
            for (long per : template.inputMap().values()) {
                batchItems += per * crafts;
            }
        }
        if (primary == null) {
            phase = Phase.IDLE;
        }
    }
}
