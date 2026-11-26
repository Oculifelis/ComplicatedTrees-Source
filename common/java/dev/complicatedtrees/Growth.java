package dev.complicatedtrees;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/** Observe actual writes, refuse unloaded/conflicting writes, and roll back failures. */
public final class Growth implements AutoCloseable {
 private static final ThreadLocal<Growth> ACTIVE=new ThreadLocal<>();
 public final ServerLevel level;public final BlockPos root;
 private final Map<BlockPos,BlockState> before=new LinkedHashMap<>();
 private boolean rejected;
 public static boolean active(){return ACTIVE.get()!=null;}
 private Growth(ServerLevel level,BlockPos root){this.level=level;this.root=root;ACTIVE.set(this);}
 public static boolean allow(Level level,BlockPos pos){
  var g=ACTIVE.get();if(g==null||g.level!=level)return true;
  if(Math.abs(pos.getX()-g.root.getX())>Port.growthRadius()||Math.abs(pos.getZ()-g.root.getZ())>Port.growthRadius()||Math.abs(pos.getY()-g.root.getY())>Port.growthHeight()||!g.level.hasChunkAt(pos)||!g.before.containsKey(pos)&&g.before.size()>=Port.treeBlocks()||TreeWorld.of(g.level).owned(pos)){
   g.rejected=true;return false;
  }
  g.before.putIfAbsent(pos.immutable(),level.getBlockState(pos));return true;
 }
 @Override public void close(){ACTIVE.remove();}
 public static boolean grow(ServerLevel level,BlockPos root,Genome genome){
  var data=Definitions.current();var species=data.species().get(genome.species(data));if(species==null||TreeWorld.of(level).treeCount()>=Port.treeLimit())return false;
  if(species.shape()!=null)return fantasy(level,root,genome,species);
  // Feature generators may query neighbors; don't let an orchard load new chunks.
  int radius=Port.growthRadius();for(int x=(root.getX()-radius)>>4;x<=(root.getX()+radius)>>4;x++)for(int z=(root.getZ()-radius)>>4;z<=(root.getZ()+radius)>>4;z++)if(!level.hasChunkAt(new BlockPos(x<<4,root.getY(),z<<4)))return false;
  var g=new Growth(level,root);boolean success=false;
  try{
   level.setBlock(root,Blocks.AIR.defaultBlockState(),3);
   if(species.driver().endsWith("configured_feature"))success=Port.feature(level,species.feature()).place(level,level.getChunkSource().getGenerator(),level.getRandom(),root);
   else {
    var block=Block.byItem(Port.item(species.sapling()));
    if(block instanceof BonemealableBlock plant){
     var state=block.defaultBlockState();
     if(state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.STAGE))state=state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.STAGE,1);
     level.setBlock(root,state,3);plant.performBonemeal(level,level.getRandom(),root,state);success=!level.getBlockState(root).is(block);
    }
   }
  }catch(Exception e){Trees.LOG.warn("Tree growth failed for {}: {}",species.id(),e.toString());}finally{g.close();}
  var leaves=new TreeSet<Long>();var logs=new TreeSet<Long>();
  for(var pos:g.before.keySet()){var state=level.getBlockState(pos);if(species.leaf(state))leaves.add(pos.asLong());else if(species.log(state))logs.add(pos.asLong());}
  success=success&&!g.rejected&&!leaves.isEmpty()&&!logs.isEmpty();
  if(!success){for(var e:g.before.entrySet())level.setBlock(e.getKey(),e.getValue(),3);return false;}
  TreeWorld.of(level).grown(root,genome,leaves,logs);return true;
 }
 private static boolean fantasy(ServerLevel level,BlockPos root,Genome genome,Definitions.Species species){
  final FantasyShapes.Plan plan;
  try{plan=FantasyShapes.plan(species.shape(),level.getRandom().nextLong());}catch(IllegalArgumentException e){Trees.LOG.warn("Rejected fantasy plan {}: {}",species.id(),e.getMessage());return false;}
  if(plan.blocks().size()>Port.treeBlocks())return false;
  var placements=new LinkedHashMap<BlockPos,BlockState>();
  for(var e:plan.blocks().entrySet()){
   var p=e.getKey();var pos=root.offset(p.x(),p.y(),p.z());
   if(Math.abs(p.x())>Port.growthRadius()||Math.abs(p.z())>Port.growthRadius()||p.y()>Port.growthHeight()||level.isOutsideBuildHeight(pos)||!level.hasChunkAt(pos)||TreeWorld.of(level).owned(pos))return false;
   var old=level.getBlockState(pos);
   if(level.getBlockEntity(pos)!=null||!old.getFluidState().isEmpty()||!(pos.equals(root)&&old.is(Trees.SAPLING.get()))&&!old.isAir()&&!old.canBeReplaced())return false;
   var state=Port.block(species.palette().get(e.getValue().name().toLowerCase(Locale.ROOT))).defaultBlockState();
   var persistent=net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT;
   if(e.getValue()==FantasyShapes.Material.LEAF&&state.hasProperty(persistent))state=state.setValue(persistent,true);
   placements.put(pos,state);
  }
  var g=new Growth(level,root);boolean success=true;
  try{for(var e:placements.entrySet())if(!level.setBlock(e.getKey(),e.getValue(),2)){success=false;break;}}
  catch(Exception e){success=false;Trees.LOG.warn("Fantasy placement failed for {}: {}",species.id(),e.toString());}finally{g.close();}
  if(!success||g.rejected){for(var e:g.before.entrySet())level.setBlock(e.getKey(),e.getValue(),2);return false;}
  var leaves=new TreeSet<Long>();var logs=new TreeSet<Long>();
  for(var e:placements.entrySet())if(species.leaf(e.getValue()))leaves.add(e.getKey().asLong());else logs.add(e.getKey().asLong());
  TreeWorld.of(level).grown(root,genome,leaves,logs);return true;
 }
}
