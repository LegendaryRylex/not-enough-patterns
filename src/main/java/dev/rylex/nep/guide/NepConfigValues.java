package dev.rylex.nep.guide;

import dev.rylex.nep.NepConfig;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;
import org.jetbrains.annotations.Nullable;

public final class NepConfigValues {

    private static final Map<String, LongSupplier> VALUES = values();

    private NepConfigValues() {}

    public static Set<String> names() {
        return VALUES.keySet();
    }

    @Nullable
    public static String format(String name) {
        LongSupplier value = VALUES.get(name);
        return value == null ? null : String.format(Locale.ROOT, "%,d", value.getAsLong());
    }

    private static Map<String, LongSupplier> values() {
        Map<String, LongSupplier> values = new LinkedHashMap<>();
        values.put("importCardGrace", NepConfig::importCardGrace);
        values.put("machineHubChannels", NepConfig::machineHubChannels);
        values.put("machineHubChannelsPerLink", NepConfig::machineHubChannelsPerLink);
        values.put("patternDecoderChannels", NepConfig::patternDecoderChannels);
        values.put("patternDecoderIdleMeDrain", NepConfig::patternDecoderIdleMeDrain);
        values.put("atomicEmpoweringMatrixChannels", NepConfig::actuallyAdditionsMatrixChannels);
        values.put("infusionExperiencePerBottle", NepConfig::apothicInfusionExperiencePerBottle);
        values.put("infusionMillibucketsPerExperience", NepConfig::apothicInfusionMillibucketsPerExperience);
        values.put("miniaturizationControllerChannels", NepConfig::compactCraftingControllerChannels);
        values.put("miniaturizationMatrixChannels", NepConfig::compactCraftingMatrixChannels);
        values.put("sequencedAssemblyChannels", NepConfig::createSequencedAssemblyChannels);
        values.put("sequencedAssemblyLinkRange", NepConfig::createSequencedAssemblyLinkRange);
        values.put("sequencedAssemblyTankCapacity", NepConfig::createSequencedAssemblyTankCapacity);
        values.put("sequencedAssemblyMatrixChannels", NepConfig::createSequencedAssemblyMatrixChannels);
        values.put("sequencedAssemblyMatrixMeDrain", NepConfig::createSequencedAssemblyMatrixMeDrain);
        values.put("sequencedAssemblyMatrixIdleMeDrain", NepConfig::createSequencedAssemblyMatrixIdleMeDrain);
        values.put("sequencedAssemblyMatrixMinimumSpeed", NepConfig::createSequencedAssemblyMatrixMinimumSpeed);
        values.put("sequencedAssemblyMatrixTankCapacity", NepConfig::createSequencedAssemblyMatrixTankCapacity);
        values.put("sequencedAssemblyMatrixChargeRate", NepConfig::createSequencedAssemblyMatrixChargeRate);
        values.put("fusionMatrixChannels", NepConfig::draconicFusionMatrixChannels);
        values.put("focusedSpiritMatrixChannels", NepConfig::malumFocusedSpiritMatrixChannels);
        values.put("matrixImpetusDurability", NepConfig::malumFocusedSpiritMatrixImpetusDurability);
        values.put("arcaneLecternScribesRange", NepConfig::arsArcaneLecternScribesRange);
        values.put("arcaneEnchantingMatrixChannels", NepConfig::arsMatrixChannels);
        values.put("boundSpiritMatrixChannels", NepConfig::occultismMatrixChannels);
        values.put("boundSpiritMatrixSpiritFireTicks", NepConfig::occultismMatrixSpiritFireTicks);
        values.put("spiritProviderQueueLimit", NepConfig::occultismSpiritProviderQueue);
        values.put("ritualControllerChannels", NepConfig::occultismRitualControllerChannels);
        values.put("ritualControllerBowlRange", NepConfig::occultismRitualControllerBowlRange);
        values.put("ritualControllerTierSpeed", NepConfig::occultismRitualControllerTierSpeed);
        values.put("arcaneEnchantingMatrixSourceJarRange", NepConfig::arsMatrixSourceJarRange);
        values.put("arcaneEnchantingMatrixApparatusCraftTicks", NepConfig::arsMatrixApparatusCraftTicks);
        values.put("arcaneEnchantingMatrixImbuementCraftTicks", NepConfig::arsMatrixImbuementCraftTicks);
        values.put("arcaneEnchantingMatrixMinimumCraftTicks", NepConfig::arsMatrixAccelerateMinimumCraftTicks);
        values.put("arcaneEnchantingMatrixMaxAccelerate", NepConfig::arsMatrixMaxAccelerate);
        values.put("arcaneEnchantingMatrixMaxDampen", NepConfig::arsMatrixMaxDampen);
        values.put("arcaneEnchantingMatrixSourceDiscount", NepConfig::arsMatrixDampenSourceDiscountPercent);
        values.put("infusedAwakeningMatrixChannels", NepConfig::mysticalInfusedAwakeningMatrixChannels);
        values.put("infusedAwakeningMatrixTankCapacity", NepConfig::mysticalInfusedAwakeningMatrixTankCapacity);
        values.put("particleCollisionMatrixChannels", NepConfig::oritechMatrixChannels);
        values.put("particleCollisionControllerChannels", NepConfig::oritechControllerChannels);
        values.put("particleCollisionControllerLinkRange", NepConfig::oritechControllerLinkRange);
        values.put("pneumaticcraftControllerChannels", NepConfig::pneumaticcraftControllerChannels);
        values.put("pneumaticcraftControllerLinkRange", NepConfig::pneumaticcraftControllerLinkRange);
        values.put("pneumaticcraftMatrixChannels", NepConfig::pneumaticcraftMatrixChannels);
        values.put("pneumaticcraftMatrixCraftTicks", NepConfig::pneumaticcraftMatrixCraftTicks);
        values.put("pneumaticcraftMatrixChamberAir", NepConfig::pneumaticcraftMatrixChamberAir);
        values.put("pneumaticcraftMatrixPcbAir", NepConfig::pneumaticcraftMatrixPcbAir);
        values.put("pneumaticcraftMatrixEtchingSlots", NepConfig::pneumaticcraftMatrixEtchingSlots);
        values.put("pneumaticcraftMatrixUvExposure", NepConfig::pneumaticcraftMatrixUvExposure);
        values.put("pneumaticcraftMatrixTankCapacity", NepConfig::pneumaticcraftMatrixTankCapacity);
        return Collections.unmodifiableMap(values);
    }
}
