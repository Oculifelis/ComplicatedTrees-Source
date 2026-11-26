package dev.complicatedtrees;

import com.google.gson.*;
import java.util.*;
import net.minecraft.util.RandomSource;

/** Stable IDs and two independently inherited alleles; no numeric registry IDs. */
public record Genome(Map<String,List<String>> genes, boolean analyzed) {
 public Genome {var copy=new TreeMap<String,List<String>>();genes.forEach((k,v)->{if(v.size()!=2)throw new IllegalArgumentException("Diploid gene required: "+k);copy.put(k,List.copyOf(v));});genes=Collections.unmodifiableMap(copy);}
 public String expressed(String gene, Definitions.Snapshot data) {
  var pair=genes.get(gene);if(pair==null)return "";
  return pair.stream().sorted(Comparator.<String>comparingInt(a->data.rank(a)).reversed().thenComparing(a->a)).findFirst().orElse("");
 }
 public String species(Definitions.Snapshot d){return expressed("complicated_trees:species",d);}
 public Genome analyze(){return new Genome(genes,true);}
 public JsonObject json(){var o=new JsonObject();o.addProperty("format",1);o.addProperty("analyzed",analyzed);o.add("genes",Trees.GSON.toJsonTree(genes));return o;}
 public static Genome parse(JsonObject o){if(o.get("format").getAsInt()!=1)throw new IllegalArgumentException("Unsupported genome format");var map=new TreeMap<String,List<String>>();o.getAsJsonObject("genes").entrySet().forEach(e->{var a=e.getValue().getAsJsonArray();map.put(e.getKey(),List.of(a.get(0).getAsString(),a.get(1).getAsString()));});return new Genome(map,o.has("analyzed")&&o.get("analyzed").getAsBoolean());}
 public static Genome defaults(Definitions.Species s){var map=new TreeMap<String,List<String>>();s.defaults().forEach((k,v)->map.put(k,List.of(v,v)));map.put("complicated_trees:species",List.of(s.id(),s.id()));return new Genome(map,false);}
 public static Genome inherit(Genome a,Genome b,Definitions.Snapshot d,RandomSource rng,String mutation){
  var map=new TreeMap<String,List<String>>();var keys=new TreeSet<>(a.genes.keySet());keys.addAll(b.genes.keySet());
  for(String k:keys){var x=a.genes.get(k);var y=b.genes.get(k);if(x==null)x=y;if(y==null)y=x;map.put(k,List.of(x.get(rng.nextInt(2)),y.get(rng.nextInt(2))));}
  if(!mutation.isEmpty()){map.put("complicated_trees:species",List.of(mutation,mutation));d.species().get(mutation).defaults().forEach((k,v)->map.putIfAbsent(k,List.of(v,v)));}
  return new Genome(map,false);
 }
 public double value(String gene,Definitions.Snapshot d,double fallback){var a=d.alleles().get(expressed(gene,d));return a==null?fallback:a.value();}
}
