package dev.complicatedtrees.jei;

import dev.complicatedtrees.ClientTrees;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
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

/** Two parent saplings, the chance, and the sapling the cross can give, each named under its slot, with the conditions underneath. */
final class BreedingCategory implements IRecipeCategory<ClientTrees.BreedView> {
 private static final int WIDTH=150,HEIGHT=68,NAME_W=46;
 private final IDrawable icon,plus,arrow;
 BreedingCategory(IGuiHelper gui){icon=gui.createDrawableItemStack(new ItemStack(Items.OAK_SAPLING));plus=gui.getRecipePlusSign();arrow=gui.getRecipeArrow();}
 @Override public @RT@<ClientTrees.BreedView> getRecipeType(){return TreesJei.BREEDING;}
 @Override public Component getTitle(){return Component.translatable("jei.complicated_trees.breeding");}
 @Override public IDrawable getIcon(){return icon;}
 @Override public int getWidth(){return WIDTH;}
 @Override public int getHeight(){return HEIGHT;}
 @Override public void setRecipe(IRecipeLayoutBuilder builder,ClientTrees.BreedView r,IFocusGroup focuses){
  builder.addSlot(RecipeIngredientRole.INPUT,13,13).addItemStacks(ClientTrees.saplings(r.first())).setStandardSlotBackground();
  builder.addSlot(RecipeIngredientRole.INPUT,60,13).addItemStacks(ClientTrees.saplings(r.second())).setStandardSlotBackground();
  builder.addSlot(RecipeIngredientRole.OUTPUT,116,13).addItemStacks(ClientTrees.saplings(java.util.List.of(r.result()))).setOutputSlotBackground();
 }
 @Override public void draw(ClientTrees.BreedView r,IRecipeSlotsView slots,@GFX@ g,double mouseX,double mouseY){
  plus.draw(g,37,15);arrow.draw(g,82,13);
  var font=Minecraft.getInstance().font;
  String chance=JeiText.chance(r.chance());
  g.@DRAWTEXT@(font,chance,95-font.width(chance)/2,2,0xFF404040,false);
  name(g,font,r.first(),22);name(g,font,r.second(),69);name(g,font,java.util.List.of(r.result()),125);
  int y=49,n=r.conditions().size();
  for(int i=0;i<n&&i<2;i++){
   Component line=i==1&&n>2?Component.translatable("jei.complicated_trees.more",n-1):JeiText.condition(r.conditions().get(i));
   g.@DRAWTEXT@(font,JeiText.fit(line,WIDTH),0,y,0xFF404040,false);y+=10;
  }
 }
 /** The species name centred under a slot, drawn smaller when it would not fit; a slot holding several species names the first and counts the rest. */
 private static void name(@GFX@ g,net.minecraft.client.gui.Font font,java.util.List<String> ids,int centre){
  if(ids.isEmpty())return;
  String more=ids.size()>1?" +"+(ids.size()-1):"";
  var species=JeiText.species(ids.get(0));
  String text=species.getString()+more;
  if(font.width(text)<=NAME_W){g.@DRAWTEXT@(font,text,centre-font.width(text)/2,33,0xFF404040,false);return;}
  float k=0.75f;
  int sp=text.indexOf(' ');
  if(font.width(text)*k>NAME_W&&sp>0&&font.width(text.substring(0,sp))*k<=NAME_W&&font.width(text.substring(sp+1))*k<=NAME_W){
   // two words on two lines, so most two-word names read in full
   small(g,font,text.substring(0,sp),centre,33,k);small(g,font,text.substring(sp+1),centre,40,k);return;
  }
  if(font.width(text)*k>NAME_W)k=0.6f;
  if(font.width(text)*k>NAME_W)text=JeiText.fit(species,(int)(NAME_W/k)-font.width(more))+more;
  small(g,font,text,centre,34,k);
 }
 private static void small(@GFX@ g,net.minecraft.client.gui.Font font,String text,int centre,int y,float k){
  g.pose().@PUSH@();g.pose().scale(k,k@SCALEZ@);
  g.@DRAWTEXT@(font,text,Math.round((centre-font.width(text)*k/2)/k),Math.round(y/k),0xFF404040,false);
  g.pose().@POP@();
 }
 @Override public void getTooltip(ITooltipBuilder tooltip,ClientTrees.BreedView r,IRecipeSlotsView slots,double mouseX,double mouseY){
  boolean overChance=mouseX>=80&&mouseX<=110&&mouseY<12,overText=mouseY>=48;
  if(!(overChance||overText))return;
  tooltip.add(Component.translatable("jei.complicated_trees.chance",JeiText.chance(r.chance())));
  if(r.conditions().isEmpty())tooltip.add(Component.translatable("jei.complicated_trees.anywhere"));
  for(var c:r.conditions())tooltip.add(JeiText.condition(c));
 }
}
