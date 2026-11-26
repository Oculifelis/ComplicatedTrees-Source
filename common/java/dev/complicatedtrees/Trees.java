package dev.complicatedtrees;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Trees {
 public static final String ID="complicated_trees";
 public static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
 public static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(ID);
 public static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,ID);
 public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,ID);
 public static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
 public static final Supplier<GeneticSapling> SAPLING=BLOCKS.register("genetic_sapling",()->new GeneticSapling(Port.blockProperties()));
 public static final Supplier<Item> STOCK=ITEMS.register("genetic_sapling",()->new StockItem(SAPLING.get(),Port.itemProperties("genetic_sapling")));
 public static final Supplier<Item> ANALYZER=ITEMS.register("analyzer",()->new ArboristItem(false,Port.itemProperties("analyzer").stacksTo(1)));
 public static final Supplier<Item> GRAFTER=ITEMS.register("grafter",()->new ArboristItem(true,Port.itemProperties("grafter").stacksTo(1)));
 public static final Supplier<CreativeModeTab> TAB=TABS.register("trees",()->CreativeModeTab.builder().title(Component.translatable("itemGroup.complicated_trees")).icon(()->new ItemStack(ANALYZER.get())).displayItems((p,out)->{out.accept(ANALYZER.get());out.accept(GRAFTER.get());}).build());
 private Trees(){}
}
