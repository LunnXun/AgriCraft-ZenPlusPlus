package com.infinityraider.agricraft.compat.crafttweaker.crop;

import com.agricraft.agricore.plant.AgriStack;
import com.agricraft.agricore.plant.AgriTexture;
import com.infinityraider.agricraft.api.v1.plant.IAgriPlant;
import com.infinityraider.agricraft.api.v1.seed.AgriSeed;
import com.infinityraider.agricraft.api.v1.soil.IAgriSoil;
import com.infinityraider.agricraft.api.v1.util.FuzzyStack;
import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import com.infinityraider.agricraft.compat.crafttweaker.PlantStack;
import com.infinityraider.agricraft.core.JsonPlant;
import com.infinityraider.agricraft.farming.cropstate.CropInstanceState;
import com.infinityraider.agricraft.farming.cropstate.CropModifierPipeline;
import com.infinityraider.agricraft.farming.cropstate.CropStageMath;
import com.infinityraider.agricraft.reference.AgriNBT;
import com.infinityraider.agricraft.tiles.TileEntityCrop;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.data.IData;
import crafttweaker.api.item.IIngredient;
import crafttweaker.api.world.IBlockPos;
import crafttweaker.api.world.IWorld;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.util.FakePlayer;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.crop.CropContext")
@ZenDoc("Runtime view of a crop sticks instance passed to crop event callbacks.\nProvides read-only world/environment/stat properties, stage & render control, persistent data/modifiers/tooltips, and nearby block/player queries.")
public final class CropContext {
    public static final double MAX_PLAYER_SEARCH_RADIUS = 128.0;
    public static final int MAX_BLOCK_SCAN_VOLUME = 4096;

    private final TileEntityCrop crop;
    @Nullable
    private final AgriSeed effectiveSeed;
    private final CropInstanceState state;
    private final CropData dataView;
    private final CropModifiers modifiersView;
    private final CropTooltips tooltipsView;
    private final boolean allowStageEdit;
    private int stage;
    private int previousEffectiveStages;

    public CropContext(TileEntityCrop crop, @Nullable AgriSeed overrideSeed, CropInstanceState draftState) {
        this(crop, overrideSeed, draftState, crop.getGrowthStage(), true);
    }

    public CropContext(TileEntityCrop crop, @Nullable AgriSeed overrideSeed, CropInstanceState draftState,
                       int initialStage, boolean allowStageEdit) {
        this.crop = crop;
        this.effectiveSeed = overrideSeed != null ? overrideSeed : crop.getSeed();
        this.state = draftState;
        this.allowStageEdit = allowStageEdit;
        this.previousEffectiveStages = getGrowthStages();
        this.stage = effectiveSeed == null ? 0 : Math.max(0, Math.min(getMaxStage(), initialStage));
        this.dataView = new CropData(draftState.getCustomData());
        this.modifiersView = new CropModifiers(draftState.getModifiers(), true, this::reconcileStages);
        this.tooltipsView = new CropTooltips(draftState);
    }

    @ZenGetter("world")
    public IWorld getWorld() {
        return CraftTweakerAdapters.toIWorld(crop.getWorld());
    }

    @ZenGetter("pos")
    public IBlockPos getPos() {
        return CraftTweakerAdapters.toIBlockPos(crop.getPos());
    }

    @ZenGetter("x")
    public int getX() {
        return crop.getPos().getX();
    }

    @ZenGetter("y")
    public int getY() {
        return crop.getPos().getY();
    }

    @ZenGetter("z")
    public int getZ() {
        return crop.getPos().getZ();
    }

    @ZenGetter("dimension")
    public int getDimension() {
        World world = crop.getWorld();
        return world == null || world.provider == null ? 0 : world.provider.getDimension();
    }

    @ZenGetter("hasSeed")
    public boolean hasSeed() {
        return effectiveSeed != null;
    }

    @ZenGetter("plantId")
    public String getPlantId() {
        return effectiveSeed == null ? null : effectiveSeed.getPlant().getId();
    }

    @ZenGetter("growth")
    public int getGrowth() {
        return effectiveSeed == null ? 0 : effectiveSeed.getStat().getGrowth();
    }

