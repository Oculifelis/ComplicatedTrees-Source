package dev.complicatedtrees.validation;
import dev.complicatedtrees.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.*;
import net.minecraft.world.phys.*;
import java.nio.file.*;
import java.util.*;
public final class ClientChecks {
 private static int ticks,stage,at;private static boolean connected;
 private static final Map<String,Boolean> checks=new LinkedHashMap<>();
 private static final boolean JEISHOT=System.getProperty("jeishot.ns")!=null;
 public static void tick(){
  if(!Boolean.getBoolean("trees.qa.client"))return;var mc=Minecraft.getInstance();ticks++;
  try{
   if(ticks==1){boolean quiet=QaClientBridge.quiet();checks.put("test window hidden and unfocused with master volume zero",quiet);if(!quiet){finish();return;}}
   if(stage==8&&ticks-at>15){finish();return;}
   if(!connected&&ticks>100){QaClientBridge.connect();connected=true;}
   if(mc.player==null||mc.level==null){if(stage>0||ticks>(JEISHOT?7000:2400))finish();return;}
   if(stage==0){mc.player.connection.sendCommand("treesqa setup");stage=1;at=ticks;}
   else if(stage==1&&ticks-at>40&&mc.player.getMainHandItem().is(Trees.STOCK.get())){use(new BlockPos(100,79,100));stage=2;at=ticks;}
   else if(stage==2&&ticks-at>30){checks.put("client receives tree species and crosses from the server",!ClientTrees.species().isEmpty()&&!ClientTrees.breeds().isEmpty());checks.put("client receives placed genetic sapling",mc.level.getBlockState(new BlockPos(100,80,100)).is(Trees.SAPLING.get()));QaClientBridge.capture("planting-@TARGET@.png");mc.player.connection.sendCommand("treesqa analyze");stage=3;at=ticks;}
   else if(stage==3&&ticks-at>30&&mc.player.getMainHandItem().is(Trees.ANALYZER.get())){use(new BlockPos(101,79,101));stage=4;at=ticks;}
   else if(stage==4&&ticks-at>30){checks.put("client receives conversion inventory",mc.player.getOffhandItem().getCount()==1);mc.player.connection.sendCommand("treesqa graft");stage=5;at=ticks;}
   else if(stage==5&&ticks-at>35&&mc.player.getMainHandItem().is(Trees.GRAFTER.get())){var g=Port.genome(mc.player.getMainHandItem());var xyz=g.genes().get("qa:target").get(0).split(",");use(new BlockPos(Integer.parseInt(xyz[0]),Integer.parseInt(xyz[1]),Integer.parseInt(xyz[2])));stage=6;at=ticks;}
   else if(stage==6&&ticks-at>35){QaClientBridge.capture("grafting-@TARGET@.png");mc.player.connection.sendCommand("treesqa gallery");stage=7;at=ticks;}
   else if(stage==7&&ticks-at>(JEISHOT?(Boolean.getBoolean("jeishot.done")?20:4000):100)){checks.put("client receives generated fantasy tree",mc.level.getBlockState(new BlockPos(240,-60,240)).is(Port.block("minecraft:stripped_birch_wood")));QaClientBridge.capture("fantasy-@TARGET@.png");mc.player.connection.sendCommand("treesqa finish");stage=8;at=ticks;}
   if(ticks>(JEISHOT?7000:2400))finish();
  }catch(Throwable e){checks.put("exception: "+e,false);e.printStackTrace();finish();}
 }
 private static void use(BlockPos p){var mc=Minecraft.getInstance();mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(p.getX()+.5,p.getY()+1,p.getZ()+.5),Direction.UP,p,false));}
 private static void finish(){
  checks.put("client completed input sequence",stage>=8);
  try{var path=Path.of("../../../evidence/client-@TARGET@.json");Files.createDirectories(path.toAbsolutePath().getParent());Files.writeString(path,Trees.GSON.toJson(Map.of("target","@TARGET@","checks",checks)));}catch(Exception e){e.printStackTrace();}Minecraft.getInstance().stop();
 }
}
