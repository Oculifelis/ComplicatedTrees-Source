package dev.complicatedtrees.jei;

import dev.complicatedtrees.ClientTrees;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class JeiText {
 private JeiText(){}
 static Component condition(ClientTrees.Condition c){
  String v=c.value();var json=c.json();
  switch(c.type()){
   case "moon_phase"->{
    var names=Component.empty();boolean first=true;
    for(int phase:dev.complicatedtrees.Definitions.moonPhases(json)){if(phase<0)continue;if(!first)names.append(", ");names.append(Component.translatable("jei.complicated_trees.value."+dev.complicatedtrees.Definitions.MOON_PHASES.get(phase)));first=false;}
    return Component.translatable("jei.complicated_trees.condition.moon_phase",names);
   }
   case "y_range"->{
    boolean min=json.has("min"),max=json.has("max");
    if(min&&max)return Component.translatable("jei.complicated_trees.condition.y_range",json.get("min").getAsString(),json.get("max").getAsString());
    return Component.translatable("jei.complicated_trees.condition."+(min?"min_y":"max_y"),json.get(min?"min":"max").getAsString());
   }
   case "bees_nearby"->{
    String count=json.has("count")?json.get("count").getAsString():v;
    return Component.translatable("jei.complicated_trees.condition.bees_nearby",count,String.valueOf(dev.complicatedtrees.Definitions.beeRadius(json)));
   }
   default->{}
  }
  Component value=switch(c.type()){
   case "biome"->{int i=v.indexOf(':');yield Component.translatable("biome."+(i<0?"minecraft":v.substring(0,i))+"."+(i<0?v:v.substring(i+1)));}
   case "nearby_block"->{var stack=ClientTrees.stack(v);yield stack.isEmpty()?Component.literal(v):stack.getHoverName();}
   case "biome_tag","nearby_block_tag"->Component.literal("#"+v);
   case "dimension"->Component.literal(v.startsWith("minecraft:")?words(v.substring(10)):v);
   case "time","weather"->Component.translatable("jei.complicated_trees.value."+v);
   default->Component.literal(v);
  };
  return switch(c.type()){
   case "biome","biome_tag","dimension","nearby_block","nearby_block_tag","working_housing","time","weather","min_y","max_y"->Component.translatable("jei.complicated_trees.condition."+c.type(),value);
   default->Component.literal(c.type()+": "+v);
  };
 }
 /** the_nether reads as The Nether. */
 static String words(String id){var out=new StringBuilder();for(String w:id.split("_"))if(!w.isEmpty())out.append(out.length()>0?" ":"").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));return out.toString();}
 static String chance(double chance){double p=chance*100;return String.format(Locale.ROOT,p>=10||p==Math.rint(p)?"%.0f%%":"%.1f%%",p);}
 static Component species(String id){var s=ClientTrees.species().get(id);return s==null?Component.literal(id):Component.translatable(s.name());}
 static String fit(Component text,int width){
  var font=Minecraft.getInstance().font;String s=text.getString();
  if(font.width(s)<=width)return s;
  if(CUT_LOG&&CUT.add(s))com.mojang.logging.LogUtils.getLogger().info("JEI cut name: {}",s); // dev runs only, read by the cut-name count
  while(!s.isEmpty()&&font.width(s+"...")>width)s=s.substring(0,s.length()-1);
  return s+"...";
 }
 private static final boolean CUT_LOG=System.getProperty("jeishot.ns")!=null;
 private static final java.util.Set<String> CUT=new java.util.HashSet<>();
}
