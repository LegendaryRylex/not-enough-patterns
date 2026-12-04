package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import dev.rylex.nep.Nep;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.machine.BufferedMatrixBlockEntity;
import dev.rylex.nep.machine.DemandTally;
import dev.rylex.nep.machine.ManualCraftHost;
import dev.rylex.nep.machine.ManualCraftOutcome;
import dev.rylex.nep.machine.ManualCraftResult;
import dev.rylex.nep.machine.ManualRequirement;
import dev.rylex.nep.machine.ManualStaging;
import dev.rylex.nep.machine.MatrixFluidBuffer;
import dev.rylex.nep.machine.MatrixGridNode;
import dev.rylex.nep.machine.MatrixStatus;
import dev.rylex.nep.pattern.encoding.IngredientMatching;
import dev.rylex.nep.util.EnumNames;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.desht.pneumaticcraft.api.PNCCapabilities;
import me.desht.pneumaticcraft.api.PneumaticRegistry;
import me.desht.pneumaticcraft.api.crafting.TemperatureRange;
import me.desht.pneumaticcraft.api.crafting.recipe.FluidMixerRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.PressureChamberRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.ThermoPlantRecipe;
import me.desht.pneumaticcraft.api.heat.IHeatExchangerLogic;
import me.desht.pneumaticcraft.api.tileentity.IAirHandlerMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class PressureMatrixBlockEntity extends BufferedMatrixBlockEntity implements ManualCraftHost {

    static final int INPUT_SLOTS = 18;
    static final int OUTPUT_SLOTS = 9;
    static final int INPUT_TANKS = 2;
    static final int OUTPUT_TANKS = 2;

    private static final int RESTOCK_INTERVAL = 10;
    private static final int RUNNING_GRACE_TICKS = 10;
    private static final int REFUSAL_MEMORY_TICKS = 200;
    private static final int PROGRESS_STEPS = 64;
    private static final int MAX_BATCH = 64;
    private static final int ETCH_STEPS = 100;
    private static final int ETCH_BASE_INTERVAL = 30;
    private static final int ETCH_MIN_TEMPERATURE = 323;
    private static final int ETCH_TEMPERATURE_SPAN = 480;
    private static final double THERMO_WORK = 6000.0;
    private static final double THERMO_MAX_BOOST = 2.5;
    private static final double THERMO_HEAT_FACTOR = 0.75;
    private static final double ETCH_THERMAL_RESISTANCE = 10.0;
    private static final double ETCH_THERMAL_CAPACITY = 5.0;

    private static final String INPUT_KEY = "Input";
    private static final String OUTPUT_KEY = "Output";
    private static final String INPUT_TANKS_KEY = "InputTanks";
    private static final String OUTPUT_TANKS_KEY = "OutputTanks";
    private static final String JOBS_KEY = "Jobs";
    private static final String RETURNS_KEY = "Returns";
    private static final String RETURN_TO_KEY = "ReturnTo";
    private static final String TEMPLATES_KEY = "Templates";
    private static final String ACTIVE_KEY = "Active";
    private static final String ACTIVE_BATCH_KEY = "ActiveBatch";
    private static final String PROGRESS_KEY = "Progress";
    private static final String ACTIVE_UNITS_KEY = "ActiveUnits";
    private static final String THERMO_HEAT_KEY = "ThermoHeat";
    private static final String RANGE_MIN_KEY = "RangeMin";
    private static final String RANGE_MAX_KEY = "RangeMax";
    private static final String HEAT_KEY = "Heat";
    private static final String TEMPERATURE_KEY = "Temperature";
    private static final String BAY_KEY = "Bay";
    private static final String SLOT_TEMPLATE_KEY = "Template";
    private static final String SLOT_ITEMS_KEY = "Items";
    private static final String SLOT_FLUIDS_KEY = "Fluids";
    private static final String SLOT_PROGRESS_KEY = "Progress";
    private static final String SLOT_TOTAL_KEY = "Total";
    private static final String SLOT_HEATED_KEY = "Heated";
    private static final String SLOT_DONE_KEY = "Done";
    private static final String PRESSURE_NEEDED_KEY = "PressureNeeded";
    private static final String AIR_KEY = "Air";
    private static final String AIR_PAID_KEY = "AirPaid";
    private static final String PRESSURE_KEY = "Pressure";
    private static final String CLAIMED_ITEMS_KEY = "ClaimedItems";
    private static final String CLAIMED_FLUIDS_KEY = "ClaimedFluids";
    private static final String MISSING_KEY = "Missing";
    private static final String BLOCKED_KEY = "Blocked";
    private static final String POWER_FAULT_KEY = "PowerFault";
    private static final String STALL_KEY = "Stall";
    private static final String REFUSAL_KEY = "Refusal";
    private static final String REFUSAL_TICKS_KEY = "RefusalTicks";
    private static final String NODE_KEY = "Node";
    private static final String KEY_TAG = "Key";
    private static final String DIR_TAG = "Dir";

    enum Stall {
        NONE,
        OUTPUT_FULL,
        NO_AIR,
        LOW_PRESSURE,
        NO_RECIPE,
        TOO_HOT,
        TOO_COLD
    }

    enum Refusal {
        NONE,
        UNKNOWN_RECIPE,
        MIXED_RECIPES,
        TOO_MANY_INPUTS,
        BUFFER_FULL
    }

    /** Every amount is for one craft; {@code batch} crafts were pushed. */
    record MatrixPlan(ResourceLocation recipe, long batch, List<GenericStack> inputs, List<GenericStack> outputs) {

        @Nullable
        static MatrixPlan of(@Nullable PneumaticRecipeResolver.Plan<?> plan) {
            if (plan == null) {
                return null;
            }
            List<GenericStack> outputs = new ArrayList<>(plan.outputs().size());
            for (GenericStack output : plan.outputs()) {
                if (output.amount() % plan.batch() != 0) {
                    return null;
                }
                outputs.add(new GenericStack(output.what(), output.amount() / plan.batch()));
            }
            return new MatrixPlan(plan.holder().id(), plan.batch(), plan.inputs(), List.copyOf(outputs));
        }
    }

    /**
     * {@code pressure} is in bar and may be negative for a vacuum; {@code air} is mL for one craft; {@code ticks} is
     * one craft's duration, 0 for the configured craft ticks.
     */
    record Requirement(
            float pressure, int air, int ticks, @Nullable ThermoPlantRecipe thermo) {

        Requirement(float pressure, int air) {
            this(pressure, air, 0, null);
        }
    }

    private static final class EtchSlot {
        final MatrixTemplate template;
        final List<ItemStack> items = new ArrayList<>();
        final List<FluidStack> fluids = new ArrayList<>();
        final int total;
        final boolean heated;
        int progress;
        boolean done;

        EtchSlot(MatrixTemplate template, int total, boolean heated) {
            this.template = template;
            this.total = total;
            this.heated = heated;
        }
    }

    record Roll(int succeeded, List<ItemStack> leftovers) {}

    record ManualPlan(List<ManualRequirement> requirements, List<GenericStack> outputs) {}

    static final String ID = "pressure_matrix";

    /** A Fluid Mixer spends this much air per tick for every bar it runs at. */
    private static final float MIXER_AIR_PER_BAR_TICK = 2.5F;

    /** A UV Light Box only exposes a board while it holds at least this pressure, in bar. */
    private static final float UV_PRESSURE = 1.0F;

    private static final int ROLL_BOUND = 100;

    protected final MatrixFluidBuffer inputTanks;
    protected final MatrixFluidBuffer outputTanks;
    private final Map<AEKey, Long> jobs = new LinkedHashMap<>();
    private final Map<AEKey, MatrixTemplate> templates = new LinkedHashMap<>();
    private final Map<AEKey, Long> returns = new LinkedHashMap<>();
    private final Map<AEKey, Direction> returnTo = new HashMap<>();
    private final List<FluidStack> claimedFluids = new ArrayList<>();
    private final Map<Direction, BlockCapabilityCache<IAirHandlerMachine, Direction>> airSources =
            new EnumMap<>(Direction.class);
    private final Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> itemTargets =
            new EnumMap<>(Direction.class);
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> fluidTargets =
            new EnumMap<>(Direction.class);
    private final IItemHandler outputView = new OutputView();
    private final IFluidHandler fluidView = new FluidView();
    private final IHeatExchangerLogic heat;
    private final List<EtchSlot> bay = new ArrayList<>();

    @Nullable
    private MatrixTemplate active;

    @Nullable
    private ThermoPlantRecipe activeThermo;

    private boolean heatLoaded;
    private boolean bayRetry = true;
    private Stall bayStall = Stall.NONE;
    private boolean thermoHeat;
    private int rangeMin = -1;
    private int rangeMax = -1;
    private int temperature = 300;
    private int activeUnits;
    private long powerTick = Long.MIN_VALUE;
    private boolean powerOk;
    private double airAccum;
    private int activeBatch;
    private double progress;
    private float pressureNeeded;
    private int airNeeded;
    private int airPaid;
    private float pressure;
    private Stall stall = Stall.NONE;
    private Refusal refusal = Refusal.NONE;
    private int refusalTicks;

    public PressureMatrixBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(
                type,
                pos,
                state,
                INPUT_SLOTS,
                OUTPUT_SLOTS,
                NepPneumaticContent.PRESSURE_MATRIX_ITEM.get(),
                NepConfig.pneumaticcraftMatrixIdleMeDrain(),
                NepConfig.pneumaticcraftMatrixChannels(),
                ID);
        this.inputTanks = new MatrixFluidBuffer(INPUT_TANKS, NepConfig::pneumaticcraftMatrixTankCapacity, () -> {
            markScanNeeded();
            setChanged();
        });
        this.outputTanks = new MatrixFluidBuffer(OUTPUT_TANKS, NepConfig::pneumaticcraftMatrixTankCapacity, () -> {
            markScanNeeded();
            setChanged();
        });
        this.heat = PneumaticRegistry.getInstance().getHeatRegistry().makeHeatExchangerLogic();
        heat.setThermalResistance(ETCH_THERMAL_RESISTANCE);
        heat.setThermalCapacity(ETCH_THERMAL_CAPACITY);
    }

    IHeatExchangerLogic heatExchanger() {
        return heat;
    }

    void refreshHull() {
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            heat.initializeAsHull(level, getBlockPos(), IHeatExchangerLogic.ALL_BLOCKS, Direction.values());
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        refreshHull();
        if (!heatLoaded) {
            heat.initializeAmbientTemperature(level, getBlockPos());
            heat.setTemperature(heat.getAmbientTemperature());
        }
        temperature = heat.getTemperatureAsInt();
    }

    static int etchInterval(int kelvin) {
        return ETCH_BASE_INTERVAL - (Mth.clamp(kelvin - ETCH_MIN_TEMPERATURE, 0, ETCH_TEMPERATURE_SPAN) + 1) / 20;
    }

    private static boolean enabled() {
        return NepConfig.pneumaticcraftPressureMatrix();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PressureMatrixBlockEntity matrix) {
        matrix.tick(level);
    }

    @Nullable
    private MatrixPlan plan(Level level, IPatternDetails pattern) {
        MatrixPlan chamber = MatrixPlan.of(PneumaticRecipeResolver.pressureChamber(pattern, level));
        if (chamber != null) {
            return chamber;
        }
        MatrixPlan mixer = MatrixPlan.of(PneumaticRecipeResolver.fluidMixer(pattern, level));
        if (mixer != null) {
            return mixer;
        }
        if (NepConfig.pneumaticcraftMatrixThermoPlant()) {
            MatrixPlan thermo = MatrixPlan.of(PneumaticRecipeResolver.thermoPlant(pattern, level));
            if (thermo != null) {
                return thermo;
            }
        }
        return etchingPlan(pattern);
    }

    @Nullable
    private static MatrixPlan etchingPlan(IPatternDetails pattern) {
        PcbEtching.Plan plan = PcbEtching.plan(pattern);
        if (plan == null) {
            return null;
        }
        return new MatrixPlan(
                plan.board().id(),
                plan.batch(),
                List.of(new GenericStack(plan.boardKey(), 1), new GenericStack(plan.acid(), plan.acidPerBoard())),
                List.of(GenericStack.fromItemStack(plan.board().success())));
    }

    @Nullable
    private Requirement requirement(Level level, MatrixTemplate template) {
        if (PcbEtching.byId(template.recipe()) != null) {
            return new Requirement(UV_PRESSURE, NepConfig.pneumaticcraftMatrixPcbAir());
        }
        PressureChamberRecipe chamber = chamberRecipe(level, template.recipe());
        if (chamber != null) {
            float pressure = chamber.getPressure();
            return new Requirement(
                    pressure, Math.round(Math.abs(pressure) * NepConfig.pneumaticcraftMatrixChamberAir()));
        }
        for (RecipeHolder<FluidMixerRecipe> holder : PneumaticRecipeResolver.fluidMixers(level)) {
            if (holder.id().equals(template.recipe())) {
                FluidMixerRecipe mixer = holder.value();
                float pressure = mixer.getRequiredPressure();
                int ticks = Math.max(1, mixer.getProcessingTime());
                return new Requirement(
                        pressure,
                        Math.round(MIXER_AIR_PER_BAR_TICK * Math.max(0.0F, pressure) * mixer.getProcessingTime()),
                        NepConfig.pneumaticcraftMatrixMixerRecipeTime() ? ticks : 0,
                        null);
            }
        }
        ThermoPlantRecipe thermo = thermoRecipe(level, template.recipe());
        if (thermo != null) {
            return new Requirement(
                    thermo.getRequiredPressure(),
                    Math.round(thermo.airUsed() * thermo.getAirUseMultiplier()),
                    0,
                    thermo);
        }
        return null;
    }

    @Nullable
    private static ThermoPlantRecipe thermoRecipe(Level level, ResourceLocation id) {
        for (RecipeHolder<ThermoPlantRecipe> holder : PneumaticRecipeResolver.thermoPlants(level)) {
            if (holder.id().equals(id)) {
                return holder.value();
            }
        }
        return null;
    }

    @Nullable
    private ManualPlan manualPlan(Level level, ResourceLocation recipe) {
        PressureChamberRecipe chamber = chamberRecipe(level, recipe);
        List<ManualRequirement> requirements = chamber == null ? null : manualRequirements(chamber);
        if (requirements == null || chamber.getOutputs().isEmpty()) {
            return null;
        }
        List<GenericStack> outputs = new ArrayList<>();
        for (ItemStack result : chamber.getOutputs()) {
            GenericStack output = IngredientMatching.resultOf(result);
            if (output == null) {
                return null;
            }
            outputs.add(output);
        }
        return new ManualPlan(requirements, List.copyOf(outputs));
    }

    @Nullable
    static List<ManualRequirement> manualRequirements(PressureChamberRecipe recipe) {
        if (recipe.getInputs().isEmpty()) {
            return null;
        }
        List<ManualRequirement> requirements = new ArrayList<>();
        for (SizedIngredient input : recipe.getInputs()) {
            requirements.add(new ManualRequirement(input.ingredient(), input.count(), true));
        }
        return List.copyOf(requirements);
    }

    @Nullable
    private static PressureChamberRecipe chamberRecipe(Level level, ResourceLocation id) {
        for (RecipeHolder<PressureChamberRecipe> holder : PneumaticRecipeResolver.pressureChambers(level)) {
            if (holder.id().equals(id)) {
                return holder.value();
            }
        }
        return null;
    }

    private Roll roll(Level level, MatrixTemplate template, int batch) {
        PcbEtching.Board board = PcbEtching.byId(template.recipe());
        if (board == null) {
            return new Roll(batch, List.of());
        }
        int exposure = NepConfig.pneumaticcraftMatrixUvExposure();
        int whole = 0;
        for (int i = 0; i < batch; i++) {
            if (level.random.nextInt(ROLL_BOUND) <= exposure) {
                whole++;
            }
        }
        int failed = batch - whole;
        if (failed <= 0 || board.failed().isEmpty()) {
            return new Roll(whole, List.of());
        }
        return new Roll(
                whole, List.of(board.failed().copyWithCount(board.failed().getCount() * failed)));
    }

    private void tick(Level level) {
        if (runningGrace > 0) {
            runningGrace--;
        }
        if (refusalTicks > 0 && --refusalTicks == 0) {
            refusal = Refusal.NONE;
        }
        flushReturns(level);
        heat.tick();
        int kelvin = heat.getTemperatureAsInt();
        if (kelvin != temperature) {
            temperature = kelvin;
            setChanged();
        }
        if (!enabled()) {
            setPowerFault(false);
            refreshComparator(level);
            refreshVisualState(level);
            syncIfChanged(level);
            return;
        }
        power.create(level, getBlockPos());

        long beat = level.getGameTime() + getBlockPos().hashCode();
        if (Math.floorMod(beat, RESTOCK_INTERVAL) == 0) {
            if (jobs.isEmpty()) {
                setMissingInputs(List.of());
            } else {
                autoRequest(level);
            }
        }
        bayStall = Stall.NONE;
        if (power.isPowered()) {
            power.clearStarved();
            claimBoard(level);
            if (active == null) {
                if (scanNeeded && !beginCraft(level)) {
                    scanNeeded = false;
                }
            } else if (outputBlocked) {
                if (scanNeeded || Math.floorMod(beat, RESTOCK_INTERVAL) == 0) {
                    scanNeeded = false;
                    finishCraft(level);
                }
            } else if (advanceActive(level)) {
                runningGrace = RUNNING_GRACE_TICKS;
                if (progress >= activeUnits && airPaid >= airNeeded) {
                    finishCraft(level);
                }
            }
            if (!bay.isEmpty()) {
                advanceBay(level, beat);
            }
        }
        if (active == null) {
            if (bayStall != Stall.NONE) {
                setStall(bayStall);
            } else if (stall == Stall.NO_AIR || stall == Stall.LOW_PRESSURE) {
                setStall(Stall.NONE);
            }
        }
        if (jobs.isEmpty() && active == null) {
            setStall(Stall.NONE);
        }
        setPowerFault(!power.hasUsablePower());
        refreshComparator(level);
        refreshVisualState(level);
        syncIfChanged(level);
    }

    private static int craftTicks() {
        return Math.max(1, NepConfig.pneumaticcraftMatrixCraftTicks());
    }

    private boolean drawPower(Level level) {
        long now = level.getGameTime();
        if (powerTick == now) {
            return powerOk;
        }
        powerTick = now;
        double extra = NepConfig.pneumaticcraftMatrixMeDrain() - NepConfig.pneumaticcraftMatrixIdleMeDrain();
        powerOk = extra <= 0 || power.extractPower(extra) >= extra - 1.0E-4;
        return powerOk;
    }

    private boolean advanceActive(Level level) {
        if (!thermoHeat) {
            if (!payAir(level, airDueBy((long) progress + 1) - airPaid) || !drawPower(level)) {
                return false;
            }
            progress = Math.min(activeUnits, progress + 1);
            return true;
        }
        ThermoPlantRecipe recipe = activeThermo;
        if (recipe == null && active != null) {
            recipe = thermoRecipe(level, active.recipe());
            activeThermo = recipe;
        }
        if (recipe == null) {
            setStall(Stall.NO_RECIPE);
            return false;
        }
        double kelvin = heat.getTemperature();
        TemperatureRange range = recipe.getOperatingTemperature();
        if (!range.inRange(kelvin)) {
            setStall(range.hasMin() && kelvin < range.getMin() ? Stall.TOO_COLD : Stall.TOO_HOT);
            return false;
        }
        int min = range.hasMin() ? range.getMin() : 0;
        double boost = min > 0 ? Math.min(THERMO_MAX_BOOST, kelvin / min) : 1.0;
        double step = boost * recipe.getRecipeSpeed() * 100.0;
        double share = step / THERMO_WORK;
        double air = recipe.airUsed()
                * share
                * boost
                * recipe.getAirUseMultiplier()
                * NepConfig.pneumaticcraftMatrixAirCostPercent()
                / 100.0;
        double wanted = airAccum + air;
        int due = (int) wanted;
        if (!payAir(level, due)) {
            return false;
        }
        airAccum = wanted - due;
        if (!drawPower(level)) {
            return false;
        }
        heat.addHeat(-recipe.heatUsed(heat.getAmbientTemperature()) * boost * THERMO_HEAT_FACTOR * share);
        progress = Math.min(activeUnits, progress + step);
        return true;
    }

    private boolean payAir(Level level, int due) {
        if (due <= 0 && pressureNeeded == 0.0F) {
            pressure = 0.0F;
            setStall(Stall.NONE);
            return true;
        }
        IAirHandlerMachine source = bestAirSource(level, pressureNeeded < 0.0F);
        if (source == null) {
            pressure = 0.0F;
            setStall(Stall.NO_AIR);
            return false;
        }
        pressure = source.getPressure();
        boolean vacuum = pressureNeeded < 0.0F;
        if (vacuum ? pressure > pressureNeeded : pressure < pressureNeeded) {
            setStall(Stall.LOW_PRESSURE);
            return false;
        }
        if (due > 0) {
            if (!vacuum && source.getAir() < due) {
                setStall(Stall.LOW_PRESSURE);
                return false;
            }
            source.addAir(vacuum ? due : -due);
            airPaid += due;
        }
        setStall(Stall.NONE);
        return true;
    }

    private int airDueBy(long done) {
        return (int) Math.min(airNeeded, (long) airNeeded * done / Math.max(1, activeUnits));
    }

    @Nullable
    private IAirHandlerMachine bestAirSource(Level level, boolean vacuum) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        IAirHandlerMachine best = null;
        for (Direction direction : Direction.values()) {
            IAirHandlerMachine handler = airSources
                    .computeIfAbsent(
                            direction,
                            dir -> BlockCapabilityCache.create(
                                    PNCCapabilities.AIR_HANDLER_MACHINE,
                                    serverLevel,
                                    getBlockPos().relative(dir),
                                    dir.getOpposite()))
                    .getCapability();
            if (handler == null) {
                continue;
            }
            if (best == null
                    || (vacuum
                            ? handler.getPressure() < best.getPressure()
                            : handler.getPressure() > best.getPressure())) {
                best = handler;
            }
        }
        return best;
    }

    private boolean beginCraft(Level level) {
        boolean blocked = false;
        for (Map.Entry<AEKey, Long> job : jobs.entrySet()) {
            MatrixTemplate template = templates.get(job.getKey());
            if (template == null || isEtching(template)) {
                continue;
            }
            int batch = (int) Math.min(Math.min(job.getValue(), MAX_BATCH), affordable(template));
            if (batch <= 0) {
                continue;
            }
            while (batch > 0 && !outputsFit(template, batch)) {
                batch /= 2;
            }
            if (batch <= 0) {
                blocked = true;
                continue;
            }
            Requirement need = requirement(level, template);
            if (need == null) {
                setStall(Stall.NO_RECIPE);
                continue;
            }
            claim(template, batch);
            active = template;
            activeBatch = batch;
            activeResult = firstItemOutput(template);
            progress = 0;
            airPaid = 0;
            airAccum = 0;
            pressureNeeded = need.pressure();
            configureTiming(need, batch);
            outputBlocked = false;
            setStall(Stall.NONE);
            setChanged();
            return true;
        }
        if (blocked) {
            setStall(Stall.OUTPUT_FULL);
        }
        return false;
    }

    private void configureTiming(Requirement need, int batch) {
        ThermoPlantRecipe thermo = need.thermo();
        thermoHeat = thermo != null && NepConfig.pneumaticcraftMatrixThermoPlantUsesHeat();
        if (thermoHeat) {
            TemperatureRange range = thermo.getOperatingTemperature();
            activeThermo = thermo;
            activeUnits = (int) (THERMO_WORK * batch);
            airNeeded = 0;
            rangeMin = range.hasMin() ? range.getMin() : -1;
            rangeMax = range.hasMax() ? range.getMax() : -1;
        } else {
            activeThermo = null;
            activeUnits = need.ticks() > 0 ? need.ticks() * batch : craftTicks();
            airNeeded = scaledAir(need.air(), batch);
            rangeMin = -1;
            rangeMax = -1;
        }
    }

    private static boolean isEtching(MatrixTemplate template) {
        return PcbEtching.byId(template.recipe()) != null;
    }

    private static int scaledAir(int perCraft, int batch) {
        long total = (long) perCraft * batch * NepConfig.pneumaticcraftMatrixAirCostPercent() / 100L;
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    private static ItemStack firstItemOutput(MatrixTemplate template) {
        for (GenericStack output : template.outputs()) {
            if (output.what() instanceof AEItemKey item) {
                return item.toStack((int) Math.min(Integer.MAX_VALUE, output.amount()));
            }
        }
        return ItemStack.EMPTY;
    }

    private long affordable(MatrixTemplate template) {
        long sets = Long.MAX_VALUE;
        for (Map.Entry<AEItemKey, Long> entry : template.items().entrySet()) {
            sets = Math.min(sets, looseItems(entry.getKey()) / entry.getValue());
        }
        for (Map.Entry<AEFluidKey, Long> entry : template.fluids().entrySet()) {
            sets = Math.min(sets, looseFluid(entry.getKey()) / entry.getValue());
        }
        return sets == Long.MAX_VALUE ? 0 : sets;
    }

    private long looseItems(AEItemKey key) {
        long total = 0;
        for (int slot = 0; slot < inputBuffer.getSlots(); slot++) {
            ItemStack stack = inputBuffer.getStackInSlot(slot);
            if (!stack.isEmpty() && key.matches(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private long looseFluid(AEFluidKey key) {
        long total = 0;
        for (int tank = 0; tank < inputTanks.getTanks(); tank++) {
            FluidStack held = inputTanks.getFluidInTank(tank);
            if (!held.isEmpty() && key.matches(held)) {
                total += held.getAmount();
            }
        }
        return total;
    }

    private boolean outputsFit(MatrixTemplate template, int batch) {
        List<FluidStack> fluids = new ArrayList<>();
        ItemStackHandler probe = new ItemStackHandler(outputBuffer.getSlots());
        for (int slot = 0; slot < outputBuffer.getSlots(); slot++) {
            probe.setStackInSlot(slot, outputBuffer.getStackInSlot(slot).copy());
        }
        for (GenericStack output : template.outputs()) {
            long amount = output.amount() * batch;
            if (output.what() instanceof AEItemKey item) {
                while (amount > 0) {
                    int chunk = (int) Math.min(amount, item.getMaxStackSize());
                    if (!ItemHandlerHelper.insertItem(probe, item.toStack(chunk), false)
                            .isEmpty()) {
                        return false;
                    }
                    amount -= chunk;
                }
            } else if (output.what() instanceof AEFluidKey fluid) {
                if (amount > Integer.MAX_VALUE) {
                    return false;
                }
                fluids.add(fluid.toStack((int) amount));
            }
        }
        return fluids.isEmpty() || outputTanks.canFillAll(fluids);
    }

    private void claim(MatrixTemplate template, int batch) {
        claimedItems.clear();
        claimedFluids.clear();
        claimInto(template, batch, claimedItems, claimedFluids);
    }

    private void claimInto(MatrixTemplate template, int batch, List<ItemStack> items, List<FluidStack> fluids) {
        for (Map.Entry<AEItemKey, Long> entry : template.items().entrySet()) {
            long wanted = entry.getValue() * batch;
            for (int slot = 0; slot < inputBuffer.getSlots() && wanted > 0; slot++) {
                ItemStack stack = inputBuffer.getStackInSlot(slot);
                if (!stack.isEmpty() && entry.getKey().matches(stack)) {
                    int amount = (int) Math.min(wanted, stack.getCount());
                    items.add(inputBuffer.extractItem(slot, amount, false));
                    wanted -= amount;
                }
            }
        }
        for (Map.Entry<AEFluidKey, Long> entry : template.fluids().entrySet()) {
            long wanted = entry.getValue() * batch;
            for (int tank = 0; tank < inputTanks.getTanks() && wanted > 0; tank++) {
                FluidStack held = inputTanks.getFluidInTank(tank);
                if (!held.isEmpty() && entry.getKey().matches(held)) {
                    int amount = (int) Math.min(wanted, held.getAmount());
                    fluids.add(held.copyWithAmount(amount));
                    inputTanks.takeFrom(tank, amount);
                    wanted -= amount;
                }
            }
        }
    }

    private void finishCraft(Level level) {
        MatrixTemplate template = active;
        if (template == null) {
            return;
        }
        if (!outputsFit(template, activeBatch)) {
            outputBlocked = true;
            setStall(Stall.OUTPUT_FULL);
            setChanged();
            return;
        }
        Roll roll = roll(level, template, activeBatch);
        int made = Math.max(0, Math.min(activeBatch, roll.succeeded()));
        emitOutputs(template, made);
        for (ItemStack leftover : roll.leftovers()) {
            sendToNetwork(level, leftover);
        }
        settle(template, made);
        claimedItems.clear();
        claimedFluids.clear();
        active = null;
        activeBatch = 0;
        activeResult = ItemStack.EMPTY;
        resetActive();
        markScanNeeded();
        setChanged();
    }

    private void emitOutputs(MatrixTemplate template, int made) {
        for (GenericStack output : template.outputs()) {
            long amount = output.amount() * made;
            if (amount <= 0) {
                continue;
            }
            if (output.what() instanceof AEItemKey item) {
                while (amount > 0) {
                    int chunk = (int) Math.min(amount, item.getMaxStackSize());
                    ItemHandlerHelper.insertItem(outputBuffer, item.toStack(chunk), false);
                    amount -= chunk;
                }
            } else if (output.what() instanceof AEFluidKey fluid) {
                outputTanks.fill(fluid.toStack((int) amount), IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    private void resetActive() {
        progress = 0;
        airPaid = 0;
        airAccum = 0;
        airNeeded = 0;
        activeUnits = 0;
        pressureNeeded = 0.0F;
        outputBlocked = false;
        activeThermo = null;
        thermoHeat = false;
        rangeMin = -1;
        rangeMax = -1;
    }

    private int bayCount(AEKey key) {
        int count = 0;
        for (EtchSlot slot : bay) {
            if (slot.template.key().equals(key)) {
                count++;
            }
        }
        return count;
    }

    private long claimedCrafts(MatrixTemplate template) {
        return (active != null && active.key().equals(template.key()) ? activeBatch : 0) + bayCount(template.key());
    }

    private void claimBoard(Level level) {
        if (!scanNeeded && !bayRetry) {
            return;
        }
        bayRetry = false;
        if (bay.size() >= NepConfig.pneumaticcraftMatrixEtchingSlots()) {
            return;
        }
        for (Map.Entry<AEKey, Long> job : jobs.entrySet()) {
            MatrixTemplate template = templates.get(job.getKey());
            if (template == null
                    || !isEtching(template)
                    || job.getValue() - claimedCrafts(template) <= 0
                    || affordable(template) < 1) {
                continue;
            }
            if (!payExposure(level)) {
                bayRetry = true;
                return;
            }
            boolean heated = NepConfig.pneumaticcraftMatrixEtchingUsesHeat();
            EtchSlot slot = new EtchSlot(template, heated ? ETCH_STEPS : craftTicks(), heated);
            claimInto(template, 1, slot.items, slot.fluids);
            bay.add(slot);
            bayRetry = true;
            setChanged();
            return;
        }
    }

    private boolean payExposure(Level level) {
        IAirHandlerMachine source = bestAirSource(level, false);
        if (source == null) {
            bayStall = Stall.NO_AIR;
            return false;
        }
        int cost = scaledAir(NepConfig.pneumaticcraftMatrixPcbAir(), 1);
        if (source.getPressure() < UV_PRESSURE || source.getAir() < cost) {
            bayStall = Stall.LOW_PRESSURE;
            return false;
        }
        source.addAir(-cost);
        return true;
    }

    private void advanceBay(Level level, long beat) {
        int interval = etchInterval(temperature);
        boolean stepTick = Math.floorMod(level.getGameTime(), interval) == 0;
        boolean retry = Math.floorMod(beat, RESTOCK_INTERVAL) == 0;
        boolean moved = false;
        boolean stepped = false;
        for (int i = 0; i < bay.size(); ) {
            EtchSlot slot = bay.get(i);
            if (!slot.done && slot.progress < slot.total && (!slot.heated || stepTick) && drawPower(level)) {
                slot.progress++;
                moved = true;
                stepped |= slot.heated;
            }
            boolean gone = false;
            if (slot.done) {
                gone = retry && deliverBoard(level, slot);
            } else if (slot.progress >= slot.total) {
                gone = finishBoard(level, slot);
            }
            if (gone) {
                bay.remove(i);
            } else {
                i++;
            }
        }
        if (stepped && interval < ETCH_BASE_INTERVAL) {
            heat.addHeat(-(ETCH_BASE_INTERVAL - interval));
        }
        if (moved) {
            runningGrace = Math.max(RUNNING_GRACE_TICKS, stepped ? interval + 1 : 0);
            setChanged();
        }
    }

    private boolean finishBoard(Level level, EtchSlot slot) {
        Roll roll = roll(level, slot.template, 1);
        if (roll.succeeded() <= 0) {
            for (ItemStack leftover : roll.leftovers()) {
                sendToNetwork(level, leftover);
            }
            settle(slot.template, 0);
            markScanNeeded();
            setChanged();
            return true;
        }
        slot.done = true;
        return deliverBoard(level, slot);
    }

    private boolean deliverBoard(Level level, EtchSlot slot) {
        if (!outputsFit(slot.template, 1)) {
            return false;
        }
        emitOutputs(slot.template, 1);
        settle(slot.template, 1);
        markScanNeeded();
        setChanged();
        return true;
    }

    private void sendToNetwork(Level level, ItemStack stack) {
        AEItemKey key = AEItemKey.of(stack);
        if (key == null) {
            return;
        }
        long left = stack.getCount() - power.dumpToNetwork(key, stack.getCount());
        if (left <= 0) {
            return;
        }
        ItemStack rest = ItemHandlerHelper.insertItem(outputBuffer, stack.copyWithCount((int) left), false);
        if (!rest.isEmpty()) {
            BlockPos pos = getBlockPos();
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), rest);
        }
    }

    private void settle(MatrixTemplate template, long crafts) {
        AEKey key = template.key();
        long settled = Math.min(crafts, jobs.getOrDefault(key, 0L));
        if (settled <= 0) {
            return;
        }
        boolean manual = key instanceof AEItemKey item && isManualJob(item);
        decrementKey(jobs, key, settled);
        if (manual) {
            decrement(manualOwed, (AEItemKey) key, settled);
        } else {
            for (GenericStack output : template.outputs()) {
                returns.merge(output.what(), output.amount() * settled, Long::sum);
            }
        }
        if (!jobs.containsKey(key)) {
            templates.remove(key);
        }
        if (jobs.isEmpty()) {
            pushingCpus.clear();
        }
        if (NepConfig.debugLogging()) {
            Nep.LOGGER.info(
                    "{} {} finished {} craft(s) of {} ({} still owed)",
                    ID,
                    getBlockPos(),
                    settled,
                    template.recipe(),
                    jobs.getOrDefault(key, 0L));
        }
    }

    private static void decrementKey(Map<AEKey, Long> map, AEKey key, long amount) {
        long remaining = map.getOrDefault(key, 0L) - amount;
        if (remaining > 0) {
            map.put(key, remaining);
        } else {
            map.remove(key);
        }
    }

    private void flushReturns(Level level) {
        if (returns.isEmpty() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean moved = false;
        Iterator<Map.Entry<AEKey, Long>> pending = returns.entrySet().iterator();
        while (pending.hasNext()) {
            Map.Entry<AEKey, Long> entry = pending.next();
            Direction direction = returnTo.get(entry.getKey());
            if (direction == null) {
                continue;
            }
            long sent = entry.getKey() instanceof AEItemKey item
                    ? returnItems(serverLevel, direction, item, entry.getValue())
                    : entry.getKey() instanceof AEFluidKey fluid
                            ? returnFluid(serverLevel, direction, fluid, entry.getValue())
                            : 0;
            if (sent <= 0) {
                continue;
            }
            moved = true;
            long left = entry.getValue() - sent;
            if (left > 0) {
                entry.setValue(left);
            } else {
                pending.remove();
            }
        }
        if (moved) {
            forgetIdleDirections();
            setChanged();
        }
    }

    private long returnItems(ServerLevel level, Direction direction, AEItemKey key, long pending) {
        IItemHandler target = itemTargets
                .computeIfAbsent(
                        direction,
                        dir -> BlockCapabilityCache.create(
                                Capabilities.ItemHandler.BLOCK,
                                level,
                                getBlockPos().relative(dir),
                                dir.getOpposite()))
                .getCapability();
        if (target == null) {
            return 0;
        }
        long sent = 0;
        for (int slot = 0; slot < outputBuffer.getSlots() && sent < pending; slot++) {
            ItemStack stack = outputBuffer.getStackInSlot(slot);
            if (stack.isEmpty() || !key.matches(stack)) {
                continue;
            }
            int want = (int) Math.min(pending - sent, stack.getCount());
            ItemStack rest = ItemHandlerHelper.insertItem(target, stack.copyWithCount(want), false);
            int moved = want - rest.getCount();
            if (moved > 0) {
                outputBuffer.extractItem(slot, moved, false);
                sent += moved;
            }
        }
        return sent;
    }

    private long returnFluid(ServerLevel level, Direction direction, AEFluidKey key, long pending) {
        IFluidHandler target = fluidTargets
                .computeIfAbsent(
                        direction,
                        dir -> BlockCapabilityCache.create(
                                Capabilities.FluidHandler.BLOCK,
                                level,
                                getBlockPos().relative(dir),
                                dir.getOpposite()))
                .getCapability();
        if (target == null) {
            return 0;
        }
        FluidStack offered = outputTanks.drain(
                key.toStack((int) Math.min(Integer.MAX_VALUE, pending)), IFluidHandler.FluidAction.SIMULATE);
        if (offered.isEmpty()) {
            return 0;
        }
        int accepted = target.fill(offered, IFluidHandler.FluidAction.EXECUTE);
        if (accepted <= 0) {
            return 0;
        }
        outputTanks.drain(offered.copyWithAmount(accepted), IFluidHandler.FluidAction.EXECUTE);
        return accepted;
    }

    private void forgetIdleDirections() {
        Set<AEKey> still = new HashSet<>(returns.keySet());
        for (MatrixTemplate template : templates.values()) {
            for (GenericStack output : template.outputs()) {
                still.add(output.what());
            }
        }
        returnTo.keySet().retainAll(still);
    }

    boolean readyForPatterns() {
        Level level = getLevel();
        return enabled() && level != null && !level.isClientSide;
    }

    boolean pushMatrixPattern(IPatternDetails pattern, KeyCounter[] inputs, Direction ejectionDirection) {
        Level level = getLevel();
        if (level == null || level.isClientSide || !enabled()) {
            return false;
        }
        MatrixPlan planned = plan(level, pattern);
        if (planned == null || planned.outputs().isEmpty()) {
            return reject(Refusal.UNKNOWN_RECIPE, "no recipe matches the pattern");
        }
        AEKey primary = planned.outputs().get(0).what();
        MatrixTemplate existing = templates.get(primary);
        if (existing != null && !planned.recipe().equals(existing.recipe())) {
            return reject(
                    Refusal.MIXED_RECIPES,
                    "a craft for " + primary + " from " + existing.recipe() + " is already queued");
        }
        if (primary instanceof AEItemKey item && isManualJob(item)) {
            return reject(Refusal.MIXED_RECIPES, "a manual craft for " + primary + " is already queued");
        }
        Map<AEItemKey, Long> items = new HashMap<>();
        List<FluidStack> fluids = new ArrayList<>();
        for (KeyCounter counter : inputs) {
            for (var entry : counter) {
                long amount = entry.getLongValue();
                if (amount <= 0) {
                    continue;
                }
                if (entry.getKey() instanceof AEItemKey item) {
                    items.merge(item, amount, Long::sum);
                } else if (entry.getKey() instanceof AEFluidKey fluid && amount <= Integer.MAX_VALUE) {
                    fluids.add(fluid.toStack((int) amount));
                } else {
                    return reject(Refusal.UNKNOWN_RECIPE, "pattern carries an input the matrix cannot hold");
                }
            }
        }
        if (items.size() + fluids.size() > MatrixGridNode.TRACKER_SIZE) {
            return reject(
                    Refusal.TOO_MANY_INPUTS,
                    "pattern needs more than " + MatrixGridNode.TRACKER_SIZE + " distinct inputs");
        }
        if (!inputTanks.canFillAll(fluids) || !bufferAll(items)) {
            return reject(Refusal.BUFFER_FULL, "matrix buffer is full");
        }
        for (FluidStack fluid : fluids) {
            inputTanks.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        }
        for (GenericStack output : planned.outputs()) {
            returnTo.put(output.what(), ejectionDirection);
        }
        templates.put(primary, MatrixTemplate.of(planned.recipe(), planned.inputs(), planned.outputs()));
        jobs.merge(primary, planned.batch(), Long::sum);
        pushingCpus.record();
        clearRefusal();
        markScanNeeded();
        setChanged();
        if (NepConfig.debugLogging()) {
            Nep.LOGGER.info("{} {} accepted {} craft(s) of {}", ID, getBlockPos(), planned.batch(), planned.recipe());
        }
        return true;
    }

    @Override
    public ManualCraftOutcome startManualCraft(Player player, ResourceLocation recipe, int batches) {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return ManualCraftOutcome.failed(ManualCraftResult.UNKNOWN_RECIPE);
        }
        if (!NepConfig.manualCrafting() || !enabled()) {
            return ManualCraftOutcome.failed(ManualCraftResult.DISABLED);
        }
        ManualPlan manual = manualPlan(level, recipe);
        if (manual == null) {
            return ManualCraftOutcome.failed(ManualCraftResult.UNSUPPORTED);
        }
        if (manual.outputs().isEmpty() || !(manual.outputs().get(0).what() instanceof AEItemKey produced)) {
            return ManualCraftOutcome.failed(ManualCraftResult.UNSUPPORTED);
        }
        MatrixTemplate existing = templates.get(produced);
        if (existing != null && !recipe.equals(existing.recipe())) {
            return ManualCraftOutcome.failed(ManualCraftResult.BUSY);
        }
        if (jobs.containsKey(produced) && !isManualJob(produced)) {
            return ManualCraftOutcome.failed(ManualCraftResult.BUSY);
        }
        ManualStaging.Result staged = pullFromPlayer(player, manual.requirements(), batches);
        if (staged.status() != ManualCraftResult.STARTED) {
            return ManualCraftOutcome.failed(staged.status());
        }
        List<GenericStack> perCraft = new ArrayList<>();
        staged.perCraft().forEach((item, amount) -> perCraft.add(new GenericStack(item, amount)));
        templates.put(produced, MatrixTemplate.of(recipe, perCraft, manual.outputs()));
        jobs.merge(produced, (long) staged.batches(), Long::sum);
        manualOwed.merge(produced, (long) staged.batches(), Long::sum);
        clearRefusal();
        markScanNeeded();
        setChanged();
        if (NepConfig.debugLogging()) {
            Nep.LOGGER.info(
                    "{} {} queued {} manual craft(s) of {} for {}",
                    ID,
                    getBlockPos(),
                    staged.batches(),
                    produced,
                    player.getName().getString());
        }
        return ManualCraftOutcome.started(staged.batches(), produced.toStack());
    }

    private boolean reject(Refusal kind, String reason) {
        if (refusal != kind) {
            refusal = kind;
            setChanged();
        }
        refusalTicks = REFUSAL_MEMORY_TICKS;
        if (NepConfig.debugLogging()) {
            Nep.LOGGER.info("{} {} rejected pattern: {}", ID, getBlockPos(), reason);
        }
        return false;
    }

    private void clearRefusal() {
        if (refusal != Refusal.NONE) {
            refusal = Refusal.NONE;
            setChanged();
        }
        refusalTicks = 0;
    }

    private void autoRequest(Level level) {
        if (!NepConfig.pneumaticcraftMatrixAutoRequest()) {
            setMissingInputs(List.of());
            return;
        }
        DemandTally tally = new DemandTally();
        for (Map.Entry<AEKey, Long> entry : jobs.entrySet()) {
            MatrixTemplate template = templates.get(entry.getKey());
            if (template == null) {
                continue;
            }
            long crafts = entry.getValue() - claimedCrafts(template);
            if (crafts > 0) {
                template.addDemand(tally, crafts);
            }
        }
        setMissingInputs(tally.isEmpty() ? List.of() : tally.restock(level, power));
    }

    int manualDemandFor(ItemStack stack) {
        AEItemKey key = AEItemKey.of(stack);
        if (key == null) {
            return 0;
        }
        long target = 0;
        for (Map.Entry<AEKey, Long> entry : jobs.entrySet()) {
            MatrixTemplate template = templates.get(entry.getKey());
            if (template != null) {
                long crafts = entry.getValue() - claimedCrafts(template);
                target += template.input(key) * Math.max(0, crafts);
            }
        }
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, target - looseItems(key)));
    }

    @Override
    public long bufferedAmount(AEKey key) {
        if (key instanceof AEFluidKey fluid) {
            long total = looseFluid(fluid);
            for (FluidStack held : claimedFluids) {
                if (fluid.matches(held)) {
                    total += held.getAmount();
                }
            }
            for (EtchSlot slot : bay) {
                for (FluidStack held : slot.fluids) {
                    if (!slot.done && fluid.matches(held)) {
                        total += held.getAmount();
                    }
                }
            }
            return total;
        }
        long total = super.bufferedAmount(key);
        if (key instanceof AEItemKey item) {
            for (EtchSlot slot : bay) {
                for (ItemStack stack : slot.items) {
                    if (!slot.done && item.matches(stack)) {
                        total += stack.getCount();
                    }
                }
            }
        }
        return total;
    }

    @Override
    public long acceptCrafted(AEKey what, long amount, Actionable mode) {
        if (!(what instanceof AEFluidKey fluid)) {
            return super.acceptCrafted(what, amount, mode);
        }
        int offered = (int) Math.min(Integer.MAX_VALUE, amount);
        int filled = inputTanks.fill(
                fluid.toStack(offered),
                mode == Actionable.SIMULATE ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE);
        return amount - filled;
    }

    @Override
    public boolean hasPending() {
        return !jobs.isEmpty();
    }

    @Override
    public long pendingJobs() {
        long total = 0;
        for (long count : jobs.values()) {
            total += count;
        }
        return total;
    }

    @Override
    public void onGridStateChanged() {
        markScanNeeded();
        setChanged();
    }

    private void setStall(Stall reason) {
        if (stall != reason) {
            stall = reason;
            setChanged();
        }
    }

    Stall stall() {
        return stall;
    }

    Refusal refusal() {
        return refusal;
    }

    float pressure() {
        return pressure;
    }

    float pressureNeeded() {
        return pressureNeeded;
    }

    int activeBatch() {
        return activeBatch;
    }

    int temperature() {
        return temperature;
    }

    boolean thermoActive() {
        return active != null && thermoHeat;
    }

    int rangeMin() {
        return rangeMin;
    }

    int rangeMax() {
        return rangeMax;
    }

    int etchingCount() {
        return bay.size();
    }

    float etchingProgress() {
        if (bay.isEmpty()) {
            return 0.0F;
        }
        float sum = 0.0F;
        for (EtchSlot slot : bay) {
            sum += slot.done ? 1.0F : Math.min(1.0F, slot.progress / (float) Math.max(1, slot.total));
        }
        return sum / bay.size();
    }

    MatrixFluidBuffer inputTanks() {
        return inputTanks;
    }

    MatrixFluidBuffer outputTanks() {
        return outputTanks;
    }

    List<ItemStack> makingNow() {
        MatrixTemplate template = active;
        if (template == null) {
            return List.of();
        }
        List<ItemStack> making = new ArrayList<>();
        for (GenericStack output : template.outputs()) {
            ItemStack shown = GenericStack.wrapInItemStack(output.what(), output.amount() * activeBatch);
            if (!shown.isEmpty()) {
                making.add(shown);
            }
        }
        return making;
    }

    @Override
    public float craftProgress() {
        return active == null ? 0.0F : (float) Math.min(1.0, progress / Math.max(1, activeUnits));
    }

    @Override
    protected int readoutSignature() {
        int hash = active == null ? 0 : active.key().hashCode();
        hash = 31 * hash + Math.round(craftProgress() * PROGRESS_STEPS);
        hash = 31 * hash + Boolean.hashCode(outputBlocked);
        hash = 31 * hash + Boolean.hashCode(powerFault);
        hash = 31 * hash + missingInputs.hashCode();
        hash = 31 * hash + stall.ordinal();
        hash = 31 * hash + refusal.ordinal();
        hash = 31 * hash + Long.hashCode(pendingJobs());
        hash = 31 * hash + Math.round(pressure * 10.0F);
        hash = 31 * hash + activeBatch;
        hash = 31 * hash + temperature;
        hash = 31 * hash + bay.size();
        hash = 31 * hash + Math.round(etchingProgress() * PROGRESS_STEPS);
        hash = 31 * hash + 31 * rangeMin + rangeMax;
        hash = 31 * hash + tankSignature(inputTanks);
        return 31 * hash + tankSignature(outputTanks);
    }

    private static int tankSignature(MatrixFluidBuffer tanks) {
        int hash = 0;
        for (int tank = 0; tank < tanks.getTanks(); tank++) {
            FluidStack held = tanks.getFluidInTank(tank);
            hash = 31 * hash + (held.isEmpty() ? 0 : held.getFluid().hashCode() + held.getAmount());
        }
        return hash;
    }

    private void refreshVisualState(Level level) {
        BlockState state = getBlockState();
        if (!state.hasProperty(MatrixStatus.PROPERTY)) {
            return;
        }
        MatrixStatus desired = runningGrace > 0
                ? MatrixStatus.RUNNING
                : active != null || stall != Stall.NONE || !bay.isEmpty() ? MatrixStatus.STALLED : MatrixStatus.IDLE;
        if (state.getValue(MatrixStatus.PROPERTY) != desired) {
            level.setBlock(getBlockPos(), state.setValue(MatrixStatus.PROPERTY, desired), Block.UPDATE_CLIENTS);
        }
    }

    void clearPending() {
        clearRefusal();
        if (jobs.isEmpty() && templates.isEmpty()) {
            return;
        }
        Set<AEItemKey> outputs = new HashSet<>();
        for (MatrixTemplate template : templates.values()) {
            for (GenericStack output : template.outputs()) {
                if (output.what() instanceof AEItemKey item) {
                    outputs.add(item);
                }
            }
        }
        int cancelled = pushingCpus.cancelJobsFor(power.grid(), outputs);
        if (NepConfig.debugLogging()) {
            Nep.LOGGER.info(
                    "{} {} cleared {} pending craft(s) and cancelled {} network job(s)",
                    ID,
                    getBlockPos(),
                    jobs.size(),
                    cancelled);
        }
        releaseActive();
        jobs.clear();
        manualOwed.clear();
        templates.clear();
        pushingCpus.clear();
        power.cancelRequests();
        setMissingInputs(List.of());
        setStall(Stall.NONE);
        setChanged();
    }

    private void releaseActive() {
        Level level = getLevel();
        for (ItemStack stack : claimedItems) {
            ItemStack rest = ItemHandlerHelper.insertItem(inputBuffer, stack, false);
            if (!rest.isEmpty() && level != null) {
                BlockPos pos = getBlockPos();
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), rest);
            }
        }
        for (FluidStack fluid : claimedFluids) {
            inputTanks.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        }
        claimedItems.clear();
        claimedFluids.clear();
        releaseBay(level);
        active = null;
        activeBatch = 0;
        activeResult = ItemStack.EMPTY;
        resetActive();
    }

    private void releaseBay(@Nullable Level level) {
        for (EtchSlot slot : bay) {
            if (slot.done) {
                spill(level, outputBuffer, firstItemOutput(slot.template));
                continue;
            }
            for (ItemStack stack : slot.items) {
                spill(level, inputBuffer, stack);
            }
            for (FluidStack fluid : slot.fluids) {
                inputTanks.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
            }
        }
        bay.clear();
        bayRetry = true;
    }

    private void spill(@Nullable Level level, ItemStackHandler into, ItemStack stack) {
        ItemStack rest = ItemHandlerHelper.insertItem(into, stack, false);
        if (!rest.isEmpty() && level != null) {
            BlockPos pos = getBlockPos();
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), rest);
        }
    }

    void clearBufferTo(Player player) {
        emptyHandlerTo(player, inputBuffer);
        emptyHandlerTo(player, outputBuffer);
        setChanged();
    }

    IItemHandler itemHandlerForSide(@Nullable Direction side) {
        return outputView;
    }

    IFluidHandler fluidHandlerForSide(@Nullable Direction side) {
        return fluidView;
    }

    void dropBuffers(Level level, BlockPos pos) {
        releaseActive();
        for (int slot = 0; slot < inputBuffer.getSlots(); slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inputBuffer.getStackInSlot(slot));
        }
        for (int slot = 0; slot < outputBuffer.getSlots(); slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), outputBuffer.getStackInSlot(slot));
        }
        clearContent();
    }

    @Override
    public void clearContent() {
        super.clearContent();
        jobs.clear();
        templates.clear();
        returns.clear();
        returnTo.clear();
        claimedFluids.clear();
        inputTanks.clear();
        outputTanks.clear();
        bay.clear();
        active = null;
        activeBatch = 0;
        progress = 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(INPUT_KEY, inputBuffer.serializeNBT(registries));
        tag.put(OUTPUT_KEY, outputBuffer.serializeNBT(registries));
        tag.put(INPUT_TANKS_KEY, inputTanks.save(registries));
        tag.put(OUTPUT_TANKS_KEY, outputTanks.save(registries));
        tag.put(JOBS_KEY, saveCounts(jobs, registries));
        tag.put(RETURNS_KEY, saveCounts(returns, registries));
        tag.put(RETURN_TO_KEY, saveDirections(registries));
        tag.put(TEMPLATES_KEY, MatrixTemplate.saveAll(templates, registries));
        if (active != null) {
            tag.put(ACTIVE_KEY, active.save(registries));
            tag.putInt(ACTIVE_BATCH_KEY, activeBatch);
            tag.putDouble(PROGRESS_KEY, progress);
            tag.putInt(ACTIVE_UNITS_KEY, activeUnits);
            tag.putBoolean(THERMO_HEAT_KEY, thermoHeat);
            tag.putInt(RANGE_MIN_KEY, rangeMin);
            tag.putInt(RANGE_MAX_KEY, rangeMax);
            tag.putFloat(PRESSURE_NEEDED_KEY, pressureNeeded);
            tag.putInt(AIR_KEY, airNeeded);
            tag.putInt(AIR_PAID_KEY, airPaid);
        }
        tag.putFloat(PRESSURE_KEY, pressure);
        tag.put(HEAT_KEY, heat.serializeNBT());
        tag.putInt(TEMPERATURE_KEY, temperature);
        ListTag slots = new ListTag();
        for (EtchSlot slot : bay) {
            slots.add(saveSlot(slot, registries));
        }
        tag.put(BAY_KEY, slots);
        ListTag items = new ListTag();
        for (ItemStack stack : claimedItems) {
            if (!stack.isEmpty()) {
                items.add(stack.save(registries));
            }
        }
        tag.put(CLAIMED_ITEMS_KEY, items);
        ListTag fluids = new ListTag();
        for (FluidStack stack : claimedFluids) {
            if (!stack.isEmpty()) {
                fluids.add(stack.save(registries));
            }
        }
        tag.put(CLAIMED_FLUIDS_KEY, fluids);
        ListTag missing = new ListTag();
        for (GenericStack stack : missingInputs) {
            missing.add(GenericStack.writeTag(registries, stack));
        }
        tag.put(MISSING_KEY, missing);
        tag.putBoolean(BLOCKED_KEY, outputBlocked);
        tag.putBoolean(POWER_FAULT_KEY, powerFault);
        tag.putString(STALL_KEY, stall.name());
        tag.putString(REFUSAL_KEY, refusal.name());
        tag.putInt(REFUSAL_TICKS_KEY, refusalTicks);
        pushingCpus.save(tag);
        CompoundTag node = new CompoundTag();
        power.save(node);
        tag.put(NODE_KEY, node);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loadBuffer(inputBuffer, registries, tag.getCompound(INPUT_KEY));
        loadBuffer(outputBuffer, registries, tag.getCompound(OUTPUT_KEY));
        inputTanks.load(registries, tag.getList(INPUT_TANKS_KEY, Tag.TAG_COMPOUND));
        outputTanks.load(registries, tag.getList(OUTPUT_TANKS_KEY, Tag.TAG_COMPOUND));
        loadCounts(jobs, tag.getList(JOBS_KEY, Tag.TAG_COMPOUND), registries);
        loadCounts(returns, tag.getList(RETURNS_KEY, Tag.TAG_COMPOUND), registries);
        loadDirections(tag.getList(RETURN_TO_KEY, Tag.TAG_COMPOUND), registries);
        MatrixTemplate.loadAll(templates, tag.getList(TEMPLATES_KEY, Tag.TAG_COMPOUND), registries);
        active = tag.contains(ACTIVE_KEY) ? MatrixTemplate.load(tag.getCompound(ACTIVE_KEY), registries) : null;
        if (active != null && templates.containsKey(active.key())) {
            active = templates.get(active.key());
        }
        activeBatch = active == null ? 0 : tag.getInt(ACTIVE_BATCH_KEY);
        progress = active == null ? 0 : tag.getDouble(PROGRESS_KEY);
        activeUnits = active == null ? 0 : tag.contains(ACTIVE_UNITS_KEY) ? tag.getInt(ACTIVE_UNITS_KEY) : craftTicks();
        thermoHeat = active != null && tag.getBoolean(THERMO_HEAT_KEY);
        rangeMin = active != null && tag.contains(RANGE_MIN_KEY) ? tag.getInt(RANGE_MIN_KEY) : -1;
        rangeMax = active != null && tag.contains(RANGE_MAX_KEY) ? tag.getInt(RANGE_MAX_KEY) : -1;
        activeThermo = null;
        airAccum = 0;
        pressureNeeded = active == null ? 0.0F : tag.getFloat(PRESSURE_NEEDED_KEY);
        airNeeded = active == null ? 0 : tag.getInt(AIR_KEY);
        airPaid = active == null ? 0 : tag.getInt(AIR_PAID_KEY);
        activeResult = active == null ? ItemStack.EMPTY : firstItemOutput(active);
        pressure = tag.getFloat(PRESSURE_KEY);
        heatLoaded = tag.contains(HEAT_KEY);
        if (heatLoaded) {
            heat.deserializeNBT(tag.getCompound(HEAT_KEY));
        }
        temperature = tag.contains(TEMPERATURE_KEY) ? tag.getInt(TEMPERATURE_KEY) : temperature;
        bay.clear();
        ListTag slots = tag.getList(BAY_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < slots.size(); i++) {
            EtchSlot slot = loadSlot(slots.getCompound(i), registries);
            if (slot != null) {
                bay.add(slot);
            }
        }
        bayRetry = true;
        claimedItems.clear();
        ListTag items = tag.getList(CLAIMED_ITEMS_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            ItemStack.parse(registries, items.getCompound(i)).ifPresent(claimedItems::add);
        }
        claimedFluids.clear();
        ListTag fluids = tag.getList(CLAIMED_FLUIDS_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < fluids.size(); i++) {
            FluidStack.parse(registries, fluids.getCompound(i)).ifPresent(claimedFluids::add);
        }
        missingInputs.clear();
        ListTag missing = tag.getList(MISSING_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < missing.size(); i++) {
            GenericStack stack = GenericStack.readTag(registries, missing.getCompound(i));
            if (stack != null) {
                missingInputs.add(stack);
            }
        }
        outputBlocked = tag.getBoolean(BLOCKED_KEY);
        powerFault = tag.getBoolean(POWER_FAULT_KEY);
        stall = EnumNames.byName(Stall.values(), tag.getString(STALL_KEY), Stall.NONE);
        refusal = EnumNames.byName(Refusal.values(), tag.getString(REFUSAL_KEY), Refusal.NONE);
        refusalTicks = refusal == Refusal.NONE
                ? 0
                : Math.max(1, Math.min(REFUSAL_MEMORY_TICKS, tag.getInt(REFUSAL_TICKS_KEY)));
        pushingCpus.load(tag);
        power.load(tag.getCompound(NODE_KEY));
        markScanNeeded();
    }

    private EtchSlot loadSlot(CompoundTag tag, HolderLookup.Provider registries) {
        MatrixTemplate loaded = MatrixTemplate.load(tag.getCompound(SLOT_TEMPLATE_KEY), registries);
        if (loaded == null) {
            return null;
        }
        MatrixTemplate template = templates.getOrDefault(loaded.key(), loaded);
        EtchSlot slot =
                new EtchSlot(template, Math.max(1, tag.getInt(SLOT_TOTAL_KEY)), tag.getBoolean(SLOT_HEATED_KEY));
        slot.progress = tag.getInt(SLOT_PROGRESS_KEY);
        slot.done = tag.getBoolean(SLOT_DONE_KEY);
        ListTag items = tag.getList(SLOT_ITEMS_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            ItemStack.parse(registries, items.getCompound(i)).ifPresent(slot.items::add);
        }
        ListTag fluids = tag.getList(SLOT_FLUIDS_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < fluids.size(); i++) {
            FluidStack.parse(registries, fluids.getCompound(i)).ifPresent(slot.fluids::add);
        }
        return slot;
    }

    private static CompoundTag saveSlot(EtchSlot slot, HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put(SLOT_TEMPLATE_KEY, slot.template.save(registries));
        tag.putInt(SLOT_PROGRESS_KEY, slot.progress);
        tag.putInt(SLOT_TOTAL_KEY, slot.total);
        tag.putBoolean(SLOT_HEATED_KEY, slot.heated);
        tag.putBoolean(SLOT_DONE_KEY, slot.done);
        ListTag items = new ListTag();
        for (ItemStack stack : slot.items) {
            if (!stack.isEmpty()) {
                items.add(stack.save(registries));
            }
        }
        tag.put(SLOT_ITEMS_KEY, items);
        ListTag fluids = new ListTag();
        for (FluidStack stack : slot.fluids) {
            if (!stack.isEmpty()) {
                fluids.add(stack.save(registries));
            }
        }
        tag.put(SLOT_FLUIDS_KEY, fluids);
        return tag;
    }

    private static ListTag saveCounts(Map<AEKey, Long> counts, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        counts.forEach((key, amount) -> list.add(GenericStack.writeTag(registries, new GenericStack(key, amount))));
        return list;
    }

    private static void loadCounts(Map<AEKey, Long> counts, ListTag list, HolderLookup.Provider registries) {
        counts.clear();
        for (int i = 0; i < list.size(); i++) {
            GenericStack stack = GenericStack.readTag(registries, list.getCompound(i));
            if (stack != null && stack.amount() > 0) {
                counts.merge(stack.what(), stack.amount(), Long::sum);
            }
        }
    }

    private ListTag saveDirections(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        returnTo.forEach((key, direction) -> {
            CompoundTag entry = new CompoundTag();
            entry.put(KEY_TAG, key.toTagGeneric(registries));
            entry.putInt(DIR_TAG, direction.get3DDataValue());
            list.add(entry);
        });
        return list;
    }

    private void loadDirections(ListTag list, HolderLookup.Provider registries) {
        returnTo.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            AEKey key = AEKey.fromTagGeneric(registries, entry.getCompound(KEY_TAG));
            if (key != null) {
                returnTo.put(key, Direction.from3DDataValue(entry.getInt(DIR_TAG)));
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int windowId, Inventory inventory, Player player) {
        return new PressureMatrixMenu(windowId, inventory, getBlockPos());
    }

    private long owedOutput(AEKey key) {
        return returns.getOrDefault(key, 0L);
    }

    private final class OutputView implements IItemHandler {
        @Override
        public int getSlots() {
            return outputBuffer.getSlots();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return outputBuffer.getStackInSlot(slot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            AEItemKey key = AEItemKey.of(outputBuffer.getStackInSlot(slot));
            if (key == null || owedOutput(key) > 0) {
                return ItemStack.EMPTY;
            }
            return outputBuffer.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return outputBuffer.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return false;
        }
    }

    private final class FluidView implements IFluidHandler {
        @Override
        public int getTanks() {
            return outputTanks.getTanks();
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int tank) {
            return outputTanks.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return outputTanks.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
            return false;
        }

        @Override
        public int fill(@NotNull FluidStack resource, @NotNull FluidAction action) {
            return 0;
        }

        @Override
        public @NotNull FluidStack drain(@NotNull FluidStack resource, @NotNull FluidAction action) {
            AEFluidKey key = AEFluidKey.of(resource);
            if (key == null) {
                return FluidStack.EMPTY;
            }
            long spare = Math.max(0, looseOutput(key) - owedOutput(key));
            if (spare <= 0) {
                return FluidStack.EMPTY;
            }
            return outputTanks.drain(resource.copyWithAmount((int) Math.min(spare, resource.getAmount())), action);
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, @NotNull FluidAction action) {
            for (int tank = 0; tank < outputTanks.getTanks(); tank++) {
                FluidStack held = outputTanks.getFluidInTank(tank);
                if (!held.isEmpty()) {
                    FluidStack drained = drain(held.copyWithAmount(maxDrain), action);
                    if (!drained.isEmpty()) {
                        return drained;
                    }
                }
            }
            return FluidStack.EMPTY;
        }

        private long looseOutput(AEFluidKey key) {
            long total = 0;
            for (int tank = 0; tank < outputTanks.getTanks(); tank++) {
                FluidStack held = outputTanks.getFluidInTank(tank);
                if (!held.isEmpty() && key.matches(held)) {
                    total += held.getAmount();
                }
            }
            return total;
        }
    }
}
