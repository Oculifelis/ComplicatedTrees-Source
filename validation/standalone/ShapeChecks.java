import dev.complicatedtrees.FantasyShapes;
import java.util.*;
import java.nio.file.*;
import java.security.MessageDigest;

/** Runs the exact production planner without launching Minecraft. */
public final class ShapeChecks {
 static String hash(FantasyShapes.Plan p)throws Exception {
  var digest=MessageDigest.getInstance("SHA-256");
  for(var e:p.blocks().entrySet())digest.update((e.getKey()+":"+e.getValue()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
  return HexFormat.of().formatHex(digest.digest());
 }
 static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
 static void checkSupport(FantasyShapes.Plan p) {
  // Diagonal joins are normal for voxel branches. Fruit shells can carry their
  // internal seedlings; foliage and glass must not hide a disconnected limb.
  var structural=new HashSet<FantasyShapes.Pos>();var reached=new HashSet<FantasyShapes.Pos>();
  var queue=new ArrayDeque<FantasyShapes.Pos>();
  for(var e:p.blocks().entrySet())if(e.getValue()!=FantasyShapes.Material.LEAF&&e.getValue()!=FantasyShapes.Material.MEMBRANE){
   structural.add(e.getKey());if(e.getKey().y()==0){reached.add(e.getKey());queue.add(e.getKey());}
  }
  while(!queue.isEmpty()) {
   var q=queue.remove();
   for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++) {
    var neighbor=new FantasyShapes.Pos(q.x()+dx,q.y()+dy,q.z()+dz);
    if(structural.contains(neighbor)&&reached.add(neighbor))queue.add(neighbor);
   }
  }
  for(var e:p.blocks().entrySet())if(e.getValue()==FantasyShapes.Material.WOOD)
   require(reached.contains(e.getKey()),p.form()+": unsupported wood at "+e.getKey()+" seed "+p.seed());
 }
 public static void main(String[] args)throws Exception {
  Path out=Path.of(args[0]);Files.createDirectories(out);int total=0;
  var report=new StringBuilder("{\"seed_count_per_species\":64,\"species\":[");
  var configs=new HashMap<String,FantasyShapes.Config>();for(String row:Files.readAllLines(Path.of(args[1]))){var p=row.split("\t");configs.put(p[0],new FantasyShapes.Config(p[0],Integer.parseInt(p[1]),Integer.parseInt(p[2]),Integer.parseInt(p[3]),Integer.parseInt(p[4]),Integer.parseInt(p[5]),Integer.parseInt(p[6]),Double.parseDouble(p[7]),Double.parseDouble(p[8])));}
  for(String form:FantasyShapes.FORMS){
   var config=Objects.requireNonNull(configs.get(form));var hashes=new HashSet<String>();var volumes=new HashSet<Integer>();int min=Integer.MAX_VALUE,max=0;
   for(int i=0;i<64;i++){
    long seed=90210L+i*104729L;var p=FantasyShapes.plan(config,seed);String hash=hash(p);hashes.add(hash);
    if(i==0)require(hash.equals(hash(FantasyShapes.plan(config,seed))),form+": nondeterministic seed");
    require(p.blocks().get(new FantasyShapes.Pos(0,0,0))==FantasyShapes.Material.WOOD,form+": unrooted");
    require(p.blocks().containsValue(FantasyShapes.Material.LEAF),form+": no foliage");
    if(form.equals("oru")||form.equals("avareth"))require(!p.blocks().containsKey(new FantasyShapes.Pos(0,3,0)),form+": blocked arch passage");
    if(form.equals("uth"))require(!p.blocks().containsKey(new FantasyShapes.Pos(1,(int)(p.height()*.65)+3,0)),"Uth crown mouth is closed");
    require(p.blocks().size()<=4096,form+": default runtime write budget");
    checkSupport(p);
    for(var pos:p.blocks().keySet())require(Math.abs(pos.x())<=16&&Math.abs(pos.z())<=16&&pos.y()>=0&&pos.y()<=40,form+": exceeds default runtime bounds "+pos);
    min=Math.min(min,p.blocks().size());max=Math.max(max,p.blocks().size());volumes.add(p.blocks().size());total++;
    // Fixed seeds span the default nominal height range, rather than show three tall specimens.
    int variant=i==3?1:i==6?2:i==0?3:0;
    if(variant>0){
     var text=new StringBuilder("{\"species\":\"").append(form).append("\",\"variant\":").append(variant).append(",\"seed\":").append(seed).append(",\"height_parameter\":").append(p.height()).append(",\"spread_parameter\":").append(p.spread()).append(",\"blocks\":[");
     boolean first=true;for(var e:p.blocks().entrySet()){if(!first)text.append(',');first=false;var q=e.getKey();text.append('[').append(q.x()).append(',').append(q.y()).append(',').append(q.z()).append(',').append(e.getValue().ordinal()).append(']');}text.append("]}");Files.writeString(out.resolve(form+"-"+variant+".json"),text);
    }
   }
   require(hashes.size()==64,form+": repeated variants");
   require(volumes.size()>3,form+": variants only change orientation");
   for(int height:new int[]{10,32})for(int spread:new int[]{5,14})for(int branches:new int[]{3,7})for(int i=0;i<4;i++)FantasyShapes.plan(new FantasyShapes.Config(form,height,height,spread,spread,branches,branches,i%2==0?.4:1,i%2==0?0:1),i*773L);
   if(total>64)report.append(',');report.append("{\"id\":\"").append(form).append("\",\"unique_plans\":").append(hashes.size()).append(",\"min_blocks\":").append(min).append(",\"max_blocks\":").append(max).append('}');
   System.out.println(form+": 64 unique plans; "+min+".."+max+" blocks");
  }
  boolean rejected=false;try{new FantasyShapes.Config("oru",10,99,5,8,3,5,.8,.5);}catch(IllegalArgumentException e){rejected=true;}require(rejected,"unbounded configuration accepted");
  report.append("],\"plans_checked\":").append(total).append(",\"passed\":true}");Files.writeString(out.resolve("planner-report.json"),report);System.out.println("PASS: "+total+" production plans; 96 exported variants");
 }
}
