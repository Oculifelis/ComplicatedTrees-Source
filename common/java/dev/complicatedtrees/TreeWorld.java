package dev.complicatedtrees;

import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.*;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.TagKey;
import com.accbdd.complicated_bees.block.entity.BaseBeeHousing;
import com.accbdd.complicated_bees.item.QueenItem;
import com.accbdd.complicated_bees.bees.GeneticHelper;
import com.accbdd.complicated_bees.bees.gene.GeneTerritory;

public final class TreeWorld {
 private static final Map<ServerLevel,TreeWorld> WORLDS=new IdentityHashMap<>();
 public static TreeWorld of(ServerLevel level){return WORLDS.computeIfAbsent(level,TreeWorld::new);}
 public static void stop(MinecraftServer server){for(var world:new ArrayList<>(WORLDS.values()))if(world.level.getServer()==server)world.save();WORLDS.keySet().removeIf(l->l.getServer()==server);Definitions.clear();}
 public static final class Tree {
  public final String id;public final long root;public final Genome genome;public final Set<Long> leaves,logs;
  Tree(String id,long root,Genome genome,Set<Long> leaves,Set<Long> logs){this.id=id;this.root=root;this.genome=genome;this.leaves=leaves;this.logs=logs;}
 }
 public record Plant(long pos,Genome genome,long ready){}
 public record Pollinated(Genome child,String donor,long generation){}
 public record Pollen(String donor,Genome genome,long expires){}
 public final ServerLevel level;
 private final Path file;
 private final Map<String,Tree> trees=new LinkedHashMap<>();
 private final Map<Long,String> owners=new HashMap<>();
 private final ArrayDeque<Long> verifyQueue=new ArrayDeque<>();
 private final Map<Long,Set<String>> chunks=new HashMap<>();
 private final Map<Long,Plant> plants=new LinkedHashMap<>();
 private final PriorityQueue<Plant> growing=new PriorityQueue<>(Comparator.comparingLong(Plant::ready));
 private final Map<Long,Pollinated> pollinated=new HashMap<>();
 private final Map<Long,Pollen> pollen=new HashMap<>();
 private final Set<Long> claimed=new HashSet<>();
 private final Set<Long> invalidated=new HashSet<>();
 private boolean dirty;private int work;
 private TreeWorld(ServerLevel level){
  this.level=level;String dimension=level.dimension().location().toString();
  String name=Base64.getUrlEncoder().withoutPadding().encodeToString(dimension.getBytes(StandardCharsets.UTF_8));
  file=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/complicated_trees/"+name+".json");load();
 }
 public boolean owned(BlockPos pos){return owners.containsKey(pos.asLong());}
 public int treeCount(){return trees.size();}
 public int plantCount(){return plants.size();}
 public int pollinatedCount(){return pollinated.size();}
 public Optional<Genome> offspringAt(BlockPos pos){return Optional.ofNullable(pollinated.get(pos.asLong())).map(Pollinated::child);}
 public Collection<Tree> trees(){return Collections.unmodifiableCollection(trees.values());}
 public void plant(BlockPos pos,Genome g){
  double factor=g.value("complicated_trees:maturation",Definitions.current(),1);
  var p=new Plant(pos.asLong(),g,level.getGameTime()+(long)(Port.growthTicks()*factor));claimed.remove(p.pos);invalidated.remove(p.pos);plants.put(p.pos,p);growing.add(p);dirty=true;
 }
 public void grown(BlockPos pos,Genome g,Set<Long> leaves,Set<Long> logs){
  plants.remove(pos.asLong());var tree=new Tree(UUID.randomUUID().toString(),pos.asLong(),g,new LinkedHashSet<>(leaves),new LinkedHashSet<>(logs));add(tree);dirty=true;
 }
 private void add(Tree tree){
  trees.put(tree.id,tree);
  for(long p:java.util.stream.Stream.concat(tree.leaves.stream(),tree.logs.stream()).toList()){
   owners.put(p,tree.id);verifyQueue.add(p);BlockPos pos=BlockPos.of(p);chunks.computeIfAbsent(chunk(pos),k->new LinkedHashSet<>()).add(tree.id);
  }
 }
 private static long chunk(BlockPos p){return chunk(p.getX()>>4,p.getZ()>>4);}
 private static long chunk(int x,int z){return ((long)x&0xffffffffL)|(((long)z&0xffffffffL)<<32);}
 public static void changed(net.minecraft.world.level.Level level,BlockPos pos,BlockState state){
  if(Growth.active()||!(level instanceof ServerLevel server))return;var w=WORLDS.get(server);if(w==null)return;long key=pos.asLong();var t=w.trees.get(w.owners.get(key));
  if(w.plants.containsKey(key)){if(state.is(Trees.SAPLING.get()))w.invalidated.remove(key);else w.invalidated.add(key);}
  if(t!=null){var s=Definitions.current().species().get(t.genome.species(Definitions.current()));if(state.isAir()||s!=null&&!s.leaf(state)&&!s.log(state))w.invalidated.add(key);}
 }
 private void invalidate(){for(long key:invalidated){var t=trees.get(owners.remove(key));if(t!=null){t.leaves.remove(key);t.logs.remove(key);}plants.remove(key);claimed.remove(key);pollinated.remove(key);dirty=true;}invalidated.clear();}
 public boolean grow(BlockPos pos){var p=plants.get(pos.asLong());return p!=null&&Growth.grow(level,pos,p.genome);}
 public void tick(){
  invalidate();work=0;long time=level.getGameTime();
  if(time%20==0){
   for(int i=0;i<8&&!growing.isEmpty()&&growing.peek().ready<=time;i++){
    var p=growing.poll();if(plants.get(p.pos)!=p)continue;var pos=BlockPos.of(p.pos);
    if(level.hasChunkAt(pos)&&!level.getBlockState(pos).is(Trees.SAPLING.get())){plants.remove(p.pos);dirty=true;continue;}
    var species=Definitions.current().species().get(p.genome.species(Definitions.current()));
    if(species!=null&&level.hasChunkAt(pos)&&!Definitions.matches(level.getBlockState(pos.below()),species.soils())){Block.dropResources(level.getBlockState(pos),level,pos);level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);continue;}
    // Species growth_conditions are checked at the sapling itself; a failing sapling waits and tries again.
    if(!level.hasChunkAt(pos)||level.getMaxLocalRawBrightness(pos)<9||species!=null&&!conditions(species.growthConditions(),pos,pos)||!grow(pos)){
     var next=new Plant(p.pos,p.genome,time+Port.growthTicks());plants.put(p.pos,next);growing.add(next);
    }
   }
   pollen.values().removeIf(p->p.expires<time);
   // Particles are sent only near loaded marked leaves, with a hard per-level cap.
   int count=0;for(long key:pollinated.keySet())if(count++<32){var p=BlockPos.of(key);if(level.hasChunkAt(p))level.sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX()+.5,p.getY()+.7,p.getZ()+.5,1,.2,.2,.2,0);}
  }
  if(time%200==0){cleanup();if(dirty)save();}
 }
 private void cleanup(){
  int budget=Math.min(512,verifyQueue.size());
  while(!verifyQueue.isEmpty()&&budget-->0){long key=verifyQueue.remove();var p=BlockPos.of(key);var t=trees.get(owners.get(key));if(t==null)continue;
   var s=Definitions.current().species().get(t.genome.species(Definitions.current()));
   if(level.hasChunkAt(p)&&s!=null&&!s.leaf(level.getBlockState(p))&&!s.log(level.getBlockState(p))){t.leaves.remove(key);t.logs.remove(key);pollinated.remove(key);claimed.remove(key);owners.remove(key);dirty=true;}else verifyQueue.add(key);
  }
  claimed.removeIf(k->!owners.containsKey(k)&&!plants.containsKey(k));
  trees.values().removeIf(t->t.leaves.isEmpty()&&t.logs.isEmpty());
  chunks.values().forEach(set->set.removeIf(id->!trees.containsKey(id)));
 }
 public String description(Genome g){
  var d=Definitions.current();String id=g.species(d);var s=d.species().get(id);
  return (s==null?"Dormant species: ":"Species: ")+id+" | fertility "+g.value("complicated_trees:fertility",d,1)+" | maturation "+g.value("complicated_trees:maturation",d,1)+" | shape: "+(s==null?"unavailable":s.shape()==null?"native":s.shape().form()+"; seeded variants")+" | "+g.genes();
 }
 public boolean describe(net.minecraft.world.entity.player.Player player,BlockPos pos){
  var plant=plants.get(pos.asLong());var tree=trees.get(owners.get(pos.asLong()));
  if(plant==null&&tree==null)return false;var g=plant!=null?plant.genome:tree.genome;String message=description(g);
  var poll=pollinated.get(pos.asLong());if(poll!=null)message+=" | Pollinated offspring: "+poll.child.species(Definitions.current());
  Port.message(player,Component.literal(message));return true;
 }
 public boolean harvest(net.minecraft.world.entity.player.Player player,BlockPos pos,ItemStack tool){
  if(!(player instanceof ServerPlayer server)||!owners.containsKey(pos.asLong())||server.getMainHandItem().getItem()!=Trees.GRAFTER.get())return false;
  return server.gameMode.destroyBlock(pos);
 }
 public static void beeWork(BaseBeeHousing housing){
  if(!(housing.getLevel() instanceof ServerLevel level)||!(housing.getBeeItems().getStackInSlot(0).getItem() instanceof QueenItem)||!housing.isQueenSatisfied())return;
  var world=of(level);if(++world.work>Port.workBudget())return;
  float modifier=1;for(var m:housing.getHousingModifiers())modifier*=m.getTerritoryMod();
  int[] territory=(int[])GeneticHelper.getGeneValue(housing.getBeeItems().getStackInSlot(0),GeneTerritory.ID,true);
  int horizontal=Math.min(64,Math.round(territory[0]*modifier));int vertical=Math.min(64,Math.round(territory[1]*modifier));
  world.pollinate(housing.getBlockPos(),horizontal,vertical);
 }
 public boolean pollinate(BlockPos housing,int horizontal,int vertical){
  long time=level.getGameTime();var ids=new LinkedHashSet<String>();
  for(int x=(housing.getX()-horizontal)>>4;x<=(housing.getX()+horizontal)>>4;x++)for(int z=(housing.getZ()-horizontal)>>4;z<=(housing.getZ()+horizontal)>>4;z++){
   var index=chunks.get(chunk(x,z));if(index!=null)for(String id:index)if(ids.size()<64)ids.add(id);
  }
  var eligible=new ArrayList<Tree>();
  for(String id:ids){var t=trees.get(id);if(t==null||!Definitions.current().species().containsKey(t.genome.species(Definitions.current())))continue;
   if(t.leaves.stream().limit(4096).map(BlockPos::of).anyMatch(p->inRange(p,housing,horizontal,vertical)&&level.hasChunkAt(p)&&Definitions.current().species().get(t.genome.species(Definitions.current())).leaf(level.getBlockState(p))))eligible.add(t);
  }
  if(eligible.isEmpty())return false;
  var sample=pollen.get(housing.asLong());
  if(sample==null||sample.expires<time||!trees.containsKey(sample.donor)){
   var donor=eligible.get(level.getRandom().nextInt(eligible.size()));pollen.put(housing.asLong(),new Pollen(donor.id,donor.genome,time+2400));dirty=true;return false;
  }
  if(eligible.stream().noneMatch(t->t.id.equals(sample.donor))){pollen.remove(housing.asLong());dirty=true;return false;}
  eligible.removeIf(t->t.id.equals(sample.donor));if(eligible.isEmpty()||level.getRandom().nextDouble()>Port.pollinationChance())return false;
  var recipient=eligible.get(level.getRandom().nextInt(eligible.size()));var s=Definitions.current().species().get(recipient.genome.species(Definitions.current()));
  var leaves=recipient.leaves.stream().filter(p->!pollinated.containsKey(p)&&!claimed.contains(p)).map(BlockPos::of).filter(p->inRange(p,housing,horizontal,vertical)&&level.hasChunkAt(p)&&s.leaf(level.getBlockState(p))).limit(128).toList();
  if(leaves.isEmpty()||recipient.leaves.stream().filter(pollinated::containsKey).count()>=64)return false;
  var pos=leaves.get(level.getRandom().nextInt(leaves.size()));String mutation=mutation(sample.genome,recipient.genome,pos,housing);
  var child=Genome.inherit(sample.genome,recipient.genome,Definitions.current(),level.getRandom(),mutation);
  pollinated.put(pos.asLong(),new Pollinated(child,sample.donor,Definitions.current().generation()));pollen.remove(housing.asLong());dirty=true;return true;
 }
 private static boolean inRange(BlockPos a,BlockPos b,int h,int v){return Math.abs(a.getX()-b.getX())<=h&&Math.abs(a.getZ()-b.getZ())<=h&&Math.abs(a.getY()-b.getY())<=v;}
 private String mutation(Genome a,Genome b,BlockPos pos,BlockPos housing){
  var d=Definitions.current();double roll=level.getRandom().nextDouble();Integer priority=null;
  for(var rule:d.breeds())if(rule.matches(a.species(d),b.species(d))&&conditions(rule.conditions(),pos,housing)){
   if(priority==null)priority=rule.priority();if(priority!=rule.priority())break;
   if(roll<rule.chance())return rule.result();roll-=rule.chance();
  }return "";
 }
 public boolean conditions(JsonArray conditions,BlockPos pos,BlockPos housing){
  for(var element:conditions){var c=element.getAsJsonObject();String type=c.get("type").getAsString();String value=Definitions.text(c,"value","");
   boolean pass=switch(type){
    case "working_housing"->true;
    case "dimension"->level.dimension().location().toString().equals(value);
    case "biome"->level.getBiome(pos).is(Port.id(value));
    case "biome_tag"->level.getBiome(pos).is(TagKey.create(Registries.BIOME,Port.id(value)));
    case "nearby_block","nearby_block_tag"->{boolean found=false;for(var p:BlockPos.betweenClosed(housing.offset(-2,-2,-2),housing.offset(2,2,2)))if(level.hasChunkAt(p)&&Definitions.matches(level.getBlockState(p),List.of((type.endsWith("tag")?"#":"")+value))){found=true;break;}yield found;}
    case "moon_phase"->Definitions.moonPhases(c).contains(Port.moonPhase(level,pos));
    case "time"->Port.night(level)==value.equals("night");
    case "weather"->switch(value){case "thunder"->level.isThundering();case "rain"->level.isRaining();default->!level.isRaining();};
    case "min_y"->pos.getY()>=Integer.parseInt(value);
    case "max_y"->pos.getY()<=Integer.parseInt(value);
    case "y_range"->pos.getY()>=Definitions.yMin(c)&&pos.getY()<=Definitions.yMax(c);
    case "bees_nearby"->{int r=Definitions.beeRadius(c);yield level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(housing.getX()-r,housing.getY()-r,housing.getZ()-r,housing.getX()+r+1,housing.getY()+r+1,housing.getZ()+r+1),e->e.isAlive()&&"minecraft:bee".equals(net.minecraft.world.entity.EntityType.getKey(e.getType()).toString())).size()>=Definitions.beeCount(c);}
    default->false;
   };if(!pass)return false;
  }return true;
 }
 public static List<ItemStack> loot(LootParams.Builder params,List<ItemStack> original){
  var origin=params.getOptionalParameter(LootContextParams.ORIGIN);if(origin==null)return original;var world=WORLDS.get(params.getLevel());if(world==null)return original;
  var pos=BlockPos.containing(origin);long key=pos.asLong();var plant=world.plants.get(key);
  if(plant!=null){if(!HarvestGate.active())return List.of(Port.stock(plant.genome));if(!world.claimed.add(key))return List.of();world.plants.remove(key);world.dirty=true;return List.of(Port.stock(plant.genome));}
  if(!HarvestGate.active())return original;
  var tree=world.trees.get(world.owners.get(key));if(tree==null||!tree.leaves.contains(key)||world.claimed.contains(key))return original;
  var data=Definitions.current();var species=data.species().get(tree.genome.species(data));if(species==null)return original;
  var state=params.getOptionalParameter(LootContextParams.BLOCK_STATE);if(state==null||!species.leaf(state))return original;
  var tool=params.getOptionalParameter(LootContextParams.TOOL);boolean graft=tool!=null&&tool.is(Trees.GRAFTER.get());
  // Silk Touch/shears keep the original leaf item and deliberately drop its genetics.
  if(original.stream().anyMatch(stack->stack.is(state.getBlock().asItem())))return original;
  var result=new ArrayList<ItemStack>();for(var stack:original)if(!stack.is(Port.item(species.sapling())))result.add(stack);
  world.claimed.add(key);var poll=world.pollinated.remove(key);world.dirty=true;
  double fertility=tree.genome.value("complicated_trees:fertility",data,1);
  if(graft||world.level.getRandom().nextDouble()<Math.min(1,.05*fertility))result.add(Port.stock(poll==null?tree.genome:poll.child));
  return result;
 }
 public void save(){
  invalidate();
  if(!dirty&&Files.exists(file))return;
  var o=new JsonObject();o.addProperty("format",1);var stocks=new JsonArray();for(var p:plants.values()){var j=new JsonObject();j.addProperty("pos",p.pos);j.add("genome",p.genome.json());j.addProperty("remaining",Math.max(0,p.ready-level.getGameTime()));stocks.add(j);}o.add("plants",stocks);
  var records=new JsonArray();for(var t:trees.values()){var j=new JsonObject();j.addProperty("id",t.id);j.addProperty("root",t.root);j.add("genome",t.genome.json());j.add("leaves",Trees.GSON.toJsonTree(t.leaves));j.add("logs",Trees.GSON.toJsonTree(t.logs));records.add(j);}o.add("trees",records);
  var marks=new JsonArray();pollinated.forEach((pos,p)->{var j=new JsonObject();j.addProperty("pos",pos);j.add("genome",p.child.json());j.addProperty("donor",p.donor);j.addProperty("generation",p.generation);marks.add(j);});o.add("pollinated",marks);
  var samples=new JsonArray();pollen.forEach((pos,p)->{var j=new JsonObject();j.addProperty("pos",pos);j.add("genome",p.genome.json());j.addProperty("donor",p.donor);j.addProperty("remaining",Math.max(0,p.expires-level.getGameTime()));samples.add(j);});o.add("pollen",samples);o.add("claimed",Trees.GSON.toJsonTree(claimed));
  try{Files.createDirectories(file.getParent());var tmp=file.resolveSibling(file.getFileName()+".tmp");Files.writeString(tmp,Trees.GSON.toJson(o),StandardCharsets.UTF_8);try{Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}dirty=false;}
  catch(Exception e){throw new IllegalStateException("Cannot save tree genetics at "+file,e);}
 }
 private void load(){
  if(!Files.exists(file))return;
  try{var o=JsonParser.parseString(Files.readString(file)).getAsJsonObject();if(o.get("format").getAsInt()!=1)throw new IllegalArgumentException("Unsupported world genetics version");
   for(var e:o.getAsJsonArray("plants")){var j=e.getAsJsonObject();var p=new Plant(j.get("pos").getAsLong(),Genome.parse(j.getAsJsonObject("genome")),level.getGameTime()+j.get("remaining").getAsLong());plants.put(p.pos,p);growing.add(p);}
   for(var e:o.getAsJsonArray("trees")){var j=e.getAsJsonObject();add(new Tree(j.get("id").getAsString(),j.get("root").getAsLong(),Genome.parse(j.getAsJsonObject("genome")),longs(j.getAsJsonArray("leaves")),longs(j.getAsJsonArray("logs"))));}
   for(var e:o.getAsJsonArray("pollinated")){var j=e.getAsJsonObject();pollinated.put(j.get("pos").getAsLong(),new Pollinated(Genome.parse(j.getAsJsonObject("genome")),j.get("donor").getAsString(),j.get("generation").getAsLong()));}
   for(var e:o.getAsJsonArray("pollen")){var j=e.getAsJsonObject();pollen.put(j.get("pos").getAsLong(),new Pollen(j.get("donor").getAsString(),Genome.parse(j.getAsJsonObject("genome")),level.getGameTime()+j.get("remaining").getAsLong()));}
   claimed.addAll(longs(o.getAsJsonArray("claimed")));
  }catch(Exception e){throw new IllegalStateException("Tree genetics cannot be read; preserving original file "+file,e);}
 }
 private static Set<Long> longs(JsonArray a){var set=new LinkedHashSet<Long>();for(var n:a)set.add(n.getAsLong());return set;}
}