    @ZenGetter("gain")
    public int getGain() {
        return effectiveSeed == null ? 0 : effectiveSeed.getStat().getGain();
    }

    @ZenGetter("strength")
    public int getStrength() {
        return effectiveSeed == null ? 0 : effectiveSeed.getStat().getStrength();
    }

    @ZenGetter("analyzed")
    public boolean isAnalyzed() {
        return effectiveSeed != null && effectiveSeed.getStat().isAnalyzed();
    }

    @ZenGetter("stage")
    public int getStage() {
        return stage;
    }

    @ZenGetter("growthStages")
    public int getGrowthStages() {
        return effectiveSeed == null ? 0 : CropModifierPipeline.evaluateGrowthStages(getBaseGrowthStages(), state.getModifiers());
    }

    @ZenGetter("baseGrowthStages")
    public int getBaseGrowthStages() {
        return effectiveSeed == null ? 0 : effectiveSeed.getPlant().getGrowthStages();
    }

    @ZenGetter("maxStage")
    public int getMaxStage() {
        return Math.max(0, getGrowthStages() - 1);
    }

    @ZenGetter("mature")
    public boolean isMature() {
        return effectiveSeed != null && (isMatureLocked() || stage >= getMaxStage());
    }

    @ZenGetter("matureLocked")
    public boolean isMatureLocked() {
        return state.isMatureLocked();
    }

    @ZenGetter("textureCount")
    public int getTextureCount() {
        if (effectiveSeed == null) return 0;
        IAgriPlant plant = effectiveSeed.getPlant();
        return plant instanceof JsonPlant ? ((JsonPlant) plant).getTextureCount() : plant.getGrowthStages();
    }

    @ZenGetter("renderStage")
    public int getRenderStage() {
        int count = getTextureCount();
        int override = state.getRenderStageOverride();
        return override >= 0 ? Math.min(override, Math.max(0, count - 1))
                : AgriTexture.mapStageToTextureIndex(stage, getGrowthStages(), isMature(), count);
    }

    @ZenMethod
    @ZenDoc("Sets the crop's explicit growth stage (clamped to [0, maxStage]) when stage editing is allowed for this event.")
    public void setStage(int stage) {
        if (!allowStageEdit || effectiveSeed == null) return;
        int base = getBaseGrowthStages();
        int effective = getGrowthStages();
        applyStage(CropStageMath.setExplicitStage(base, effective, stage), base, effective);
    }

    @ZenMethod
    @ZenDoc("Overrides the rendered texture frame index (clamped to [0, textureCount - 1]) until cleared.")
    public void setRenderStage(int frame) {
        if (!allowStageEdit || effectiveSeed == null) return;
        state.setRenderStageOverride(Math.max(0, Math.min(frame, getTextureCount() - 1)));
    }

    @ZenMethod
    @ZenDoc("Clears any custom render stage override and restores automatic stage-to-texture mapping.")
    public void clearRenderStage() {
        if (allowStageEdit) state.clearRenderStageOverride();
    }

    private void reconcileStages() {
        if (effectiveSeed == null) return;
        int base = getBaseGrowthStages();
        int effective = getGrowthStages();
        applyStage(CropStageMath.reconcile(base, previousEffectiveStages, effective, stage,
                state.getCanonicalStep(), state.isMatureLocked()), base, effective);
    }

    private void applyStage(CropStageMath.StageSnapshot snapshot, int base, int effective) {
        stage = snapshot.getStage();
        state.applyStage(snapshot, base, effective);
        previousEffectiveStages = effective;
    }

    @ZenGetter("fertile")
    public boolean isFertile() {
        return effectiveSeed != null && crop.isFertile(effectiveSeed);
    }

    @ZenGetter("crossCrop")
    public boolean isCrossCrop() {
        return crop.isCrossCrop();
    }

    @ZenGetter("soilId")
    public String getSoilId() {
        return crop.getSoil().map(IAgriSoil::getId).orElse(null);
    }

