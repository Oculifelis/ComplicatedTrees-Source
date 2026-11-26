package dev.complicatedtrees.mixin;
import com.accbdd.complicated_bees.block.entity.BaseBeeHousing;
import dev.complicatedtrees.TreeWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=BaseBeeHousing.class,remap=false)
public abstract class HousingMixin {
 @Inject(method="beeTick",at=@At("HEAD"))private void complicatedTrees$work(CallbackInfo ci){TreeWorld.beeWork((BaseBeeHousing)(Object)this);}
}
