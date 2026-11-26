package dev.complicatedtrees;

import com.google.gson.*;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.InflaterInputStream;
import net.minecraft.world.item.ItemStack;

/** Client copy of the server's tree species and crosses, filled by the definitions payload. */
public final class ClientTrees {
 public record SpeciesView(String id,String name,String sapling,String driver,List<String> soils,List<String> logs,List<String> leaves,List<Condition> conditions){}
 /** One condition as the datapack wrote it; json keeps fields beyond value (phases, min, max, count, radius). */
 public record Condition(String type,String value,JsonObject json){}
 public record BreedView(String id,List<String> first,List<String> second,String result,double chance,List<Condition> conditions){}
 private static volatile Map<String,SpeciesView> species=Map.of();
 private static volatile List<BreedView> breeds=List.of();
 /** Set by the recipe viewer plugin when it is present; run after every payload. */
 public static volatile Runnable listener;
 private ClientTrees(){}
 public static Map<String,SpeciesView> species(){return species;}
 public static List<BreedView> breeds(){return breeds;}
 public static void accept(byte[] data){
  try(var in=new InflaterInputStream(new ByteArrayInputStream(data))){
   var root=JsonParser.parseString(new String(in.readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject();
   var nextSpecies=new LinkedHashMap<String,SpeciesView>();
   for(var e:root.getAsJsonArray("species")){var o=e.getAsJsonObject();var s=new SpeciesView(text(o,"id"),text(o,"name"),text(o,"sapling"),text(o,"driver"),list(o,"soils"),list(o,"logs"),list(o,"leaves"),conditions(o));nextSpecies.put(s.id(),s);}
   var nextBreeds=new ArrayList<BreedView>();
   for(var e:root.getAsJsonArray("breeds")){
    var o=e.getAsJsonObject();var conditions=new ArrayList<Condition>();
    conditions.addAll(conditions(o));
    nextBreeds.add(new BreedView(text(o,"id"),list(o,"first"),list(o,"second"),text(o,"result"),o.get("chance").getAsDouble(),List.copyOf(conditions)));
   }
   species=Collections.unmodifiableMap(nextSpecies);breeds=List.copyOf(nextBreeds);
   Trees.LOG.info("Received {} tree species and {} crosses from the server",nextSpecies.size(),nextBreeds.size());
  }catch(Exception e){Trees.LOG.warn("Could not read tree definitions from the server",e);return;}
  var l=listener;if(l!=null)try{l.run();}catch(RuntimeException e){Trees.LOG.warn("Recipe viewer refresh failed",e);}
 }
 public static ItemStack stack(String item){return Port.itemExists(item)?new ItemStack(Port.item(item)):ItemStack.EMPTY;}
 public static List<ItemStack> stacks(List<String> items){var out=new ArrayList<ItemStack>();for(String i:items){var s=stack(i);if(!s.isEmpty())out.add(s);}return out;}
 /** The planting stock a player handles for this species: a genetic sapling carrying its species gene and name. */
 public static ItemStack genetic(String speciesId){return Port.stock(new Genome(Map.of("complicated_trees:species",List.of(speciesId,speciesId)),true));}
 public static List<ItemStack> saplings(List<String> speciesIds){var out=new ArrayList<ItemStack>();for(String id:speciesIds)if(species.containsKey(id))out.add(genetic(id));return out;}
 private static String text(JsonObject o,String key){var e=o.get(key);return e==null||e.isJsonNull()?"":e.getAsString();}
 private static List<Condition> conditions(JsonObject o){var out=new ArrayList<Condition>();var a=o.getAsJsonArray("conditions");if(a!=null)for(var e:a){var co=e.getAsJsonObject();out.add(new Condition(text(co,"type"),text(co,"value"),co));}return List.copyOf(out);}
 private static List<String> list(JsonObject o,String key){var out=new ArrayList<String>();var a=o.getAsJsonArray(key);if(a!=null)for(var e:a)out.add(e.getAsString());return List.copyOf(out);}
}
