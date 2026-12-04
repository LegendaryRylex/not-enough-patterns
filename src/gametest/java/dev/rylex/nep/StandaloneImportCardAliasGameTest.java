package dev.rylex.nep;

import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import dev.rylex.nep.provider.ImportUpgradeHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

public final class StandaloneImportCardAliasGameTest {

    private static final BlockPos PROVIDER = new BlockPos(2, 1, 2);

    private StandaloneImportCardAliasGameTest() {}

    public static void register(NepGameTests.Batch batch) {
        batch.add("the_standalone_card_id_resolves_to_neps_card", StandaloneImportCardAliasGameTest::theIdResolves)
                .add("a_loose_standalone_card_loads_as_neps_card", StandaloneImportCardAliasGameTest::aLooseCardLoads)
                .add(
                        "a_provider_saved_by_the_standalone_mod_loads_its_card",
                        StandaloneImportCardAliasGameTest::aProviderLoadsItsCard);
    }

    private static void theIdResolves(GameTestHelper helper) {
        helper.assertTrue(
                BuiltInRegistries.ITEM.getValue(NepItems.STANDALONE_IMPORT_CARD_ID) == NepItems.IMPORT_CARD.get(),
                "ae2importcard:import_card does not resolve to nep's card, so a world that swaps the standalone"
                        + " mod for nep loses every card");
        helper.succeed();
    }

    private static void aLooseCardLoads(GameTestHelper helper) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", NepItems.STANDALONE_IMPORT_CARD_ID.toString());
        tag.putInt("count", 3);
        ItemStack loaded = ItemStack.OPTIONAL_CODEC
                .parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), tag)
                .result()
                .orElse(ItemStack.EMPTY);
        helper.assertTrue(
                loaded.is(NepItems.IMPORT_CARD.get()) && loaded.getCount() == 3,
                "a saved standalone card loaded as " + loaded + ", not three of nep's card");
        helper.succeed();
    }

    private static void aProviderLoadsItsCard(GameTestHelper helper) {
        helper.setBlock(PROVIDER, AEBlocks.PATTERN_PROVIDER.block());
        PatternProviderBlockEntity be = helper.getBlockEntity(PROVIDER, PatternProviderBlockEntity.class);
        helper.assertTrue(be instanceof ImportUpgradeHost, "the pattern provider host mixin did not apply");
        var upgrades = ((ImportUpgradeHost) be).nepImportUpgrades();
        helper.assertTrue(
                upgrades.addItems(new ItemStack(NepItems.IMPORT_CARD.get())).isEmpty(),
                "the provider refused the card");

        var registries = helper.getLevel().registryAccess();
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        be.saveWithoutMetadata(output);
        CompoundTag saved = output.buildResult();
        int renamed = renameCardIds(saved);
        helper.assertTrue(renamed > 0, "the saved provider never named the card's id");

        upgrades.clear();
        be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));

        helper.assertTrue(
                upgrades.isInstalled(NepItems.IMPORT_CARD.get()),
                "a provider saved with the standalone card came back without one");
        helper.succeed();
    }

    private static int renameCardIds(Tag tag) {
        int renamed = 0;
        if (tag instanceof CompoundTag compound) {
            for (String key : compound.keySet()) {
                Tag child = compound.get(key);
                if (child instanceof StringTag string
                        && string.value().equals(NepItems.IMPORT_CARD.getId().toString())) {
                    compound.putString(key, NepItems.STANDALONE_IMPORT_CARD_ID.toString());
                    renamed++;
                } else if (child != null) {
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
