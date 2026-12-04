package dev.rylex.nep.hub;

import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import com.mojang.serialization.Codec;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.linker.LinkedController;
import dev.rylex.nep.util.SubLevels;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

public class MachineHubBlockEntity extends BlockEntity implements MenuProvider, LinkedController {

    private static final Codec<List<HubLink>> LINKS_CODEC = HubLink.CODEC.listOf();
    private static final String LINKS_KEY = "Links";

    private static final int RETURN_INTERVAL = 10;

    private record Side(BlockPos pos, @Nullable Direction face) {}

    private final List<HubLink> links = new ArrayList<>();
    private final Map<Side, BlockCapabilityCache<IItemHandler, Direction>> itemCaches = new HashMap<>();
    private final Map<Side, BlockCapabilityCache<IFluidHandler, Direction>> fluidCaches = new HashMap<>();
    private final MachineHubStorage storage = new MachineHubStorage(this);

    private HubGridNode node = new HubGridNode(this);

    private HubStatus status = HubStatus.OK;
    private int returnCooldown;

    public MachineHubBlockEntity(BlockPos pos, BlockState state) {
        super(NepContent.MACHINE_HUB_BLOCK_ENTITY.get(), pos, state);
    }

    public IInWorldGridNodeHost gridNodeHost() {
        return node;
    }

    public MachineHubStorage storage() {
        return storage;
    }

    public HubStatus status() {
        return status;
    }

    public List<HubLink> links() {
        return List.copyOf(links);
    }

    @Override
    public List<Line> linkLines() {
        return links.stream()
                .map(link -> new Line(link.pos(), role(link.role())))
                .toList();
    }

    private static Role role(HubRole role) {
        return switch (role) {
            case INPUT -> Role.INPUT;
            case OUTPUT -> Role.OUTPUT;
            case BOTH -> Role.OTHER;
        };
    }

    public boolean routing() {
        return NepConfig.machineHubEnabled() && !links.isEmpty() && node.isActive();
    }

    public List<HubTarget> targets() {
        if (!routing() || !(level instanceof ServerLevel)) {
            return List.of();
        }
        List<HubTarget> resolved = new ArrayList<>(links.size());
        for (HubLink link : links) {
            HubTarget target = resolve(link);
            if (!target.isEmpty()) {
                resolved.add(target);
            }
        }
        return resolved;
    }

    public void serverTick(ServerLevel level) {
        node.create(level, worldPosition);
        if (returnCooldown > 0) {
            returnCooldown--;
            return;
        }
        returnCooldown = RETURN_INTERVAL - 1;
        status = returnOutputs();
    }

    private HubStatus returnOutputs() {
        IGrid grid = node.grid();
        if (grid == null || !node.connected()) {
            return HubStatus.NO_NETWORK;
        }
        if (node.missingChannel()) {
            return HubStatus.NO_CHANNEL;
        }
        if (!node.isActive()) {
            return HubStatus.OFFLINE;
        }
        List<HubTarget> targets = targets();
        boolean returns = false;
        for (HubTarget target : targets) {
            returns |= target.provides();
        }
        if (!returns) {
            return HubStatus.OK;
        }
        HubReturn.Outcome outcome =
                HubReturn.push(targets, grid.getStorageService().getInventory(), IActionSource.empty());
        return outcome.refused() ? HubStatus.FULL : HubStatus.OK;
    }

    public HubTarget resolve(HubLink link) {
        Side side = new Side(link.pos(), link.face());
        return new HubTarget(link, itemHandler(side), fluidHandler(side));
    }

    @Nullable
    private IItemHandler itemHandler(Side side) {
        return cached(itemCaches, Capabilities.ItemHandler.BLOCK, side);
    }

    @Nullable
    private IFluidHandler fluidHandler(Side side) {
        return cached(fluidCaches, Capabilities.FluidHandler.BLOCK, side);
    }

