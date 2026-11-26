package dev.complicatedtrees.jei;

import dev.complicatedtrees.ClientTrees;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One tree species: its sapling, the soils it grows on, and the logs and leaves it makes. */
final class SpeciesCategory implements IRecipeCategory<ClientTrees.SpeciesView> {
 private static final int WIDTH=150,HEIGHT=66;
 private final IDrawable icon,arrow;
 SpeciesCategory(IGuiHelper gui){icon=gui.createDrawableItemStack(new ItemStack(Items.OAK_LOG));arrow=gui.getRecipeArrow();}
 @Override public @RT@<ClientTrees.SpeciesView> getRecipeType(){return TreesJei.SPECIES;}
 @Override public Component getTitle(){return Component.translatable("jei.complicated_trees.species");}
 @Override public IDrawable getIcon(){return icon;}
 @Override public int getWidth(){return WIDTH;}
 @Override public int getHeight(){return HEIGHT;}
 @Override public void setRecipe(IRecipeLayoutBuilder builder,ClientTrees.SpeciesView s,IFocusGroup focuses){
  builder.addSlot(RecipeIngredientRole.INPUT,1,15).addItemStack(ClientTrees.genetic(s.id())).setStandardSlotBackground();
  var soils=ClientTrees.stacks(s.soils());
  if(!soils.isEmpty())builder.addSlot(RecipeIngredientRole.INPUT,1,37).addItemStacks(soils).setStandardSlotBackground();
  var logs=ClientTrees.stacks(s.logs());var leaves=ClientTrees.stacks(s.leaves());
  if(!logs.isEmpty())builder.addSlot(RecipeIngredientRole.OUTPUT,60,15).addItemStacks(logs).setOutputSlotBackground();
  if(!leaves.isEmpty())builder.addSlot(RecipeIngredientRole.OUTPUT,86,15).addItemStacks(leaves).setOutputSlotBackground();
 }
 @Override public void draw(ClientTrees.SpeciesView s,IRecipeSlotsView slots,@GFX@ g,double mouseX,double mouseY){
  var font=Minecraft.getInstance().font;
  g.@DRAWTEXT@(font,JeiText.fit(Component.translatable(s.name()),WIDTH),0,1,0xFF404040,false);
  arrow.draw(g,26,15);
  if(!s.soils().isEmpty())g.@DRAWTEXT@(font,JeiText.fit(Component.translatable("jei.complicated_trees.soil"),WIDTH-24),24,38,0xFF404040,false);
  String driver=s.driver().substring(s.driver().indexOf(':')+1);
  String line=Component.translatable("jei.complicated_trees.driver."+driver).getString();int w=WIDTH-24;
  // a line a little too long is drawn smaller rather than cut; only a much longer one still gets "..."
  float k=Math.max(0.75f,Math.min(1f,(float)w/font.width(line)));
  if(font.width(line)*k>w)line=JeiText.fit(Component.literal(line),(int)(w/k));
  g.pose().@PUSH@();g.pose().scale(k,k@SCALEZ@);g.@DRAWTEXT@(font,line,Math.round(24/k),Math.round(47/k),0xFF808080,false);g.pose().@POP@();
  // species growth_conditions, joined on one line
  if(!s.conditions().isEmpty()){var all=Component.empty();boolean first=true;for(var c:s.conditions()){if(!first)all.append(", ");all.append(JeiText.condition(c));first=false;}
   g.@DRAWTEXT@(font,JeiText.fit(Component.translatable("jei.complicated_trees.growth",all),WIDTH),0,57,0xFF808080,false);}
 }
}
