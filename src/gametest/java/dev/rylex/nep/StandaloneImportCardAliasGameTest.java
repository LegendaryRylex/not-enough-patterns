package dev.rylex.nep;

import appeng.core.definitions.AEBlocks;
import dev.rylex.nep.provider.ImportUpgradeHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Nep.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StandaloneImportCardAliasGameTest {

    private static final String TEMPLATE = "empty_5x5x5";
    private static final String BATCH = "nep_standalone_card_alias";

    private static final BlockPos PROVIDER = new BlockPos(2, 1, 2);

    private StandaloneImportCardAliasGameTest() {}

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void theStandaloneCardIdResolvesToNepsCard(GameTestHelper helper) {
        helper.assertTrue(
                BuiltInRegistries.ITEM.get(NepItems.STANDALONE_IMPORT_CARD_ID) == NepItems.IMPORT_CARD.get(),
                "ae2importcard:import_card does not resolve to nep's card, so a world that swaps the standalone"
                        + " mod for nep loses every card");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void aLooseStandaloneCardLoadsAsNepsCard(GameTestHelper helper) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", NepItems.STANDALONE_IMPORT_CARD_ID.toString());
        tag.putInt("count", 3);
        ItemStack loaded = ItemStack.parseOptional(helper.getLevel().registryAccess(), tag);
        helper.assertTrue(
                loaded.is(NepItems.IMPORT_CARD.get()) && loaded.getCount() == 3,
                "a saved standalone card loaded as " + loaded + ", not three of nep's card");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void aProviderSavedByTheStandaloneModLoadsItsCard(GameTestHelper helper) {
        helper.setBlock(PROVIDER, AEBlocks.PATTERN_PROVIDER.block());
        BlockEntity be = helper.getBlockEntity(PROVIDER);
        helper.assertTrue(be instanceof ImportUpgradeHost, "the pattern provider host mixin did not apply");
        var upgrades = ((ImportUpgradeHost) be).nepImportUpgrades();
        helper.assertTrue(
                upgrades.addItems(new ItemStack(NepItems.IMPORT_CARD.get())).isEmpty(),
                "the provider refused the card");

        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = be.saveWithoutMetadata(registries);
        int renamed = renameCardIds(saved);
        helper.assertTrue(renamed > 0, "the saved provider never named the card's id");

        upgrades.clear();
        be.loadWithComponents(saved, registries);

        helper.assertTrue(
                upgrades.isInstalled(NepItems.IMPORT_CARD.get()),
                "a provider saved with the standalone card came back without one");
        helper.succeed();
    }

    private static int renameCardIds(Tag tag) {
        int renamed = 0;
        if (tag instanceof CompoundTag compound) {
            for (String key : compound.getAllKeys()) {
                Tag child = compound.get(key);
                if (child instanceof StringTag string
                        && string.getAsString()
                                .equals(NepItems.IMPORT_CARD.getId().toString())) {
                    compound.putString(key, NepItems.STANDALONE_IMPORT_CARD_ID.toString());
                    renamed++;
                } else {
                    renamed += renameCardIds(child);
                }
            }
        } else if (tag instanceof ListTag list) {
            for (Tag child : list) {
                renamed += renameCardIds(child);
            }
        }
        return renamed;
    }
}