    @Nullable
    private <T> T cached(
            Map<Side, BlockCapabilityCache<T, Direction>> caches, BlockCapability<T, Direction> capability, Side side) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        return caches.computeIfAbsent(
                        side,
                        at -> BlockCapabilityCache.create(
                                capability, serverLevel, at.pos(), at.face(), this::stillLinked, () -> {}))
                .getCapability();
    }

    public boolean canLink(BlockPos pos) {
        return canLink(pos, HubRules.load());
    }

    private boolean canLink(BlockPos pos, HubRules rules) {
        if (level == null || pos.equals(worldPosition)) {
            return false;
        }
        if (level.getBlockEntity(pos) instanceof MachineHubBlockEntity || HubScan.networkBlock(level, pos)) {
            return false;
        }
        if (rules.unlinkable(level.getBlockState(pos))) {
            return false;
        }
        return SubLevels.sameSubLevel(level, worldPosition, pos) && withinRange(pos);
    }

    public boolean withinRange(BlockPos pos) {
        return !HubScan.beyond(worldPosition, pos, NepConfig.machineHubLinkRange());
    }

    public int applyPlan(List<HubLink> plan) {
        Map<BlockPos, HubLink> existing = new HashMap<>();
        for (HubLink link : links) {
            existing.put(link.pos(), link);
        }
        List<HubLink> accepted = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        int limit = NepConfig.machineHubMaximumLinks();
        HubRules rules = HubRules.load();
        for (HubLink link : plan) {
            if (accepted.size() >= limit || !seen.add(link.pos()) || !canLink(link.pos(), rules)) {
                continue;
            }
            accepted.add(carryOver(existing.get(link.pos()), link));
        }
        setLinks(accepted);
        return accepted.size();
    }

    private static HubLink carryOver(@Nullable HubLink previous, HubLink proposed) {
        if (previous == null) {
            return proposed;
        }
        return proposed.withFace(previous.face())
                .withPriority(previous.priority())
                .withInsertFilter(previous.insertFilter())
                .withReturnFilter(previous.returnFilter());
    }

    public List<HubLink> scan() {
        if (level == null) {
            return List.of();
        }
        return HubScan.propose(
                level,
                worldPosition,
                NepConfig.machineHubLinkRange(),
                NepConfig.machineHubScanBudget(),
                NepConfig.machineHubCasingDepth(),
                NepConfig.machineHubMaximumLinks());
    }

    public void clearLinks() {
        setLinks(List.of());
    }

    public void setRole(int index, HubRole role) {
        editLink(index, link -> link.withRole(role));
    }

    public void setFace(int index, @Nullable Direction face) {
        editLink(index, link -> link.withFace(face));
    }

    public void setPriority(int index, int priority) {
        editLink(index, link -> link.withPriority(priority));
    }

    public void setInsertFilter(int index, int slot, @Nullable AEKey key) {
        editLink(index, link -> link.withInsertFilter(link.insertFilter().withKey(slot, key)));
    }

    public void setReturnFilter(int index, int slot, @Nullable AEKey key) {
        editLink(index, link -> link.withReturnFilter(link.returnFilter().withKey(slot, key)));
    }

    public void toggleInsertFilterMode(int index) {
        editLink(index, link -> link.withInsertFilter(link.insertFilter().toggled()));
    }

    public void toggleReturnFilterMode(int index) {
        editLink(index, link -> link.withReturnFilter(link.returnFilter().toggled()));
    }

    private void editLink(int index, UnaryOperator<HubLink> edit) {
        if (index < 0 || index >= links.size()) {
            return;
        }
        List<HubLink> updated = new ArrayList<>(links);
        updated.set(index, edit.apply(updated.get(index)));
        setLinks(updated);
    }

    public void removeLink(int index) {
        if (index < 0 || index >= links.size()) {
            return;
        }
        List<HubLink> updated = new ArrayList<>(links);
        updated.remove(index);
        setLinks(updated);
    }

    private boolean stillLinked() {
        return !isRemoved();
    }

    private void setLinks(List<HubLink> updated) {
        int before = node.channelDemand();
        links.clear();
        links.addAll(updated);
        forgetUnlinkedCaches();
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        int after = node.channelDemand();
        if (before == after) {
            return;
        }
        if (before == 0 || after == 0) {
            rebuildNode();
        } else {
            node.repath();
        }
    }

    private void rebuildNode() {
        CompoundTag carried = new CompoundTag();
        node.save(carried);
        node.destroy();
        node = new HubGridNode(this);
        node.load(carried);
        if (level != null) {
            node.create(level, worldPosition);
        }
    }

    private void forgetUnlinkedCaches() {
        Set<Side> linked = new HashSet<>();
        for (HubLink link : links) {
            linked.add(new Side(link.pos(), link.face()));
        }
        itemCaches.keySet().retainAll(linked);
        fluidCaches.keySet().retainAll(linked);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        node.destroy();
        itemCaches.clear();
        fluidCaches.clear();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        node.destroy();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        node.save(tag);
        writeLinks(tag, registries);
    }

    private void writeLinks(CompoundTag tag, HolderLookup.Provider registries) {
        LINKS_CODEC
                .encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), List.copyOf(links))
                .resultOrPartial(error -> Nep.LOGGER.warn("Machine Hub links could not be saved: {}", error))
                .ifPresent(encoded -> tag.put(LINKS_KEY, encoded));
    }

    private void readLinks(CompoundTag tag, HolderLookup.Provider registries) {
        links.clear();
        if (!tag.contains(LINKS_KEY, Tag.TAG_LIST)) {
            return;
        }
        LINKS_CODEC
                .parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get(LINKS_KEY))
                .resultOrPartial(error -> Nep.LOGGER.warn("Machine Hub links could not be read: {}", error))
                .ifPresent(links::addAll);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeLinks(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        readLinks(tag, registries);
    }

    @Override
    public void onDataPacket(
            Connection net, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        readLinks(packet.getTag(), registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        node.load(tag);
        itemCaches.clear();
        fluidCaches.clear();
        readLinks(tag, registries);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        List<HubLink> plan = input.getOrDefault(NepContent.HUB_PLAN.get(), List.<HubLink>of());
        if (!plan.isEmpty() && level instanceof ServerLevel) {
            applyPlan(plan);
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int windowId, Inventory inventory, Player player) {
        return new MachineHubMenu(windowId, inventory, worldPosition);
    }

    @Nullable
    public static MachineHubBlockEntity at(@Nullable Level level, BlockPos pos) {
        return level != null && level.getBlockEntity(pos) instanceof MachineHubBlockEntity hub ? hub : null;
    }
}
