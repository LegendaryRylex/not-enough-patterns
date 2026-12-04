package dev.rylex.nep.linker;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class LinkProfiles {
    private LinkProfiles() {}

    private static final List<LinkProfile> PROFILES = new CopyOnWriteArrayList<>();

    public static void register(LinkProfile profile) {
        PROFILES.add(profile);
    }

    public static List<LinkProfile> enabled() {
        return PROFILES.stream().filter(LinkProfile::enabled).toList();
    }

    public static boolean anyEnabled() {
        return PROFILES.stream().anyMatch(LinkProfile::enabled);
    }

    @Nullable
    public static LinkProfile controllerAt(Level level, BlockPos pos) {
        for (LinkProfile profile : enabled()) {
            if (profile.isController(level, pos)) {
                return profile;
            }
        }
        return null;
    }

    @Nullable
    public static LinkProfile active(ItemStack stack) {
        List<LinkProfile> enabled = enabled();
        String chosen = stack.get(NepLinker.PROFILE.get());
        if (chosen != null) {
            for (LinkProfile profile : enabled) {
                if (profile.id().equals(chosen)) {
                    return profile;
                }
            }
        }
        for (LinkProfile profile : enabled) {
            if (profile.hasPlan(stack)) {
                return profile;
            }
        }
        return enabled.isEmpty() ? null : enabled.getFirst();
    }

    public static boolean holding(ItemStack stack, LinkProfile profile) {
        return stack.getItem() instanceof LinkerItem && active(stack) == profile;
    }

    static void select(ItemStack stack, LinkProfile profile) {
        stack.set(NepLinker.PROFILE.get(), profile.id());
    }
}
