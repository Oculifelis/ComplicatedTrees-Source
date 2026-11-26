package dev.complicatedtrees.mixin;
import dev.complicatedtrees.Growth;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Level.class)
public abstract class GrowthMixin {
 @Inject(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",at=@At("HEAD"),cancellable=true)
 private void complicatedTrees$capture(BlockPos pos,BlockState state,int flags,int limit,CallbackInfoReturnable<Boolean> cir){if(!Growth.allow((Level)(Object)this,pos))cir.setReturnValue(false);}
 @Inject(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",at=@At("RETURN"))
 private void complicatedTrees$changed(BlockPos pos,BlockState state,int flags,int limit,CallbackInfoReturnable<Boolean> cir){if(cir.getReturnValueZ())dev.complicatedtrees.TreeWorld.changed((Level)(Object)this,pos,state);}
}