    @ZenGetter("tileNbt")
    public IData getTileNbt() {
        NBTTagCompound snapshot = new NBTTagCompound();
        crop.writeToNBT(snapshot);
        snapshot.setInteger(AgriNBT.META, stage);
        snapshot.removeTag(CropInstanceState.NBT_CUSTOM_DATA);
        snapshot.removeTag(CropInstanceState.NBT_MODIFIERS);
        snapshot.removeTag(CropInstanceState.NBT_TOOLTIPS);
        snapshot.removeTag(CropInstanceState.NBT_STAGE);
        state.writeFullNBT(snapshot);
        return CraftTweakerAdapters.toImmutableIData(snapshot);
    }

    @ZenGetter("data")
    public CropData getData() {
        return dataView;
    }

    @ZenGetter("modifiers")
    public CropModifiers getModifiers() {
        return modifiersView;
    }

    @ZenGetter("tooltips")
    public CropTooltips getTooltips() {
        return tooltipsView;
    }

    @ZenGetter("light")
    public int getLight() {
        World world = crop.getWorld();
        return world == null ? 0 : world.getLightFromNeighbors(crop.getPos());
    }

    @ZenGetter("skyLight")
    public int getSkyLight() {
        World world = crop.getWorld();
        return world == null ? 0 : world.getLightFor(EnumSkyBlock.SKY, crop.getPos());
    }

    @ZenGetter("blockLight")
    public int getBlockLight() {
        World world = crop.getWorld();
        return world == null ? 0 : world.getLightFor(EnumSkyBlock.BLOCK, crop.getPos());
    }

    @ZenGetter("raining")
    public boolean isRaining() {
        World world = crop.getWorld();
        return world != null && world.isRaining();
    }

    @ZenGetter("thundering")
    public boolean isThundering() {
        World world = crop.getWorld();
        return world != null && world.isThundering();
    }

    @ZenGetter("canSeeSky")
    public boolean canSeeSky() {
        World world = crop.getWorld();
        return world != null && world.canSeeSky(crop.getPos());
    }

    @ZenGetter("worldTime")
    public long getWorldTime() {
        World world = crop.getWorld();
        return world == null ? 0L : world.getWorldTime();
    }

    @ZenGetter("dayTime")
    public long getDayTime() {
        return Math.floorMod(getWorldTime(), 24000L);
    }

    @ZenGetter("daytime")
    public boolean isDaytime() {
        World world = crop.getWorld();
        return world != null && world.isDaytime();
    }

    @ZenGetter("biomeId")
    public String getBiomeId() {
        World world = crop.getWorld();
        if (world == null) return null;
        Biome biome = world.getBiome(crop.getPos());
        if (biome == null) return null;
        ResourceLocation name = biome.getRegistryName();
        return name == null ? null : name.toString();
    }

    @ZenGetter("temperature")
    public float getTemperature() {
        World world = crop.getWorld();
        if (world == null) return 0.0F;
        Biome biome = world.getBiome(crop.getPos());
        return biome == null ? 0.0F : biome.getTemperature(crop.getPos());
    }

    @ZenGetter("rainfall")
    public float getRainfall() {
        World world = crop.getWorld();
        if (world == null) return 0.0F;
        Biome biome = world.getBiome(crop.getPos());
        return biome == null ? 0.0F : biome.getRainfall();
    }

    @ZenGetter("redstonePower")
    public int getRedstonePower() {
        World world = crop.getWorld();
        return world == null ? 0 : world.getRedstonePowerFromNeighbors(crop.getPos());
    }

    @ZenMethod
    @ZenDoc("Counts blocks matching the ingredient within the relative box [x1..x2, y1..y2, z1..z2] around this crop (max scan volume: 4096).")
    public int countBlocks(IIngredient ingredient, int x1, int y1, int z1, int x2, int y2, int z2) {
        return countBlocks(PlantStack.of(ingredient), x1, y1, z1, x2, y2, z2);
    }

