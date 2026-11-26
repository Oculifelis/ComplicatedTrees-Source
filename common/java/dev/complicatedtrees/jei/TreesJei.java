package dev.complicatedtrees.jei;

import dev.complicatedtrees.ClientTrees;
import dev.complicatedtrees.Port;
import dev.complicatedtrees.Trees;
import java.util.*;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.registration.*;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;

/** JEI pages for tree crosses and tree species. Loaded only when JEI is installed. */
@JeiPlugin
public final class TreesJei implements IModPlugin {
 static final @RT@<ClientTrees.BreedView> BREEDING=@RT@.create(Trees.ID,"breeding",ClientTrees.BreedView.class);
 static final @RT@<ClientTrees.SpeciesView> SPECIES=@RT@.create(Trees.ID,"species",ClientTrees.SpeciesView.class);
 private static final Set<String> shown=new HashSet<>();
 private static IJeiRuntime runtime;
 private static boolean checked;
 @Override public ResourceLocation getPluginUid(){return Port.id("complicated_trees:jei");}
 @Override public void registerItemSubtypes(ISubtypeRegistration registration){registration.registerSubtypeInterpreter(Trees.STOCK.get(),new SaplingSubtype());}
 @Override public void registerCategories(IRecipeCategoryRegistration registration){
  var gui=registration.getJeiHelpers().getGuiHelper();
  registration.addRecipeCategories(new BreedingCategory(gui),new SpeciesCategory(gui));
 }
 @Override public void registerRecipes(IRecipeRegistration registration){
  synchronized(shown){shown.clear();}
  registration.addRecipes(BREEDING,freshBreeds());
  registration.addRecipes(SPECIES,freshSpecies());
 }
 @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration){
  registration.addRecipeCatalyst(Trees.STOCK.get(),BREEDING,SPECIES);
  registration.addRecipeCatalyst(Trees.ANALYZER.get(),BREEDING,SPECIES);
 }
 @Override public void onRuntimeAvailable(IJeiRuntime jei){runtime=jei;ClientTrees.listener=TreesJei::push;push();}
 @Override public void onRuntimeUnavailable(){runtime=null;}
 /** Adds whatever arrived from the server since JEI last registered recipes. */
 static void push(){
  var jei=runtime;if(jei==null)return;
  var breeds=freshBreeds();var species=freshSpecies();
  if(!breeds.isEmpty())jei.getRecipeManager().addRecipes(BREEDING,breeds);
  if(!species.isEmpty())jei.getRecipeManager().addRecipes(SPECIES,species);
  if(!checked&&Boolean.getBoolean("trees.qa.client")&&!ClientTrees.species().isEmpty()){checked=true;subtypeCheck(jei,ClientTrees.species().values().iterator().next().id());}
 }
 /** Client check only: a lookup on one species' sapling should find that species' page alone. */
 private static void subtypeCheck(IJeiRuntime jei,String id){
  var focus=jei.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.INPUT,VanillaTypes.ITEM_STACK,ClientTrees.genetic(id));
  long pages=jei.getRecipeManager().createRecipeLookup(SPECIES).limitFocus(List.of(focus)).get().count();
  Trees.LOG.info("JEI subtype check: {} sapling finds {} species pages",id,pages);
 }
 private static List<ClientTrees.BreedView> freshBreeds(){synchronized(shown){var out=new ArrayList<ClientTrees.BreedView>();for(var b:ClientTrees.breeds())if(!ClientTrees.saplings(b.first()).isEmpty()&&shown.add("b:"+b.id()))out.add(b);return out;}}
 private static List<ClientTrees.SpeciesView> freshSpecies(){synchronized(shown){var out=new ArrayList<ClientTrees.SpeciesView>();for(var s:ClientTrees.species().values())if(!ClientTrees.stack(s.sapling()).isEmpty()&&shown.add("s:"+s.id()))out.add(s);return out;}}
}
