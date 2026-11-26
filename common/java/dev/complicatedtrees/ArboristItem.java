package dev.complicatedtrees;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerLevel;
public final class ArboristItem extends Item {
 private final boolean grafter;
 public ArboristItem(boolean grafter,Properties p){super(p);this.grafter=grafter;}
 @Override public InteractionResult useOn(UseOnContext c){
  if(!(c.getLevel() instanceof ServerLevel level))return InteractionResult.SUCCESS;
  var player=c.getPlayer();if(player==null||!player.mayBuild()||!player.mayUseItemAt(c.getClickedPos(),c.getClickedFace(),c.getItemInHand()))return InteractionResult.FAIL;
  var world=TreeWorld.of(level);var pos=c.getClickedPos();
  if(!grafter&&world.describe(player,pos))return InteractionResult.SUCCESS;
  if(grafter&&world.harvest(player,pos,c.getItemInHand()))return InteractionResult.SUCCESS;
  if(!grafter){var other=player.getItemInHand(c.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND?net.minecraft.world.InteractionHand.OFF_HAND:net.minecraft.world.InteractionHand.MAIN_HAND);
   var g=Port.genome(other);if(g!=null){Port.setGenome(other,g.analyze());Port.message(player,net.minecraft.network.chat.Component.literal(world.description(g)));return InteractionResult.SUCCESS;}
   for(var s:Definitions.current().species().values())if(Port.item(s.sapling())==other.getItem()){
    if(!player.getAbilities().instabuild)other.shrink(1);var result=Port.stock(Genome.defaults(s).analyze());if(!player.addItem(result))player.drop(result,false);Port.message(player,net.minecraft.network.chat.Component.translatable("message.complicated_trees.converted",s.id()));return InteractionResult.SUCCESS;
   }
   Port.message(player,net.minecraft.network.chat.Component.translatable("message.complicated_trees.convert_help"));
  }
  return InteractionResult.SUCCESS;
 }
}
