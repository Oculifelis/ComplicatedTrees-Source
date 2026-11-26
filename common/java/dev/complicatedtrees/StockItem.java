package dev.complicatedtrees;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
public final class StockItem extends BlockItem {
 public StockItem(Block block,Properties p){super(block,p);}
 @Override protected boolean placeBlock(BlockPlaceContext c,BlockState state){
  Genome genome=Port.genome(c.getItemInHand());
  if(genome==null||!c.getLevel().isClientSide()&&!Definitions.current().species().containsKey(genome.species(Definitions.current())))return false;
  if(c.getLevel() instanceof ServerLevel server){
   var species=Definitions.current().species().get(genome.species(Definitions.current()));
   if(!Definitions.matches(server.getBlockState(c.getClickedPos().below()),species.soils())||TreeWorld.of(server).plantCount()>=Port.treeLimit())return false;
  }
  if(!super.placeBlock(c,state))return false;
  if(c.getLevel() instanceof ServerLevel level)TreeWorld.of(level).plant(c.getClickedPos(),genome);
  return true;
 }
}
