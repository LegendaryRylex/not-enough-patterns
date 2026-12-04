package dev.rylex.nep.linker;

import dev.rylex.nep.Nep;
import dev.rylex.nep.NepGameTests;
import dev.rylex.nep.hub.HubLink;
import dev.rylex.nep.hub.HubLinkProfile;
import dev.rylex.nep.hub.HubRole;
import dev.rylex.nep.hub.NepContent;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

public final class LinkerMigrationGameTest {

    private LinkerMigrationGameTest() {}

    public static void register(NepGameTests.Batch batch) {
        batch.add("every_retired_linker_loads_as_the_linker", LinkerMigrationGameTest::everyRetiredLinkerLoads)
                .add(
                        "a_retired_hub_linker_keeps_its_plan_and_profile",
                        LinkerMigrationGameTest::aRetiredHubLinkerKeepsItsPlan);
    }

    private static void everyRetiredLinkerLoads(GameTestHelper helper) {
        for (String retired : NepLinker.RETIRED_LINKERS) {
            CompoundTag tag = new CompoundTag();
            tag.putString("id", Nep.id(retired).toString());
            tag.putInt("count", 1);
            ItemStack loaded = parse(helper, tag);
            helper.assertTrue(
                    loaded.is(NepLinker.LINKER.get()), retired + " loaded as " + loaded.getItem() + ", not the Linker");
        }
        helper.succeed();
    }

    private static void aRetiredHubLinkerKeepsItsPlan(GameTestHelper helper) {
        ItemStack linker = new ItemStack(NepLinker.LINKER.get());
        linker.set(NepContent.HUB_PLAN.get(), List.of(new HubLink(new BlockPos(1, 2, 3), HubRole.OUTPUT)));
        Tag encoded = ItemStack.CODEC
                .encodeStart(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), linker)
                .getOrThrow();
        CompoundTag tag = (CompoundTag) encoded;
        tag.putString("id", Nep.id("hub_linker").toString());

        ItemStack loaded = parse(helper, tag);

        List<HubLink> links = HubLinkProfile.plan(loaded);
        helper.assertTrue(
                loaded.is(NepLinker.LINKER.get())
                        && links.size() == 1
                        && links.getFirst().pos().equals(new BlockPos(1, 2, 3))
                        && links.getFirst().role() == HubRole.OUTPUT,
                "the Hub Linker's plan did not survive the move to the Linker: " + links);
        helper.assertTrue(
                LinkProfiles.active(loaded) == HubLinkProfile.INSTANCE,
                "a loaded Hub Linker plan did not select the Machine Hub profile");
        helper.succeed();
    }

    private static ItemStack parse(GameTestHelper helper, CompoundTag tag) {
        return ItemStack.OPTIONAL_CODEC
                .parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), tag)
                .result()
                .orElse(ItemStack.EMPTY);
    }
}
