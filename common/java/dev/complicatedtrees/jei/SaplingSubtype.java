package dev.complicatedtrees.jei;

import dev.complicatedtrees.Port;
import java.util.TreeSet;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.world.item.ItemStack;

/** Tells JEI genetic saplings apart by their species gene, so a lookup on one species shows only its own pages. */
final class SaplingSubtype implements ISubtypeInterpreter<ItemStack> {
 @Override public Object getSubtypeData(ItemStack stack,UidContext context){
  var genome=Port.genome(stack);if(genome==null)return null;
  var alleles=genome.genes().get("complicated_trees:species");if(alleles==null||alleles.isEmpty())return null;
  return String.join("|",new TreeSet<>(alleles));
 }
 /** Required by the older JEI APIs (1.20.1, 1.21.1); newer ones drop it. */
 public String getLegacyStringSubtypeInfo(ItemStack stack,UidContext context){Object data=getSubtypeData(stack,context);return data==null?"":data.toString();}
}
