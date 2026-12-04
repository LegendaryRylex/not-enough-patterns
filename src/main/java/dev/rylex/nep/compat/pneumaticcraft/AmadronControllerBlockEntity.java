package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import dev.rylex.nep.util.EnumNames;
import dev.rylex.nep.util.ItemCounts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import me.desht.pneumaticcraft.common.amadron.AmadronOfferManager;
import me.desht.pneumaticcraft.common.entity.drone.AmadroneEntity;
import me.desht.pneumaticcraft.common.entity.drone.AmadroneEntity.AmadronAction;
import me.desht.pneumaticcraft.common.inventory.AmadronMenu;
import me.desht.pneumaticcraft.common.recipes.amadron.AmadronOffer;
import me.desht.pneumaticcraft.common.registry.ModDataComponents;
import me.desht.pneumaticcraft.common.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Amadron drones collect the payment from, and deliver the goods to, this block's item handler. */
public class AmadronControllerBlockEntity extends PneumaticControllerBlockEntity {

    private static final String KEY = "gui.nep.amadron_controller.";
    private static final int MAX_STACKS = 36;
    private static final int DRONE_GRACE_TICKS = 40;
    private static final int LATE_DELIVERY_TICKS = 2_400;

    private static final String PHASE_KEY = "Phase";
    private static final String PRIMARY_KEY = "Primary";
    private static final String UNITS_KEY = "Units";
    private static final String ORDERED_KEY = "Ordered";
    private static final String PAYMENT_KEY = "Payment";
    private static final String ARRIVED_KEY = "Arrived";
    private static final String DRONE_KEY = "Drone";
    private static final String WAIT_KEY = "Wait";
    private static final String OWNER_KEY = "Owner";
    private static final String STOCK_KEY = "Stock";

    enum Phase {
        IDLE,
        PAYING,
        DELIVERING
    }

    private final List<ItemStack> payment = new ArrayList<>();
    private final IItemHandler droneView = new DroneView();

    private Phase phase = Phase.IDLE;

    @Nullable
    private AEItemKey primary;

    private long units;
    private long ordered;
    private long arrived;
    private int waitTicks;
    private int stock = -1;

    @Nullable
    private UUID drone;

    private String owner = "";

