package com.infinityraider.agricraft.compat.crafttweaker;

import com.infinityraider.agricraft.api.v1.fertilizer.IAgriFertilizable;
import com.infinityraider.agricraft.api.v1.fertilizer.IAgriFertilizer;
import com.infinityraider.agricraft.api.v1.util.FuzzyStack;
import com.infinityraider.agricraft.api.v1.util.MethodResult;
import com.infinityraider.agricraft.tiles.TileEntityCrop;
import java.util.Optional;
import java.util.Random;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class ScriptedFertilizer implements IAgriFertilizer, com.infinityraider.agricraft.api.v1.adapter.IAgriAdapter<IAgriFertilizer> {
    private final String id;
    private final FuzzyStack matcher;
    private final boolean canTriggerMutation;
    private final int consume;
    private final String particle;

    ScriptedFertilizer(String id, FuzzyStack matcher, boolean canTriggerMutation, int consume, String particle) {
        this.id = id;
        this.matcher = matcher;
        this.canTriggerMutation = canTriggerMutation;
        this.consume = consume;
        this.particle = particle;
    }

    String getId() { return id; }

    boolean matches(ScriptedFertilizer other) {
        return matcher.equals(other.matcher.toStack());
    }

    @Override public boolean canTriggerMutation() { return canTriggerMutation; }

    @Override
    public boolean applyFertilizer(EntityPlayer player, World world, BlockPos pos, IAgriFertilizable target,
                                   ItemStack stack, Random random) {
        if (target instanceof TileEntityCrop) {
            TileEntityCrop.FertilizeOutcome outcome = ((TileEntityCrop) target)
                    .applyFertilizerWithContext(this, random, player, stack, id);
            if (outcome.isApplied()) {
                if ("bonemeal".equals(particle)) world.playEvent(2005, pos, 1);
                if (outcome.shouldConsumeItem() && (player == null || !player.capabilities.isCreativeMode) && !stack.isEmpty()) {
                    stack.setCount(Math.max(0, stack.getCount() - Math.min(consume, stack.getCount())));
                }
                return true;
            }
            return false;
        }
        if (target.acceptsFertilizer(this) && target.onApplyFertilizer(this, random) == MethodResult.SUCCESS) {
            if ("bonemeal".equals(particle)) world.playEvent(2005, pos, 1);
            if (player == null || !player.capabilities.isCreativeMode) {
                stack.setCount(Math.max(0, stack.getCount() - Math.min(consume, stack.getCount())));
            }
            return true;
        }
        return false;
    }

    @Override public void performClientAnimations(int meta, World world, BlockPos pos) {
        if ("bonemeal".equals(particle)) world.playEvent(2005, pos, 1);
    }

    @Override public boolean accepts(Object obj) {
        return obj instanceof ItemStack && matcher.equals((ItemStack) obj);
    }

    @Override public Optional<IAgriFertilizer> valueOf(Object obj) {
        return accepts(obj) ? Optional.<IAgriFertilizer>of(this) : Optional.<IAgriFertilizer>empty();
    }
}
