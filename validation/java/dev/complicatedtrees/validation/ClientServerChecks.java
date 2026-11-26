package dev.complicatedtrees.validation;
import dev.complicatedtrees.*;
import net.minecraft.commands.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import java.util.*;
import java.nio.file.*;
public final class ClientServerChecks {
 private static final Map<String,Boolean> checks=new LinkedHashMap<>();
 private static BlockPos target;private static int marked;
 public static void register(com.mojang.brigadier.CommandDispatcher<CommandSourceStack> dispatcher){
  dispatcher.register(Commands.literal("treesqa")
   .then(Commands.literal("setup").executes(c->{setup(c.getSource().getPlayerOrException(),c.getSource().getLevel());return 1;}))
   .then(Commands.literal("analyze").executes(c->{var p=c.getSource().getPlayerOrException();var l=p.serverLevel();boolean placed=l.getBlockState(new BlockPos(100,80,100)).is(Trees.SAPLING.get())&&TreeWorld.of(l).plantCount()==1&&p.getMainHandItem().isEmpty();checks.put("normal placement packet creates genetic sapling",placed);System.out.println("QA_PLACEMENT block="+l.getBlockState(new BlockPos(100,80,100))+" plants="+TreeWorld.of(l).plantCount()+" main="+p.getMainHandItem());if(!placed){write(l);return 0;}p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Trees.ANALYZER.get()));p.containerMenu.broadcastChanges();return 1;}))
   .then(Commands.literal("graft").executes(c->{try{prepareGraft(c.getSource().getPlayerOrException());}catch(Exception e){checks.put("fixture: "+e,false);write(c.getSource().getLevel());}return 1;}))
   .then(Commands.literal("gallery").executes(c->{gallery(c.getSource().getPlayerOrException());return 1;}))
   .then(Commands.literal("finish").executes(c->{write(c.getSource().getLevel());return 1;})));
 }
 private static void setup(ServerPlayer player,ServerLevel level){
  for(int x=4;x<=8;x++)for(int z=4;z<=8;z++)level.getChunk(x,z);
  for(var p:BlockPos.betweenClosed(94,79,94,117,105,108))level.setBlock(p,p.getY()==79?Blocks.GRASS_BLOCK.defaultBlockState():Blocks.AIR.defaultBlockState(),2);
  level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(),"tp "+player.getUUID()+" 103.5 80 100.5 90 18");
  player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);player.getInventory().clearContent();QaClientBridge.selectServer(player);
  player.setItemInHand(InteractionHand.MAIN_HAND,Port.stock(Genome.defaults(Definitions.current().species().get("complicated_trees:oak"))));
  player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.BIRCH_SAPLING,2));player.containerMenu.broadcastChanges();
 }
 private static void prepareGraft(ServerPlayer player){
  var level=player.serverLevel();var world=TreeWorld.of(level);
  checks.put("analyzer packet consumes exactly one ordinary sapling",player.getOffhandItem().is(Items.BIRCH_SAPLING)&&player.getOffhandItem().getCount()==1);
  boolean converted=false;for(int i=0;i<player.getInventory().getContainerSize();i++){var g=Port.genome(player.getInventory().getItem(i));if(g!=null&&g.species(Definitions.current()).equals("complicated_trees:birch")&&g.analyzed())converted=true;}
  checks.put("analyzer gives analyzed genetic stock on server",converted);
  if(!world.grow(new BlockPos(100,80,100)))throw new IllegalStateException("Client planted tree did not grow");
  var b=new BlockPos(110,80,100);level.setBlock(b,Trees.SAPLING.get().defaultBlockState(),3);world.plant(b,Genome.defaults(Definitions.current().species().get("complicated_trees:birch")));if(!world.grow(b))throw new IllegalStateException("Client fixture birch failed");
  for(int i=0;i<300&&world.pollinatedCount()==0;i++)world.pollinate(new BlockPos(105,84,100),14,10);
  target=world.trees().stream().flatMap(t->t.leaves.stream()).map(BlockPos::of).filter(p->world.offspringAt(p).isPresent()).findFirst().orElseThrow();marked=world.pollinatedCount();
  BlockPos stand=target.offset(-2,0,0);level.setBlock(stand.below(),Blocks.STONE.defaultBlockState(),3);level.setBlock(stand,Blocks.AIR.defaultBlockState(),3);level.setBlock(stand.above(),Blocks.AIR.defaultBlockState(),3);
  level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(),"tp "+player.getUUID()+" "+(stand.getX()+.5)+" "+stand.getY()+" "+(stand.getZ()+.5)+" -90 15");
  var grafter=new ItemStack(Trees.GRAFTER.get());String position=target.getX()+","+target.getY()+","+target.getZ();Port.setGenome(grafter,new Genome(Map.of("qa:target",List.of(position,position)),true));player.setItemInHand(InteractionHand.MAIN_HAND,grafter);player.containerMenu.broadcastChanges();
 }
 private static void gallery(ServerPlayer player){
  var level=player.serverLevel();checks.put("grafter packet removes targeted leaf",level.getBlockState(target).isAir());checks.put("grafter consumes the committed pollination",TreeWorld.of(level).offspringAt(target).isEmpty());
  boolean found=level.getEntitiesOfClass(ItemEntity.class,new AABB(target).inflate(6)).stream().anyMatch(e->Port.genome(e.getItem())!=null);
  for(int i=0;i<player.getInventory().getContainerSize();i++)if(Port.genome(player.getInventory().getItem(i))!=null&&player.getInventory().getItem(i).is(Trees.STOCK.get()))found=true;
  checks.put("grafter produces genetic offspring on real server",found);
  var root=new BlockPos(240,-60,240);for(int x=12;x<=18;x++)for(int z=12;z<=18;z++)level.getChunk(x,z);
  level.setBlock(root.below(),Blocks.GRASS_BLOCK.defaultBlockState(),2);level.setBlock(root,Trees.SAPLING.get().defaultBlockState(),2);
  TreeWorld.of(level).plant(root,Genome.defaults(Definitions.current().species().get("complicated_trees:otheryn")));
  checks.put("fantasy gallery tree grows on connected server",TreeWorld.of(level).grow(root));
  player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
  var commands=level.getServer().getCommands();var source=level.getServer().createCommandSourceStack();
  commands.performPrefixedCommand(source,"time set noon");commands.performPrefixedCommand(source,"weather clear");
  commands.performPrefixedCommand(source,"tp "+player.getUUID()+" 262 -48 263 136 8");
 }
 private static void write(ServerLevel level){try{var report=new LinkedHashMap<String,Object>();report.put("target","@TARGET@");report.put("checks",checks);var path=Path.of("../../../evidence/client-server-@TARGET@.json");Files.createDirectories(path.toAbsolutePath().getParent());Files.writeString(path,Trees.GSON.toJson(report));}catch(Exception e){throw new RuntimeException(e);}level.getServer().halt(false);}
}
