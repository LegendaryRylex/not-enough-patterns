package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.machine.PushOutcome;
import dev.rylex.nep.machine.RejectLog;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

abstract class PneumaticCraftingMachine<B extends BlockEntity> implements ICraftingMachine {

    private static final int MAX_MEMOIZED_REJECTS = 512;

    private static final Map<String, Set<AEItemKey>> UNSATISFIABLE = new HashMap<>();
    private static final RejectLog REJECT_LOG = new RejectLog();

    protected final B machine;
    private final BooleanSupplier enabled;
    private final String label;

    protected PneumaticCraftingMachine(B machine, BooleanSupplier enabled, String label) {
        this.machine = machine;
        this.enabled = enabled;
        this.label = label;
    }

    static void clearCache() {
        UNSATISFIABLE.clear();
        REJECT_LOG.clear();
    }

    protected abstract PushOutcome attempt(Level level, IPatternDetails pattern, Map<AEKey, Long> provided);

    @Override
    public PatternContainerGroup getCraftingMachineInfo() {
        ItemStack icon = new ItemStack(machine.getBlockState().getBlock());
        return new PatternContainerGroup(AEItemKey.of(icon), icon.getHoverName(), List.of());
    }

    @Override
    public boolean acceptsPlans() {
        return enabled.getAsBoolean();
    }

    @Override
    public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs, Direction ejectionDirection) {
        Level level = machine.getLevel();
        if (level == null || level.isClientSide() || !enabled.getAsBoolean()) {
            return false;
        }
        AEItemKey key = pattern.getDefinition();
        Set<AEItemKey> unsatisfiable = UNSATISFIABLE.computeIfAbsent(label, ignored -> new HashSet<>());
        if (unsatisfiable.contains(key)) {
            return false;
        }
        Map<AEKey, Long> provided = new HashMap<>();
        for (KeyCounter counter : inputs) {
            for (var entry : counter) {
                provided.merge(entry.getKey(), entry.getLongValue(), Long::sum);
            }
        }
        PushOutcome outcome = attempt(level, pattern, provided);
        if (outcome.unsatisfiable() && unsatisfiable.size() < MAX_MEMOIZED_REJECTS) {
            unsatisfiable.add(key);
        }
        log(level, pattern, outcome);
        return outcome.accepted();
    }

    @Nullable
    protected static String mismatch(Map<AEKey, Long> provided, PneumaticRecipeResolver.Plan<?> plan) {
        Map<AEKey, Long> expected = new HashMap<>();
        for (int slot = 0; slot < plan.inputs().size(); slot++) {
            expected.merge(plan.inputs().get(slot).what(), plan.amount(slot), Long::sum);
        }
        return provided.equals(expected)
                ? null
                : "pushed " + provided + " does not match the recipe's inputs " + expected;
    }

    protected static GenericStack scaled(PneumaticRecipeResolver.Plan<?> plan, int slot) {
        return new GenericStack(plan.inputs().get(slot).what(), plan.amount(slot));
    }

    private void log(Level level, IPatternDetails pattern, PushOutcome outcome) {
        if (!NepConfig.debugLogging()) {
            return;
        }
        if (!outcome.accepted()
                && !outcome.unsatisfiable()
                && !REJECT_LOG.shouldLog(level, machine.getBlockPos(), outcome.detail())) {
            return;
        }
        Nep.LOGGER.info(
                "{} {} {} push: {} (output={})",
                label,
                machine.getBlockPos(),
                outcome.accepted() ? "accepted" : "rejected",
                outcome.detail(),
                pattern.getOutputs().isEmpty()
                        ? "?"
                        : pattern.getOutputs().get(0).toString());
    }
}