    @ZenMethod
    @ZenDoc("Counts blocks matching the configured PlantStack within the relative box [x1..x2, y1..y2, z1..z2] around this crop (max scan volume: 4096).")
    public int countBlocks(PlantStack stack, int x1, int y1, int z1, int x2, int y2, int z2) {
        if (stack == null) {
            throw new IllegalArgumentException("Block matcher must not be null");
        }
        World world = crop.getWorld();
        if (world == null) return 0;

        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2);
        int maxY = Math.max(y1, y2);
        int minZ = Math.min(z1, z2);
        int maxZ = Math.max(z1, z2);
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > MAX_BLOCK_SCAN_VOLUME) {
            throw new IllegalArgumentException("Block scan volume " + volume + " exceeds maximum " + MAX_BLOCK_SCAN_VOLUME);
        }

        AgriStack resolved = stack.resolveStack();
        Optional<FuzzyStack> targetOpt = resolved.toStack(FuzzyStack.class);
        if (!targetOpt.isPresent()) {
            return 0;
        }
        FuzzyStack target = targetOpt.get();
        BlockPos origin = crop.getPos();
        int count = 0;
        for (int dx = minX; dx <= maxX; dx++) {
            for (int dy = minY; dy <= maxY; dy++) {
                for (int dz = minZ; dz <= maxZ; dz++) {
                    IBlockState stateAt = world.getBlockState(origin.add(dx, dy, dz));
                    Optional<FuzzyStack> blockStack = FuzzyStack.from(stateAt);
                    if (blockStack.isPresent() && target.equals(blockStack.get())) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    @ZenMethod
    @ZenDoc("Returns the nearest living non-spectator real player within radius (capped at 128.0 blocks), or null if none.")
    public CropPlayerView nearestPlayer(double radius) {
        return nearestPlayer(radius, false);
    }

    @ZenMethod
    @ZenDoc("Returns the nearest living non-spectator player within radius (capped at 128.0 blocks), optionally including FakePlayers, or null if none.")
    public CropPlayerView nearestPlayer(double radius, boolean includeFake) {
        List<CropPlayerView> found = findPlayers(radius, includeFake);
        return found.isEmpty() ? null : found.get(0);
    }

    @ZenMethod
    @ZenDoc("Returns all living non-spectator real players within radius (capped at 128.0 blocks), sorted by ascending distance.")
    public CropPlayerView[] nearbyPlayers(double radius) {
        return nearbyPlayers(radius, false);
    }

    @ZenMethod
    @ZenDoc("Returns all living non-spectator players within radius (capped at 128.0 blocks), optionally including FakePlayers, sorted by ascending distance.")
    public CropPlayerView[] nearbyPlayers(double radius, boolean includeFake) {
        List<CropPlayerView> found = findPlayers(radius, includeFake);
        return found.toArray(new CropPlayerView[0]);
    }

    private List<CropPlayerView> findPlayers(double radius, boolean includeFake) {
        if (!Double.isFinite(radius) || radius < 0.0) {
            throw new IllegalArgumentException("Player search radius must be a non-negative finite number: " + radius);
        }
        World world = crop.getWorld();
        if (world == null || world.playerEntities == null || world.playerEntities.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        double effectiveRadius = Math.min(radius, MAX_PLAYER_SEARCH_RADIUS);
        double maxDistSq = effectiveRadius * effectiveRadius;
        double cx = crop.getPos().getX() + 0.5;
        double cy = crop.getPos().getY() + 0.5;
        double cz = crop.getPos().getZ() + 0.5;

        List<CandidatePlayer> candidates = new ArrayList<>();
        for (EntityPlayer player : world.playerEntities) {
            if (player == null || !player.isEntityAlive() || player.isSpectator()) {
                continue;
            }
            if (!includeFake && player instanceof FakePlayer) {
                continue;
            }
            double dx = player.posX - cx;
            double dy = player.posY - cy;
            double dz = player.posZ - cz;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq <= maxDistSq) {
                candidates.add(new CandidatePlayer(player, distSq, player.getUniqueID().toString()));
            }
        }
        candidates.sort(Comparator.comparingDouble((CandidatePlayer c) -> c.distSq)
                .thenComparing(c -> c.uuid));

        List<CropPlayerView> result = new ArrayList<>(candidates.size());
        for (CandidatePlayer candidate : candidates) {
            result.add(new CropPlayerView(candidate.player, Math.sqrt(candidate.distSq)));
        }
        return result;
    }

    private static final class CandidatePlayer {
        final EntityPlayer player;
        final double distSq;
        final String uuid;

        CandidatePlayer(EntityPlayer player, double distSq, String uuid) {
            this.player = player;
            this.distSq = distSq;
            this.uuid = uuid;
        }
    }
}