    public AmadronControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, ControllerKind.AMADRON, "Amadron controller");
    }

    @Override
    void onPlacedBy(Player player) {
        owner = player.getGameProfile().getName();
        setChanged();
    }

    @Nullable
    @Override
    protected Planned plan(Level level, IPatternDetails pattern) {
        return Planned.of(PneumaticRecipeResolver.amadron(pattern));
    }

    @Override
    protected boolean linkRequired() {
        return false;
    }

    @Override
    protected boolean isLinkTarget(Level level, BlockPos pos) {
        return false;
    }

    @Override
    protected boolean busy() {
        return phase != Phase.IDLE;
    }

    @Override
    protected void work(Level level) {
        switch (phase) {
            case IDLE -> placeOrder(level);
            case PAYING -> awaitPayment(level);
            case DELIVERING -> awaitDelivery();
        }
    }

    private void placeOrder(Level level) {
        if (owed.isEmpty()) {
            setStall(Stall.NONE);
            return;
        }
        Stall reason = Stall.NONE;
        for (Map.Entry<AEItemKey, Long> entry : owed.entrySet()) {
            ControllerTemplate template = templates.get(entry.getKey());
            AmadronOffer offer = template == null ? null : activeOffer(template);
            if (offer == null) {
                reason = Stall.OFFER_GONE;
                continue;
            }
            observeStock(offer.getStock());
            Map<AEItemKey, Long> inputs = template.inputMap();
            if (inputs.size() != 1) {
                reason = Stall.OFFER_GONE;
                continue;
            }
            AEItemKey price = inputs.keySet().iterator().next();
            long perUnit = inputs.get(price);
            long goodsPerUnit = template.output(entry.getKey());
            long count = Math.min(entry.getValue(), buffered(price) / perUnit);
            count = Math.min(count, MAX_STACKS * (long) price.toStack().getMaxStackSize() / perUnit);
            count = Math.min(count, MAX_STACKS * (long) entry.getKey().toStack().getMaxStackSize() / goodsPerUnit);
            if (offer.getStock() >= 0) {
                count = Math.min(count, offer.getStock());
                if (offer.getStock() == 0) {
                    reason = Stall.OUT_OF_STOCK;
                    continue;
                }
            }
            while (count > 0
                    && !fitsInOutput(entry.getKey().toStack((int) Math.min(Integer.MAX_VALUE, goodsPerUnit * count)))) {
                count--;
            }
            if (count <= 0) {
                continue;
            }
            if (order(level, offer, entry.getKey(), price, perUnit, (int) count)) {
                setStall(Stall.NONE);
                return;
            }
            reason = Stall.OUT_OF_STOCK;
        }
        setStall(reason);
    }

    private boolean order(Level level, AmadronOffer offer, AEItemKey goods, AEItemKey price, long perUnit, int count) {
        long due = perUnit * count;
        long taken = takeFromInput(price, due);
        payment.clear();
        int stackSize = price.toStack().getMaxStackSize();
        long left = taken;
        while (left > 0) {
            int chunk = (int) Math.min(left, stackSize);
            payment.add(price.toStack(chunk));
            left -= chunk;
        }
        GlobalPos here = GlobalPos.of(level.dimension(), getBlockPos());
        ItemStack tablet = new ItemStack(ModItems.AMADRON_TABLET.get());
        tablet.set(ModDataComponents.AMADRON_ITEM_POS.get(), here);
        tablet.set(ModDataComponents.AMADRON_FLUID_POS.get(), here);
        String buyer = owner.isEmpty() ? getDisplayName().getString() : owner;
        AmadroneEntity spawned = taken == due ? AmadronMenu.retrieveOrder(buyer, offer, count, here, here) : null;
        if (spawned == null) {
            for (ItemStack stack : payment) {
                restoreToInput(level, stack);
            }
            payment.clear();
            return false;
        }
        spawned.setHandlingOffer(offer.getOfferId(), count, tablet, buyer, AmadronAction.TAKING_PAYMENT);
        drone = spawned.getUUID();
        primary = goods;
        units = count;
        ordered = count;
        arrived = 0;
        waitTicks = 0;
        activeResult = goods.toStack();
        phase = Phase.PAYING;
        setChanged();
        return true;
    }

    @Nullable
    private static AmadronOffer activeOffer(ControllerTemplate template) {
        AmadronOfferManager offers = AmadronOfferManager.getInstance();
        return offers.isActive(template.recipe()) ? offers.getOffer(template.recipe()) : null;
    }

    private void observeStock(int now) {
        if (now != stock) {
            stock = now;
            setChanged();
        }
    }

    private void awaitPayment(Level level) {
        waitTicks++;
        if (paymentCollected()) {
            phase = Phase.DELIVERING;
            waitTicks = 0;
            setChanged();
            return;
        }
        boolean gone = drone == null
                || (level instanceof ServerLevel server
                        && server.getEntity(drone) == null
                        && level.isLoaded(getBlockPos()));
        if (gone && waitTicks > DRONE_GRACE_TICKS) {
            for (ItemStack stack : payment) {
                restoreToInput(level, stack);
            }
            reset();
            setStall(Stall.NONE);
        }
    }

    private void awaitDelivery() {
        waitTicks++;
        setStall(waitTicks > LATE_DELIVERY_TICKS ? Stall.AWAITING_DRONE : Stall.NONE);
    }

    private boolean paymentCollected() {
        for (ItemStack stack : payment) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private long acceptable(AEItemKey key) {
        ControllerTemplate template = primary == null ? null : templates.get(primary);
        if (phase == Phase.IDLE || template == null || !key.equals(primary)) {
            return 0;
        }
        return template.output(key) * units - arrived;
    }

    private void credit(long amount) {
        ControllerTemplate template = primary == null ? null : templates.get(primary);
        if (template == null) {
            return;
        }
        long per = template.output(primary);
        arrived += amount;
        long crafts = per <= 0 ? 0 : arrived / per;
        if (crafts > 0) {
            arrived -= crafts * per;
            units -= crafts;
            AEItemKey finished = primary;
            if (units <= 0) {
                reset();
            }
            completeCrafts(finished, crafts);
        }
        setChanged();
    }

    private void reset() {
        phase = Phase.IDLE;
        primary = null;
        units = 0;
        ordered = 0;
        arrived = 0;
        waitTicks = 0;
        drone = null;
        payment.clear();
        activeResult = ItemStack.EMPTY;
        markScanNeeded();
        setChanged();
    }

    @Override
    protected void recall(Level level) {
        for (ItemStack stack : payment) {
            restoreToInput(level, stack);
        }
        reset();
    }

    @Override
    public long bufferedAmount(AEKey key) {
        long total = super.bufferedAmount(key);
        ControllerTemplate template = primary == null ? null : templates.get(primary);
        if (template != null && busy()) {
            total += template.input(key) * units;
        }
        return total;
    }

    @Override
    IItemHandler itemHandlerForSide(@Nullable Direction side) {
        return droneView;
    }

    @Override
    public float craftProgress() {
        if (phase == Phase.IDLE || ordered <= 0) {
            return 0.0F;
        }
        if (phase == Phase.PAYING) {
            return 0.25F;
        }
        return 0.5F + 0.5F * (ordered - units) / ordered;
    }

    @Override
    protected Component detailLine() {
        return switch (phase) {
            case PAYING -> Component.translatable(KEY + "paying", ordered);
            case DELIVERING -> Component.translatable(KEY + "delivering", ordered - units, ordered);
            case IDLE ->
                stock >= 0 ? Component.translatable(KEY + "stock", stock) : Component.translatable(KEY + "ready");
        };
    }

    @Override
    protected int extraSignature() {
        int hash = phase.ordinal();
        hash = 31 * hash + Long.hashCode(units);
        hash = 31 * hash + Long.hashCode(ordered);
        return 31 * hash + stock;
    }

    @Override
    protected void saveExtra(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString(PHASE_KEY, phase.name());
        if (primary != null) {
            CompoundTag primaryTag = new CompoundTag();
            ItemCounts.putKey(primaryTag, primary, registries);
            tag.put(PRIMARY_KEY, primaryTag);
        }
        tag.putLong(UNITS_KEY, units);
        tag.putLong(ORDERED_KEY, ordered);
        tag.putLong(ARRIVED_KEY, arrived);
        tag.putInt(WAIT_KEY, waitTicks);
        tag.putInt(STOCK_KEY, stock);
        tag.putString(OWNER_KEY, owner);
        if (drone != null) {
            tag.putUUID(DRONE_KEY, drone);
        }
        ListTag held = new ListTag();
        for (ItemStack stack : payment) {
            if (!stack.isEmpty()) {
                held.add(stack.save(registries));
            }
        }
        tag.put(PAYMENT_KEY, held);
    }

    @Override
    protected void loadExtra(CompoundTag tag, HolderLookup.Provider registries) {
        phase = EnumNames.byName(Phase.values(), tag.getString(PHASE_KEY), Phase.IDLE);
        primary = tag.contains(PRIMARY_KEY)
                ? ItemCounts.key(tag.getCompound(PRIMARY_KEY), ItemCounts.LEGACY_ID_TAG, registries)
                : null;
        units = tag.getLong(UNITS_KEY);
        ordered = tag.getLong(ORDERED_KEY);
        arrived = tag.getLong(ARRIVED_KEY);
        waitTicks = tag.getInt(WAIT_KEY);
        stock = tag.contains(STOCK_KEY) ? tag.getInt(STOCK_KEY) : -1;
        owner = tag.getString(OWNER_KEY);
        drone = tag.hasUUID(DRONE_KEY) ? tag.getUUID(DRONE_KEY) : null;
        payment.clear();
        ListTag held = tag.getList(PAYMENT_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < held.size(); i++) {
            ItemStack.parse(registries, held.getCompound(i)).ifPresent(payment::add);
        }
        if (primary == null) {
            phase = Phase.IDLE;
        }
    }

    private final class DroneView implements IItemHandler {
        @Override
        public int getSlots() {
            return MAX_STACKS + 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return phase == Phase.PAYING && slot < payment.size() ? payment.get(slot) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            AEItemKey key = AEItemKey.of(stack);
            if (slot != MAX_STACKS || key == null) {
                return stack;
            }
            long room = acceptable(key);
            if (room <= 0) {
                return stack;
            }
            int moving = (int) Math.min(room, stack.getCount());
            ItemStack part = stack.copyWithCount(moving);
            if (!fitsInOutput(part)) {
                return stack;
            }
            if (!simulate) {
                takeIntoOutput(part);
                credit(moving);
            }
            return stack.copyWithCount(stack.getCount() - moving);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (phase != Phase.PAYING || slot >= payment.size() || amount <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack held = payment.get(slot);
            int moving = Math.min(amount, held.getCount());
            ItemStack out = held.copyWithCount(moving);
            if (!simulate && moving > 0) {
                held.shrink(moving);
                setChanged();
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            AEItemKey key = AEItemKey.of(stack);
            return slot == MAX_STACKS && key != null && acceptable(key) > 0;
        }
    }
}
