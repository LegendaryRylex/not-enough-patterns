package dev.rylex.nep.linker;

import dev.rylex.nep.Nep;
import dev.rylex.nep.hub.HubLink;
import dev.rylex.nep.hub.HubLinkProfile;
import dev.rylex.nep.hub.HubRole;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Nep.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LinkerMigrationGameTest {

    private static final String TEMPLATE = "empty_5x5x5";
    private static final String BATCH = "nep_linker";

    private LinkerMigrationGameTest() {}

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void everyRetiredLinkerLoadsAsTheLinker(GameTestHelper helper) {
        for (String retired : NepLinker.RETIRED_LINKERS) {
            ItemStack loaded = load(helper, retired, new CompoundTag());
            helper.assertTrue(
                    loaded.is(NepLinker.LINKER.get()), retired + " loaded as " + loaded.getItem() + ", not the Linker");
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void aRetiredHubLinkerKeepsItsPlanAndProfile(GameTestHelper helper) {
        CompoundTag link = new CompoundTag();
        link.put("pos", new IntArrayTag(new int[] {1, 2, 3}));
        link.putString("role", "output");
        ListTag plan = new ListTag();
        plan.add(link);
        CompoundTag components = new CompoundTag();
        components.put("nep:hub_plan", plan);

        ItemStack loaded = load(helper, "hub_linker", components);

        List<HubLink> links = HubLinkProfile.plan(loaded);
        helper.assertTrue(
                links.size() == 1
                        && links.getFirst().pos().equals(new BlockPos(1, 2, 3))
                        && links.getFirst().role() == HubRole.OUTPUT,
                "the Hub Linker's plan did not survive the move to the Linker: " + links);
        helper.assertTrue(
                LinkProfiles.active(loaded) == HubLinkProfile.INSTANCE,
                "a loaded Hub Linker plan did not select the Machine Hub profile");
        helper.succeed();
    }

    private static ItemStack load(GameTestHelper helper, String retired, CompoundTag components) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", Nep.id(retired).toString());
        tag.putInt("count", 1);
        if (!components.isEmpty()) {
            tag.put("components", components);
        }
        return ItemStack.parseOptional(helper.getLevel().registryAccess(), tag);
    }
}
