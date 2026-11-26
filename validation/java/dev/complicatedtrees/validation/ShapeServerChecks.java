package dev.complicatedtrees.validation;
import dev.complicatedtrees.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import java.util.*;
import java.nio.file.*;

/** Real placement/ownership, collision atomicity, loaded bounds, leaf stability and tool drops. */
public final class ShapeServerChecks {
 static boolean done;static int ticks;static final Map<String,Boolean> checks=new LinkedHashMap<>();
 static void check(String name,boolean pass){checks.put(name,pass);System.out.println("SHAPE_QA "+pass+" "+name);}
 public static void tick(ServerLevel level){
  if(done||!level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)||++ticks<30)return;done=true;
  try{
   var world=TreeWorld.of(level);var d=Definitions.current();check("32 procedural species loaded",d.species().values().stream().filter(s->s.shape()!=null).count()==32);
   int index=0;
   for(String form:FantasyShapes.FORMS){
    var species=d.species().get("complicated_trees:"+form);var root=new BlockPos(index%6*48,80,index/6*48);index++;
    for(int x=(root.getX()-18)>>4;x<=(root.getX()+18)>>4;x++)for(int z=(root.getZ()-18)>>4;z<=(root.getZ()+18)>>4;z++)level.getChunk(x,z);
    level.setBlock(root.below(),Blocks.GRASS_BLOCK.defaultBlockState(),2);level.setBlock(root,Trees.SAPLING.get().defaultBlockState(),2);var genome=Genome.defaults(species);world.plant(root,genome);
    level.getRandom().setSeed(90210);long seed=level.getRandom().nextLong();var expected=FantasyShapes.plan(species.shape(),seed);level.getRandom().setSeed(90210);
    boolean grew=world.grow(root);check(form+" grows through normal managed-stock path",grew);
    if(grew){
     var tree=world.trees().stream().filter(t->t.root==root.asLong()).findFirst().orElseThrow();
     check(form+" exact planned blocks and original genome recorded",tree.genome.equals(genome)&&tree.leaves.size()+tree.logs.size()==expected.blocks().size());
     check(form+" plan equals every actual world block",expected.blocks().entrySet().stream().allMatch(e->{var p=e.getKey();return level.getBlockState(root.offset(p.x(),p.y(),p.z())).is(Port.block(species.palette().get(e.getValue().name().toLowerCase(Locale.ROOT))));}));
     var leaf=BlockPos.of(tree.leaves.iterator().next());check(form+" leaves persist without vanilla decay",level.getBlockState(leaf).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT));
    }
   }
   var species=d.species().get("complicated_trees:oru");var root=new BlockPos(-48,80,0);for(int x=-5;x<=-2;x++)for(int z=-2;z<=2;z++)level.getChunk(x,z);
   level.setBlock(root,Trees.SAPLING.get().defaultBlockState(),2);var genome=Genome.defaults(species);world.plant(root,genome);
   level.getRandom().setSeed(712);long seed=level.getRandom().nextLong();var plan=FantasyShapes.plan(species.shape(),seed);
   var obstruction=plan.blocks().keySet().stream().filter(p->p.y()>4).findFirst().orElseThrow();var blocked=root.offset(obstruction.x(),obstruction.y(),obstruction.z());level.setBlock(blocked,Blocks.CHEST.defaultBlockState(),2);
   level.getRandom().setSeed(712);int count=world.treeCount();check("obstruction rejects whole tree without losing stock",!world.grow(root)&&world.treeCount()==count&&level.getBlockState(root).is(Trees.SAPLING.get())&&world.plantCount()==1);
   check("block entity obstruction preserved",level.getBlockState(blocked).is(Blocks.CHEST)&&level.getBlockEntity(blocked)!=null);
   check("failed plan left no partial structure",plan.blocks().keySet().stream().allMatch(p->{var q=root.offset(p.x(),p.y(),p.z());return q.equals(root)||q.equals(blocked)||level.getBlockState(q).isAir();}));
   var leaf=BlockPos.of(world.trees().iterator().next().leaves.iterator().next());var before=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(leaf).inflate(2)).size();
   Block.dropResources(level.getBlockState(leaf),level,leaf,null,null,new net.minecraft.world.item.ItemStack(Trees.GRAFTER.get()));
   check("fantasy foliage yields genetic grafter stock",level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(leaf).inflate(2)).stream().anyMatch(e->Port.genome(e.getItem())!=null));
   // No chunk preloading here: generation must refuse rather than create/load terrain.
   var far=new BlockPos(100000,80,100000);check("unloaded placement is rejected",!Growth.grow(level,far,genome));
   world.save();check("all 32 fantasy tree records saved",world.treeCount()==32);
  }catch(Throwable t){t.printStackTrace();checks.put("exception: "+t,false);}
  try{var report=new com.google.gson.JsonObject();report.addProperty("target","@TARGET@");report.add("checks",Trees.GSON.toJsonTree(checks));Files.writeString(Path.of("../../../evidence/shapes-server-@TARGET@.json"),Trees.GSON.toJson(report));}catch(Exception e){throw new RuntimeException(e);}finally{level.getServer().halt(false);}
 }
}
