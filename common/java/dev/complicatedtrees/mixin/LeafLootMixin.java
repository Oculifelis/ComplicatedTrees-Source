package dev.complicatedtrees.mixin;
import dev.complicatedtrees.TreeWorld;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.loot.LootParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class LeafLootMixin {
 @Inject(method="getDrops",at=@At("RETURN"),cancellable=true)
 private void complicatedTrees$drops(LootParams.Builder builder,CallbackInfoReturnable<List<ItemStack>> cir){cir.setReturnValue(TreeWorld.loot(builder,cir.getReturnValue()));}
}
