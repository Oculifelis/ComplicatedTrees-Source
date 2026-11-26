package dev.complicatedtrees.validation;
import dev.complicatedtrees.*;
import dev.complicatedtrees.Genome;
import com.accbdd.complicated_bees.bees.*;
import com.accbdd.complicated_bees.bees.gene.*;
import com.accbdd.complicated_bees.bees.gene.enums.*;
import com.accbdd.complicated_bees.block.entity.*;
import com.accbdd.complicated_bees.registry.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import java.nio.file.*;
import java.util.*;
public final class ServerChecks {
 private static final List<String> passed=new ArrayList<>(),failed=new ArrayList<>();
 private static int ticks;private static boolean done;
 private static volatile boolean reloadDone;private static volatile Throwable reloadError;
 private static int stage;private static long generation;private static Path broken;
 private static void check(String name,boolean valid){(valid?passed:failed).add(name);System.out.println("TREES_QA "+(valid?"PASS ":"FAIL ")+name);}
 public static void tick(ServerLevel level){
  if(Boolean.getBoolean("trees.qa.shapes")){ShapeServerChecks.tick(level);return;}
  if(Boolean.getBoolean("trees.qa.client")||done||!level.dimension().equals(Level.OVERWORLD))return;ticks++;
  try{
   if(ticks==30){if(Boolean.getBoolean("trees.qa.disk")){disk(level);finish(level);}else{run(level);startReload(level);}}
   else if(stage==1&&reloadDone){check("invalid reload retains complete prior definitions",reloadError==null&&Definitions.current().generation()==generation);Files.delete(broken);stage=2;reloadDone=false;reload(level);}
   else if(stage==2&&reloadDone){check("valid reload publishes one complete new snapshot",reloadError==null&&Definitions.current().generation()==generation+1);check("reload preserves committed offspring",TreeWorld.of(level).pollinatedCount()>0);TreeWorld.of(level).save();finish(level);}
   else if(ticks>1200){failed.add("runtime fixture timeout");finish(level);}
  }catch(Throwable t){t.printStackTrace();failed.add(t.toString());finish(level);}
 }
 private static void run(ServerLevel level)throws Exception {
  var d=Definitions.current();var world=TreeWorld.of(level);
  check("36 bundled species and external datapack species",d.species().size()==37&&d.species().containsKey("qa_orchard:hybrid"));
  check("missing optional mod definitions skipped",!d.species().containsKey("qa_orchard:optional"));
  check("native mutation resources loaded",d.breeds().size()==3);
  var oak=Genome.defaults(d.species().get("complicated_trees:oak"));var birch=Genome.defaults(d.species().get("complicated_trees:birch"));
  var rich=new TreeMap<>(oak.genes());rich.put("complicated_trees:fertility",List.of("complicated_trees:fertile","complicated_trees:fertile"));var parent=new Genome(rich,true);
  var child=Genome.inherit(parent,birch,d,level.getRandom(),"");
  check("each parent contributes one allele",new HashSet<>(child.genes().get("complicated_trees:fertility")).size()==2);
  check("dominance selects fertile allele",child.expressed("complicated_trees:fertility",d).equals("complicated_trees:fertile"));
  check("genome JSON round trip",Genome.parse(child.json()).equals(child));
  var stack=Port.stock(child);check("native item metadata round trip",child.equals(Port.genome(stack)));
  check("different genomes cannot stack",!ItemStack.isSameItemSameComponents(Port.stock(oak),Port.stock(parent)));
  for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)level.getChunk(x,z);
  for(var pos:BlockPos.betweenClosed(new BlockPos(-14,78,-14),new BlockPos(14,103,14)))level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
  for(var pos:BlockPos.betweenClosed(new BlockPos(-14,79,-14),new BlockPos(14,79,14)))level.setBlock(pos,Blocks.GRASS_BLOCK.defaultBlockState(),3);
  BlockPos a=new BlockPos(-5,80,0),b=new BlockPos(5,80,0);
  level.setBlock(a,Trees.SAPLING.get().defaultBlockState(),3);world.plant(a,oak);
  check("real configured feature grows oak",world.grow(a));
  level.setBlock(b,Trees.SAPLING.get().defaultBlockState(),3);world.plant(b,birch);
  check("real configured feature grows birch",world.grow(b));
  check("actual generated leaves are recorded",world.treeCount()==2&&world.trees().stream().allMatch(t->t.leaves.size()>10));
  check("mature tree genomes preserve planting stock",world.trees().stream().anyMatch(t->t.genome.equals(oak))&&world.trees().stream().anyMatch(t->t.genome.equals(birch)));
  BlockPos blocked=new BlockPos(11,80,11);level.setBlock(blocked,Trees.SAPLING.get().defaultBlockState(),3);world.plant(blocked,oak);level.setBlock(blocked.above(),Blocks.BEDROCK.defaultBlockState(),3);
  check("failed growth retains sapling and genome",!world.grow(blocked)&&world.plantCount()==1&&level.getBlockState(blocked).is(Trees.SAPLING.get()));
  var preview=Block.getDrops(Trees.SAPLING.get().defaultBlockState(),level,blocked,null);
  check("loot preview does not consume genetic sapling",world.plantCount()==1&&preview.stream().anyMatch(s->Port.genome(s)!=null));
  var pos=new BlockPos(0,84,4);level.setBlock(pos,BlocksRegistration.APIARY.get().defaultBlockState(),3);var house=(ApiaryBlockEntity)level.getBlockEntity(pos);house.onLoad();
  var species=QaBridge.species(level,"complicated_bees:common");var queen=species.toStack(ItemsRegistration.QUEEN.get());
  var chromosome=GeneticHelper.getChromosome(queen,true).copy();
  chromosome.setGene(GeneActiveTime.ID,new GeneActiveTime(EnumActiveTime.NEVER_SLEEPS,true));
  chromosome.setGene(Port.id("complicated_bees:cave_dwelling"),new GeneBoolean(true,true));chromosome.setGene(Port.id("complicated_bees:weatherproof"),new GeneBoolean(true,true));
  ((GeneTolerant<?>)chromosome.getGene(GeneTemperature.ID)).setTolerance(EnumTolerance.BOTH_5);((GeneTolerant<?>)chromosome.getGene(GeneHumidity.ID)).setTolerance(EnumTolerance.BOTH_5);
  GeneticHelper.setGenome(queen,chromosome);level.setBlock(pos.east().below(),Blocks.GRASS_BLOCK.defaultBlockState(),3);level.setBlock(pos.east(),Blocks.POPPY.defaultBlockState(),3);
  house.getBeeItems().setStackInSlot(0,queen);house.getLogic().setLevel(level);house.getLogic().setQueen(queen);house.getLogic().rebuildFlowerCache();house.getLogic().checkConditions();
  check("native apiary accepts satisfied working queen",house.isQueenSatisfied());
  String effect=String.valueOf(GeneticHelper.getGeneValue(queen,GeneEffect.ID,true));
  for(int i=0;i<BaseBeeHousing.CYCLE_LENGTH*45&&world.pollinatedCount()<1;i++)house.tickServer();
  check("native production callback pollinates real tree",world.pollinatedCount()>0);
  check("pollination leaves bee profession gene intact",effect.equals(String.valueOf(GeneticHelper.getGeneValue(house.getBeeItems().getStackInSlot(0),GeneEffect.ID,true))));
  // Generate a second committed offspring for the fresh-process persistence check.
  for(int i=0;i<400&&world.pollinatedCount()<2;i++)world.pollinate(pos,12,10);
  check("pollinated leaf cap and bounded attempt complete",world.pollinatedCount()>=2&&world.pollinatedCount()<=128);
  var grafter=new ItemStack(Trees.GRAFTER.get());var leaf=world.trees().stream().flatMap(t->t.leaves.stream()).map(BlockPos::of).filter(p->world.offspringAt(p).isPresent()).findFirst().orElseThrow();
  var state=level.getBlockState(leaf);int before=world.pollinatedCount();
  Block.getDrops(state,level,leaf,null,null,grafter);checkOncePreview(before,world.pollinatedCount());
  Block.dropResources(state,level,leaf,null,null,grafter);level.setBlock(leaf,Blocks.AIR.defaultBlockState(),3);
  check("actual grafter loot consumes one pollination",world.pollinatedCount()==before-1);
  var items=level.getEntitiesOfClass(ItemEntity.class,new AABB(-16,78,-16,16,104,16));
  var hybrid=items.stream().map(ItemEntity::getItem).map(Port::genome).filter(Objects::nonNull).filter(g->g.species(d).equals("qa_orchard:hybrid")).findFirst();
  check("external datapack cross produces genetic offspring item",hybrid.isPresent());
  var nativePos=new BlockPos(11,80,-9);level.setBlock(nativePos,Trees.SAPLING.get().defaultBlockState(),3);world.plant(nativePos,hybrid.orElseThrow());
  check("external species grows through native sapling driver",world.grow(nativePos));
  int geneticBefore=level.getEntitiesOfClass(ItemEntity.class,new AABB(-16,78,-16,20,104,16)).stream().map(ItemEntity::getItem).filter(s->Port.genome(s)!=null).mapToInt(ItemStack::getCount).sum();
  Block.dropResources(state,level,leaf,null,null,grafter);
  int geneticAfter=level.getEntitiesOfClass(ItemEntity.class,new AABB(-16,78,-16,20,104,16)).stream().map(ItemEntity::getItem).filter(s->Port.genome(s)!=null).mapToInt(ItemStack::getCount).sum();
  check("repeated harvest cannot duplicate genetic offspring",geneticBefore==geneticAfter);
  Block.dropResources(Trees.SAPLING.get().defaultBlockState(),level,blocked);level.setBlock(blocked,Blocks.AIR.defaultBlockState(),3);
  check("normal stock harvesting removes planting record",world.plantCount()==0);
  conditionChecks(level,world);
  // Keep a fresh individual and a pollinated leaf for an independent server restart.
  BlockPos saved=new BlockPos(11,80,-11);level.setBlock(saved,Trees.SAPLING.get().defaultBlockState(),3);world.plant(saved,parent);world.save();
  check("world state file written",world.treeCount()==3&&world.plantCount()==1);
 }
 private static com.google.gson.JsonArray when(String type,String value){var a=new com.google.gson.JsonArray();var o=new com.google.gson.JsonObject();o.addProperty("type",type);o.addProperty("value",value);a.add(o);return a;}
 private static boolean rejects(String type,String value){try{var o=new com.google.gson.JsonObject();o.addProperty("type",type);o.addProperty("value",value);Definitions.checkCondition("qa",o);return false;}catch(IllegalArgumentException e){return true;}}
 private static com.google.gson.JsonArray cond(String type,String key,com.google.gson.JsonElement v){var a=new com.google.gson.JsonArray();var o=new com.google.gson.JsonObject();o.addProperty("type",type);o.add(key,v);a.add(o);return a;}
 private static com.google.gson.JsonArray phases(String... names){var p=new com.google.gson.JsonArray();for(var n:names)p.add(n);return cond("moon_phase","phases",p);}
 private static com.google.gson.JsonArray range(Integer min,Integer max){var a=new com.google.gson.JsonArray();var o=new com.google.gson.JsonObject();o.addProperty("type","y_range");if(min!=null)o.addProperty("min",min);if(max!=null)o.addProperty("max",max);a.add(o);return a;}
 private static com.google.gson.JsonArray bees(int count,int radius){var a=new com.google.gson.JsonArray();var o=new com.google.gson.JsonObject();o.addProperty("type","bees_nearby");o.addProperty("count",count);o.addProperty("radius",radius);a.add(o);return a;}
 private static boolean rejectsJson(String json){try{Definitions.checkCondition("qa",com.google.gson.JsonParser.parseString(json).getAsJsonObject());return false;}catch(IllegalArgumentException e){return true;}}
 private static void conditionChecks(ServerLevel level,TreeWorld world){
  BlockPos at=new BlockPos(0,80,0),house=new BlockPos(0,79,0);
  check("min_y and max_y bound the cross height",world.conditions(when("min_y","80"),at,house)&&!world.conditions(when("min_y","81"),at,house)&&world.conditions(when("max_y","80"),at,house)&&!world.conditions(when("max_y","79"),at,house));
  check("exactly one of day and night holds",world.conditions(when("time","day"),at,house)!=world.conditions(when("time","night"),at,house));
  boolean clear=world.conditions(when("weather","clear"),at,house),rain=world.conditions(when("weather","rain"),at,house),thunder=world.conditions(when("weather","thunder"),at,house);
  check("weather conditions agree with the level",clear!=rain&&rain==level.isRaining()&&(!thunder||rain));
  check("full and new moon never hold together",!(world.conditions(when("moon_phase","full"),at,house)&&world.conditions(when("moon_phase","new"),at,house)));
  boolean none=!world.conditions(when("bees_nearby","1"),at,house);
  var server=level.getServer();server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),"summon minecraft:bee 0 82 0 {NoAI:1b,Tags:[\"tree_qa_bee\"]}");
  boolean one=world.conditions(when("bees_nearby","1"),at,house)&&!world.conditions(when("bees_nearby","2"),at,house);
  server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),"kill @e[tag=tree_qa_bee]");
  check("bees_nearby counts bees around the housing",none&&one);
  // moon_phase: a "phases" list holds only on its own phases; all eight together always hold.
  int phase=dev.complicatedtrees.Port.moonPhase(level,at);var all=new com.google.gson.JsonArray();for(var n:Definitions.MOON_PHASES)all.add(n);
  boolean others=false;for(int i=0;i<8;i++)if(i!=phase)others|=world.conditions(phases(Definitions.MOON_PHASES.get(i)),at,house);
  check("moon_phase phases match only the current phase",world.conditions(cond("moon_phase","phases",all),at,house)&&world.conditions(phases(Definitions.MOON_PHASES.get(phase)),at,house)&&!others&&world.conditions(when("moon_phase",phase==0?"full":phase==4?"new":Definitions.MOON_PHASES.get(phase)),at,house));
  check("y_range bounds the cross height",world.conditions(range(80,80),at,house)&&world.conditions(range(null,80),at,house)&&world.conditions(range(-64,null),at,house)&&!world.conditions(range(81,null),at,house)&&!world.conditions(range(null,79),at,house));
  server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),"summon minecraft:bee 0 83 0 {NoAI:1b,Tags:[\"tree_qa_bee\"]}");
  boolean near=!world.conditions(bees(1,3),at,house)&&world.conditions(bees(1,4),at,house)&&!world.conditions(bees(2,8),at,house)&&world.conditions(when("bees_nearby","1"),at,house);
  server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),"kill @e[tag=tree_qa_bee]");
  check("bees_nearby count and radius",near);
  check("new condition shapes are validated",rejectsJson("{\"type\":\"moon_phase\",\"phases\":[]}")&&rejectsJson("{\"type\":\"moon_phase\",\"phases\":[\"blue_moon\"]}")&&!rejectsJson("{\"type\":\"moon_phase\",\"phases\":[\"waxing_crescent\",\"full\"]}")&&rejectsJson("{\"type\":\"y_range\"}")&&rejectsJson("{\"type\":\"y_range\",\"min\":10,\"max\":5}")&&!rejectsJson("{\"type\":\"y_range\",\"max\":5}")&&rejectsJson("{\"type\":\"bees_nearby\",\"count\":2,\"radius\":0}")&&rejectsJson("{\"type\":\"bees_nearby\",\"count\":2,\"radius\":33}")&&rejectsJson("{\"type\":\"bees_nearby\",\"radius\":4}")&&!rejectsJson("{\"type\":\"bees_nearby\",\"count\":2,\"radius\":16}"));
  boolean growthRejectsHousing;try{Definitions.checkGrowthCondition("qa",com.google.gson.JsonParser.parseString("{\"type\":\"working_housing\"}").getAsJsonObject());growthRejectsHousing=false;}catch(IllegalArgumentException e){growthRejectsHousing=true;}
  var hybrid=Definitions.current().species().get("qa_orchard:hybrid");
  check("species growth_conditions load and hold at the sapling",growthRejectsHousing&&hybrid!=null&&hybrid.growthConditions().size()==1&&world.conditions(hybrid.growthConditions(),at,at)&&!world.conditions(range(81,null),at,at));
  check("bad condition values are rejected",rejects("moon_phase","half")&&rejects("time","noon")&&rejects("min_y","high")&&rejects("phase_of_venus","1")&&rejects("bees_nearby","0")&&!rejects("weather","thunder")&&!rejects("max_y","-12")&&!rejects("bees_nearby","3"));
 }
 private static void startReload(ServerLevel level)throws Exception {
  generation=Definitions.current().generation();broken=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("datapacks/tree-qa/data/qa_orchard/complicated_trees/breeding/broken.json");
  Files.writeString(broken,"{\"schema_version\":1,\"parents\":[\"complicated_trees:oak\",\"complicated_trees:birch\"],\"result\":\"qa_orchard:hybrid\",\"chance\":2}");stage=1;reload(level);
 }
 private static void reload(ServerLevel level){reloadDone=false;reloadError=null;level.getServer().reloadResources(level.getServer().getPackRepository().getSelectedIds()).whenComplete((v,e)->{reloadError=e;reloadDone=true;});}
 private static boolean previewChecked;
 private static void checkOncePreview(int before,int after){if(!previewChecked){check("loot previews do not consume pollinated leaves",before==after);previewChecked=true;}}
 private static void disk(ServerLevel level){var world=TreeWorld.of(level);check("fresh process restores all three trees",world.treeCount()==3);check("fresh process restores planting genome",world.plantCount()==1);check("fresh process restores committed pollination",world.pollinatedCount()>0);check("restored tree genomes retain original species",world.trees().stream().allMatch(t->Definitions.current().species().containsKey(t.genome.species(Definitions.current()))));}
 private static void finish(ServerLevel level){
  done=true;try{var report=new com.google.gson.JsonObject();report.addProperty("target","@TARGET@");report.addProperty("disk",Boolean.getBoolean("trees.qa.disk"));report.add("passed",Trees.GSON.toJsonTree(passed));report.add("failed",Trees.GSON.toJsonTree(failed));var path=Path.of("../../../evidence/"+(Boolean.getBoolean("trees.qa.disk")?"disk-":"server-")+"@TARGET@.json");Files.createDirectories(path.toAbsolutePath().getParent());Files.writeString(path,Trees.GSON.toJson(report));}catch(Exception e){e.printStackTrace();}level.getServer().halt(false);
 }
}
