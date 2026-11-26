package dev.complicatedtrees;

import com.google.gson.*;
import java.util.*;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;

public final class Definitions extends SimplePreparableReloadListener<JsonObject> {
 public record Allele(String trait,double value,int rank){}
 public record Species(String id,String name,String sapling,List<String> leaves,List<String> logs,List<String> soils,String driver,String feature,FantasyShapes.Config shape,Map<String,String> palette,Map<String,String> defaults,JsonArray growthConditions) {
  public boolean leaf(BlockState state){return matches(state,leaves);}
  public boolean log(BlockState state){return matches(state,logs);}
 }
 public record Breed(String id,List<String> first,List<String> second,String result,double chance,int priority,JsonArray conditions){
  public boolean matches(String a,String b){return first.contains(a)&&second.contains(b)||first.contains(b)&&second.contains(a);}
 }
 public record Snapshot(Map<String,Species> species,Map<String,Allele> alleles,List<Breed> breeds,long generation){
  public int rank(String id){var a=alleles.get(id);return a==null?0:a.rank;}
 }
 private static volatile Snapshot current=new Snapshot(Map.of(),Map.of(),List.of(),0);
 public static Snapshot current(){return current;}
 public static void clear(){current=new Snapshot(Map.of(),Map.of(),List.of(),0);initialized=false;}
 private static boolean initialized;
 public static boolean matches(BlockState state,List<String> selectors){
  for(String value:selectors)if(value.startsWith("#")?state.is(TagKey.create(Registries.BLOCK,Port.id(value.substring(1)))):state.is(Port.block(value)))return true;
  return false;
 }
 @Override protected JsonObject prepare(ResourceManager manager,ProfilerFiller profiler){
  var all=new JsonObject();
  for(String folder:List.of("alleles","species","species_tags","breeding")){
   var files=new JsonObject();String prefix="complicated_trees/"+folder+"/";
   manager.listResources(prefix.substring(0,prefix.length()-1),id->id.getPath().endsWith(".json")).forEach((id,res)->{
    try(var reader=res.openAsReader()){
     String key=id.getNamespace()+":"+id.getPath().substring(prefix.length(),id.getPath().length()-5);
     files.add(key,JsonParser.parseReader(reader));
    }catch(Exception e){throw new IllegalArgumentException("Invalid tree resource "+id,e);}
   });
   if(folder.equals("species_tags"))manager.listResourceStacks(prefix.substring(0,prefix.length()-1),id->id.getPath().endsWith(".json")).forEach((id,stack)->{
    var values=new LinkedHashSet<String>();for(var resource:stack)try(var reader=resource.openAsReader()){var tag=JsonParser.parseReader(reader).getAsJsonObject();if(tag.has("replace")&&tag.get("replace").getAsBoolean())values.clear();values.addAll(strings(tag.getAsJsonArray("values")));}catch(Exception e){throw new IllegalArgumentException("Invalid species tag "+id,e);}
    var tag=new JsonObject();tag.add("values",Trees.GSON.toJsonTree(values));String key=id.getNamespace()+":"+id.getPath().substring(prefix.length(),id.getPath().length()-5);files.add(key,tag);
   });all.add(folder,files);
  }return all;
 }
 @Override protected void apply(JsonObject all,ResourceManager manager,ProfilerFiller profiler){
  try{var next=validate(all,current.generation+1);current=next;initialized=true;Trees.LOG.info("Loaded {} tree species, {} crosses, generation {}",next.species.size(),next.breeds.size(),next.generation);}
  catch(RuntimeException e){Trees.LOG.error("Tree definitions rejected; retaining last complete snapshot",e);if(!initialized)throw e;}
 }
 public static Snapshot validate(JsonObject all,long generation){
  var alleles=new TreeMap<String,Allele>();var species=new TreeMap<String,Species>();var disabled=new HashSet<String>();
  for(var entry:all.getAsJsonObject("alleles").entrySet()){
   var o=entry.getValue().getAsJsonObject();String trait=text(o,"trait","");
   if(!Set.of("complicated_trees:fertility","complicated_trees:maturation").contains(trait))throw new IllegalArgumentException(entry.getKey()+": unsupported trait "+trait);
   double value=o.get("value").getAsDouble();if(!Double.isFinite(value)||value<=0||value>100)throw new IllegalArgumentException("Allele value outside (0,100]: "+entry.getKey());
   alleles.put(entry.getKey(),new Allele(trait,value,integer(o,"dominance",0)));
  }
  for(var entry:all.getAsJsonObject("species").entrySet()){
   var o=entry.getValue().getAsJsonObject();String id=entry.getKey();checkVersion(o,id);
   if(o.has("requires_mods")&&strings(o.getAsJsonArray("requires_mods")).stream().anyMatch(m->!Port.modLoaded(m))){disabled.add(id);continue;}
   String sapling=text(o,"source_sapling","");if(!Port.itemExists(sapling))throw new IllegalArgumentException(id+": unknown sapling "+sapling);
   var recognition=o.getAsJsonObject("recognition");var leaves=strings(recognition.getAsJsonArray("leaves"));var logs=strings(recognition.getAsJsonArray("logs"));
   if(leaves.isEmpty()||logs.isEmpty())throw new IllegalArgumentException(id+": leaves and logs are required");
   for(String b:java.util.stream.Stream.concat(leaves.stream(),logs.stream()).toList())if(!b.startsWith("#")&&!Port.blockExists(b))throw new IllegalArgumentException(id+": unknown block "+b);
   var growth=o.getAsJsonObject("growth");String driver=text(growth,"type","");
   if(!Set.of("complicated_trees:configured_feature","complicated_trees:native_sapling","complicated_trees:fantastical").contains(driver))throw new IllegalArgumentException(id+": unsupported growth driver "+driver);
   String feature=text(growth,"feature","");if(driver.endsWith("configured_feature")&&feature.isEmpty())throw new IllegalArgumentException(id+": configured feature is required");
   FantasyShapes.Config shape=null;var palette=new TreeMap<String,String>();
   if(driver.equals("complicated_trees:fantastical")){
    String form=text(growth,"form","");if(!form.startsWith("complicated_trees:"))throw new IllegalArgumentException(id+": unknown shape namespace");form=form.substring("complicated_trees:".length());
    var base=FantasyShapes.defaults(form);var p=growth.has("parameters")?growth.getAsJsonObject("parameters"):new JsonObject();
    for(String key:p.keySet())if(!Set.of("min_height","max_height","min_spread","max_spread","min_branches","max_branches","density","irregularity").contains(key))throw new IllegalArgumentException(id+": unknown shape parameter "+key);
    shape=new FantasyShapes.Config(form,integer(p,"min_height",base.minHeight()),integer(p,"max_height",base.maxHeight()),integer(p,"min_spread",base.minSpread()),integer(p,"max_spread",base.maxSpread()),integer(p,"min_branches",base.minBranches()),integer(p,"max_branches",base.maxBranches()),p.has("density")?p.get("density").getAsDouble():base.density(),p.has("irregularity")?p.get("irregularity").getAsDouble():base.irregularity());
    var raw=growth.getAsJsonObject("palette");if(raw==null)throw new IllegalArgumentException(id+": shape palette required");
    for(var material:FantasyShapes.Material.values()){
     String key=material.name().toLowerCase(Locale.ROOT),block=text(raw,key,"");if(!Port.blockExists(block)||block.equals("minecraft:air"))throw new IllegalArgumentException(id+": invalid palette "+key);
     if(!matches(Port.block(block).defaultBlockState(),material==FantasyShapes.Material.LEAF?leaves:logs))throw new IllegalArgumentException(id+": palette block is missing from recognition: "+block);palette.put(key,block);
    }
   }
   var genes=new TreeMap<String,String>();genes.put("complicated_trees:fertility","complicated_trees:normal_fertility");genes.put("complicated_trees:maturation","complicated_trees:normal_maturation");
   if(o.has("default_genes"))o.getAsJsonObject("default_genes").entrySet().forEach(e->genes.put(e.getKey(),e.getValue().getAsString()));
   genes.forEach((k,v)->{if(!alleles.containsKey(v)||!alleles.get(v).trait.equals(k))throw new IllegalArgumentException(id+": invalid allele "+k+" = "+v);});
   var name=o.get("display_name");String display=name==null?id:name.isJsonPrimitive()?name.getAsString():text(name.getAsJsonObject(),"translate",id);
   var soils=o.has("soils")?strings(o.getAsJsonArray("soils")):List.of("#minecraft:dirt","minecraft:grass_block","minecraft:podzol","minecraft:mycelium","minecraft:moss_block","minecraft:farmland");
   for(String soil:soils)if(!soil.startsWith("#")&&!Port.blockExists(soil))throw new IllegalArgumentException(id+": unknown soil "+soil);
   if(soils.isEmpty())throw new IllegalArgumentException(id+": at least one soil is required");
   var growthConditions=o.has("growth_conditions")?o.getAsJsonArray("growth_conditions"):new JsonArray();
   for(var c:growthConditions)checkGrowthCondition(id,c.getAsJsonObject());
   species.put(id,new Species(id,display,sapling,leaves,logs,soils,driver,feature,shape,Map.copyOf(palette),Map.copyOf(genes),growthConditions));
  }
  var tags=new TreeMap<String,List<String>>();var rawTags=all.getAsJsonObject("species_tags");
  for(var e:rawTags.entrySet())resolveTag(e.getKey(),rawTags,tags,new HashSet<>());
  for(var tag:tags.values())for(String id:tag)if(!species.containsKey(id)&&!disabled.contains(id))throw new IllegalArgumentException("Unknown species in tag: "+id);
  var breeds=new ArrayList<Breed>();
  for(var e:all.getAsJsonObject("breeding").entrySet()){
   var o=e.getValue().getAsJsonObject();checkVersion(o,e.getKey());var p=o.getAsJsonArray("parents");if(p.size()!=2)throw new IllegalArgumentException(e.getKey()+": two parents required");
   List<String> a=selector(p.get(0),tags),b=selector(p.get(1),tags);String result=text(o,"result","");
   if(disabled.contains(result)||a.stream().anyMatch(disabled::contains)||b.stream().anyMatch(disabled::contains)){Trees.LOG.info("Skipping optional tree cross {}",e.getKey());continue;}
   if(!species.containsKey(result)||java.util.stream.Stream.concat(a.stream(),b.stream()).anyMatch(x->!species.containsKey(x)))throw new IllegalArgumentException(e.getKey()+": unknown parent/result species");
   double chance=o.get("chance").getAsDouble();if(!Double.isFinite(chance)||chance<0||chance>1)throw new IllegalArgumentException(e.getKey()+": chance outside [0,1]");
   var conditions=o.has("conditions")?o.getAsJsonArray("conditions"):new JsonArray();
   for(var c:conditions)checkCondition(e.getKey(),c.getAsJsonObject());
   breeds.add(new Breed(e.getKey(),a,b,result,chance,integer(o,"priority",0),conditions));
  }
  var totals=new HashMap<String,Double>();
  for(var r:breeds)for(String a:new HashSet<>(r.first))for(String b:new HashSet<>(r.second)){
   String pair=a.compareTo(b)<0?a+"|"+b:b+"|"+a;String k=pair+"|"+r.priority;
   // A rule with overlapping tag selectors must count only once per unordered pair.
   String unique=k+"|"+r.id;if(totals.containsKey(unique))continue;totals.put(unique,0d);
   double sum=totals.merge(k,r.chance,Double::sum);if(sum>1.000000001)throw new IllegalArgumentException("Overlapping breeding chances exceed 1 for "+pair);
  }
  breeds.sort(Comparator.comparingInt(Breed::priority).reversed().thenComparing(Breed::id));
  if(species.isEmpty())throw new IllegalArgumentException("At least one tree species is required");
  return new Snapshot(Collections.unmodifiableMap(species),Collections.unmodifiableMap(alleles),List.copyOf(breeds),generation);
 }
 static final Map<String,Set<String>> CONDITION_VALUES=Map.of("time",Set.of("day","night"),"weather",Set.of("clear","rain","thunder"));
 /** Vanilla moon phase names, in phase index order (0 is full, 4 is new). */
 public static final List<String> MOON_PHASES=List.of("full_moon","waning_gibbous","third_quarter","waning_crescent","new_moon","waxing_crescent","first_quarter","waxing_gibbous");
 public static final int DEFAULT_BEE_RADIUS=8,MAX_BEE_RADIUS=32;
 /** Phase index for a name; "full" and "new" are kept as short forms. -1 when unknown. */
 public static int moonPhase(String name){return switch(name){case "full"->0;case "new"->4;default->MOON_PHASES.indexOf(name);};}
 /** The phases a moon_phase condition accepts: "value" (one phase) and/or "phases" (a list). */
 public static Set<Integer> moonPhases(JsonObject c){
  var out=new TreeSet<Integer>();
  if(c.has("value"))out.add(moonPhase(c.get("value").getAsString()));
  if(c.has("phases"))for(var e:c.getAsJsonArray("phases"))out.add(moonPhase(e.getAsString()));
  return out;
 }
 /** bees_nearby: "count" (or the older "value" string), at least 1. */
 public static int beeCount(JsonObject c){return c.has("count")?c.get("count").getAsInt():Integer.parseInt(text(c,"value",""));}
 public static int beeRadius(JsonObject c){return integer(c,"radius",DEFAULT_BEE_RADIUS);}
 public static int yMin(JsonObject c){return integer(c,"min",Integer.MIN_VALUE);}
 public static int yMax(JsonObject c){return integer(c,"max",Integer.MAX_VALUE);}
 public static void checkCondition(String id,JsonObject c){
  String type=text(c,"type","");
  try{checkConditionFields(id,type,c);}
  catch(IllegalArgumentException e){throw e;}
  catch(RuntimeException e){throw new IllegalArgumentException(id+": malformed "+type+" condition "+c,e);}
 }
 /** Species growth conditions: every cross condition except working_housing, checked at the sapling. */
 public static void checkGrowthCondition(String id,JsonObject c){
  if(text(c,"type","").equals("working_housing"))throw new IllegalArgumentException(id+": working_housing only applies to crosses");
  checkCondition(id,c);
 }
 private static void checkConditionFields(String id,String type,JsonObject c){
  String value=text(c,"value","");
  if(Set.of("biome","biome_tag","dimension","nearby_block","nearby_block_tag","working_housing").contains(type))return;
  if(CONDITION_VALUES.containsKey(type)){if(!CONDITION_VALUES.get(type).contains(value))throw new IllegalArgumentException(id+": "+type+" must be one of "+new TreeSet<>(CONDITION_VALUES.get(type)));return;}
  switch(type){
   case "moon_phase"->{var phases=moonPhases(c);if(phases.isEmpty()||phases.contains(-1))throw new IllegalArgumentException(id+": moon_phase needs \"value\" or \"phases\" from "+MOON_PHASES+" (or full/new)");}
   case "bees_nearby"->{
    int count;try{count=beeCount(c);}catch(NumberFormatException x){count=0;}
    if(count<1)throw new IllegalArgumentException(id+": bees_nearby needs a count of at least 1");
    int r=beeRadius(c);if(r<1||r>MAX_BEE_RADIUS)throw new IllegalArgumentException(id+": bees_nearby radius must be 1 to "+MAX_BEE_RADIUS);
   }
   case "y_range"->{if(!c.has("min")&&!c.has("max"))throw new IllegalArgumentException(id+": y_range needs min, max or both");if(yMin(c)>yMax(c))throw new IllegalArgumentException(id+": y_range min is above max");}
   case "min_y","max_y"->{try{Integer.parseInt(value);}catch(NumberFormatException x){throw new IllegalArgumentException(id+": "+type+" needs a whole number");}}
   default->throw new IllegalArgumentException(id+": unknown condition "+type);
  }
 }
 private static List<String> selector(JsonElement e,Map<String,List<String>> tags){if(e.isJsonPrimitive())return List.of(e.getAsString());String tag=e.getAsJsonObject().get("tag").getAsString();var list=tags.get(tag);if(list==null)throw new IllegalArgumentException("Unknown species tag "+tag);return list;}
 private static List<String> resolveTag(String id,JsonObject raw,Map<String,List<String>> done,Set<String> visiting){
  if(done.containsKey(id))return done.get(id);if(!visiting.add(id)||!raw.has(id))throw new IllegalArgumentException("Missing/cyclic species tag "+id);
  var list=new LinkedHashSet<String>();for(String value:strings(raw.getAsJsonObject(id).getAsJsonArray("values")))if(value.startsWith("#"))list.addAll(resolveTag(value.substring(1),raw,done,visiting));else list.add(value);
  visiting.remove(id);var result=List.copyOf(list);done.put(id,result);return result;
 }
 public static List<String> strings(JsonArray a){var out=new ArrayList<String>();for(var v:a)out.add(v.getAsString());return List.copyOf(out);}
 public static String text(JsonObject o,String k,String fallback){return o.has(k)?o.get(k).getAsString():fallback;}
 private static int integer(JsonObject o,String k,int fallback){return o.has(k)?o.get(k).getAsInt():fallback;}
 private static void checkVersion(JsonObject o,String id){if(integer(o,"schema_version",0)!=1)throw new IllegalArgumentException(id+": unsupported schema_version");}
}
