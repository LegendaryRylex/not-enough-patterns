package dev.rylex.nep.machine;

import java.util.function.IntSupplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class MatrixFluidBuffer implements IFluidHandler {

    private final int tanks;
    private final FluidStack[] contents;
    private final IntSupplier capacity;
    private final Runnable onChanged;

    public MatrixFluidBuffer(int tanks, IntSupplier capacity, Runnable onChanged) {
        this.tanks = tanks;
        this.contents = new FluidStack[tanks];
        this.capacity = capacity;
        this.onChanged = onChanged;
        for (int tank = 0; tank < tanks; tank++) {
            contents[tank] = FluidStack.EMPTY;
        }
    }

    @Override
    public int getTanks() {
        return tanks;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return contents[tank];
    }

    @Override
    public int getTankCapacity(int tank) {
        return capacity.getAsInt();
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return true;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) {
            return 0;
        }
        int target = tankIn(contents, resource);
        if (target < 0) {
            return 0;
        }
        FluidStack held = contents[target];
        int room = Math.min(resource.getAmount(), getTankCapacity(target) - held.getAmount());
        if (room <= 0) {
            return 0;
        }
        if (action.execute()) {
            if (held.isEmpty()) {
                contents[target] = resource.copyWithAmount(room);
            } else {
                held.grow(room);
            }
            onChanged.run();
        }
        return room;
    }

    private int tankIn(FluidStack[] store, FluidStack resource) {
        for (int tank = 0; tank < tanks; tank++) {
            if (FluidStack.isSameFluidSameComponents(store[tank], resource)) {
                return tank;
            }
        }
        for (int tank = 0; tank < tanks; tank++) {
            if (store[tank].isEmpty()) {
                return tank;
            }
        }
        return -1;
    }

    public boolean canFillAll(Iterable<FluidStack> resources) {
        FluidStack[] scratch = new FluidStack[tanks];
        for (int tank = 0; tank < tanks; tank++) {
            scratch[tank] = contents[tank].copy();
        }
        int cap = capacity.getAsInt();
        for (FluidStack resource : resources) {
            if (resource.isEmpty()) {
                continue;
            }
            int target = tankIn(scratch, resource);
            if (target < 0 || cap - scratch[target].getAmount() < resource.getAmount()) {
                return false;
            }
            if (scratch[target].isEmpty()) {
                scratch[target] = resource.copy();
            } else {
                scratch[target].grow(resource.getAmount());
            }
        }
        return true;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) {
            return FluidStack.EMPTY;
        }
        for (int tank = 0; tank < tanks; tank++) {
            FluidStack held = contents[tank];
            if (held.isEmpty() || !FluidStack.isSameFluidSameComponents(held, resource)) {
                continue;
            }
            return drainTank(tank, Math.min(resource.getAmount(), held.getAmount()), action);
        }
        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0) {
            return FluidStack.EMPTY;
        }
        for (int tank = 0; tank < tanks; tank++) {
            if (!contents[tank].isEmpty()) {
                return drainTank(tank, Math.min(maxDrain, contents[tank].getAmount()), action);
            }
        }
        return FluidStack.EMPTY;
    }

    private FluidStack drainTank(int tank, int amount, FluidAction action) {
        FluidStack held = contents[tank];
        FluidStack drained = held.copyWithAmount(amount);
        if (action.execute()) {
            held.shrink(amount);
            if (held.isEmpty()) {
                contents[tank] = FluidStack.EMPTY;
            }
            onChanged.run();
        }
        return drained;
    }

    @FunctionalInterface
    public interface OverflowSink {
        int accept(FluidStack overflow);
    }

    public boolean trimToCapacity(OverflowSink sink) {
        boolean changed = false;
        for (int tank = 0; tank < tanks; tank++) {
            FluidStack held = contents[tank];
            if (held.isEmpty()) {
                continue;
            }
            int excess = held.getAmount() - getTankCapacity(tank);
            if (excess <= 0) {
                continue;
            }
            int accepted = Math.min(excess, sink.accept(held.copyWithAmount(excess)));
            if (accepted <= 0) {
                continue;
            }
            held.shrink(accepted);
            if (held.isEmpty()) {
                contents[tank] = FluidStack.EMPTY;
            }
            changed = true;
        }
        if (changed) {
            onChanged.run();
        }
        return changed;
    }

    public boolean overCapacity() {
        for (int tank = 0; tank < tanks; tank++) {
            FluidStack held = contents[tank];
            if (!held.isEmpty() && held.getAmount() > getTankCapacity(tank)) {
                return true;
            }
        }
        return false;
    }

    public void takeFrom(int tank, int amount) {
        FluidStack held = contents[tank];
        held.shrink(amount);
        if (held.isEmpty()) {
            contents[tank] = FluidStack.EMPTY;
        }
        onChanged.run();
    }

    public boolean isEmpty() {
        for (FluidStack held : contents) {
            if (!held.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public void clear() {
        for (int tank = 0; tank < tanks; tank++) {
            contents[tank] = FluidStack.EMPTY;
        }
        onChanged.run();
    }

    public ListTag save(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int tank = 0; tank < tanks; tank++) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("Tank", tank);
            if (!contents[tank].isEmpty()) {
                entry.put("Fluid", contents[tank].save(registries));
            }
            list.add(entry);
        }
        return list;
    }

    public void load(HolderLookup.Provider registries, ListTag list) {
        clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int tank = entry.getInt("Tank");
            if (tank < 0 || tank >= tanks || !entry.contains("Fluid", Tag.TAG_COMPOUND)) {
                continue;
            }
            contents[tank] = FluidStack.parseOptional(registries, entry.getCompound("Fluid"));
        }
    }
}
