package dev.complicatedtrees;

import com.google.gson.*;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.DeflaterOutputStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/** Server half of the definitions sync: species and crosses packed for recipe viewers on the client. */
public final class TreeSync {
 private static long generation=-1;
 private static byte[] cached;
 private TreeSync(){}
 public static synchronized byte[] payload(){
  var d=Definitions.current();
  if(cached!=null&&generation==d.generation())return cached;
  var root=new JsonObject();var species=new JsonArray();
  for(var s:d.species().values()){
   var o=new JsonObject();o.addProperty("id",s.id());o.addProperty("name",s.name());o.addProperty("sapling",s.sapling());o.addProperty("driver",s.driver());
   o.add("soils",items(s.soils(),12));o.add("logs",items(s.logs(),6));o.add("leaves",items(s.leaves(),6));o.add("conditions",s.growthConditions()==null?new JsonArray():s.growthConditions().deepCopy());species.add(o);
  }
  var breeds=new JsonArray();
  for(var b:d.breeds()){
   var o=new JsonObject();o.addProperty("id",b.id());o.add("first",strings(b.first()));o.add("second",strings(b.second()));
   o.addProperty("result",b.result());o.addProperty("chance",b.chance());o.add("conditions",b.conditions()==null?new JsonArray():b.conditions().deepCopy());breeds.add(o);
  }
  root.add("species",species);root.add("breeds",breeds);
  var bytes=new ByteArrayOutputStream();
  try(var out=new DeflaterOutputStream(bytes)){out.write(root.toString().getBytes(StandardCharsets.UTF_8));}catch(java.io.IOException e){throw new IllegalStateException(e);}
  cached=bytes.toByteArray();generation=d.generation();return cached;
 }
 private static JsonArray strings(List<String> values){var a=new JsonArray();values.forEach(a::add);return a;}
 /** Block selectors (ids or #tags) to the item ids that stand for them, capped so huge tags stay small. */
 private static JsonArray items(List<String> selectors,int max){
  var out=new LinkedHashSet<String>();
  for(String selector:selectors){
   if(out.size()>=max)break;
   if(!selector.startsWith("#")){if(Port.blockExists(selector))add(out,Port.block(selector));continue;}
   var one=List.of(selector);
   for(Block block:BuiltInRegistries.BLOCK){if(out.size()>=max)break;if(Definitions.matches(block.defaultBlockState(),one))add(out,block);}
  }
  var a=new JsonArray();out.forEach(a::add);return a;
 }
 private static void add(Set<String> out,Block block){Item item=block.asItem();if(item!=Items.AIR)out.add(BuiltInRegistries.ITEM.getKey(item).toString());}
}
