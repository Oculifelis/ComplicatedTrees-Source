package dev.complicatedtrees;

import java.util.*;

/** Bounded, deterministic voxel growth shared by the game and shape previews. */
public final class FantasyShapes {
 public static final List<String> FORMS=List.of("oru","tessel","nacreth","khur","vezhra","ulun","avelune","istral","deluvia","zhaur","serath","eidra","osselle","khevara","varesh","nymora","akhurim","thaumel","ilvara","uth","maereth","zhessai","enorai","avareth","iridhel","otheryn","savael","druven","eshuun","tzaleth","iolune","auneth");
 public enum Material { WOOD, LEAF, FRUIT, MEMBRANE, ACCENT }
 public record Pos(int x,int y,int z) {}
 public record Config(String form,int minHeight,int maxHeight,int minSpread,int maxSpread,int minBranches,int maxBranches,double density,double irregularity) {
  public Config {
   if(!FORMS.contains(form)||minHeight<10||maxHeight>32||minHeight>maxHeight||minSpread<5||maxSpread>14||minSpread>maxSpread||minBranches<3||maxBranches>7||minBranches>maxBranches||!Double.isFinite(density)||density<.4||density>1||!Double.isFinite(irregularity)||irregularity<0||irregularity>1)throw new IllegalArgumentException("Invalid fantasy shape parameters: "+form);
  }
 }
 public record Plan(Map<Pos,Material> blocks,long seed,String form,int height,int spread) {
  public Plan { blocks=Collections.unmodifiableMap(new LinkedHashMap<>(blocks)); }
 }
 public static Config defaults(String form) {
  boolean huge=form.equals("avareth")||form.equals("enorai");
  return new Config(form,huge?23:14,huge?29:20,huge?10:7,huge?13:10,3,6,.82,.65);
 }
 public static Plan plan(Config config,long seed) {
  var b=new Builder(config,seed);b.build();
  return new Plan(b.blocks,seed,config.form,b.h,b.s);
 }
 private record V(double x,double y,double z) {
  V add(double a,double b,double c) { return new V(x+a,y+b,z+c); }
  V mix(V b,double t) { return new V(x+(b.x-x)*t,y+(b.y-y)*t,z+(b.z-z)*t); }
  double distance(V b) { return Math.sqrt(Math.pow(x-b.x,2)+Math.pow(y-b.y,2)+Math.pow(z-b.z,2)); }
 }
 private static final V ROOT=new V(0,0,0);
 private static final class Builder {
  final Config c;final Random r;final long seed;final int h,s,n,turn;final boolean mirror;final double phase;
  double trunkHeight,leanX,leanZ;
  final Map<Pos,Material> blocks=new LinkedHashMap<>();
  Builder(Config c,long seed) {
   this.c=c;this.seed=seed;r=new Random(seed);
   h=range(c.minHeight,c.maxHeight);s=range(c.minSpread,c.maxSpread);n=range(c.minBranches,c.maxBranches);
   turn=r.nextInt(4);mirror=r.nextBoolean();phase=r.nextDouble()*Math.PI*2;
  }
  int range(int a,int b) { return a+r.nextInt(b-a+1); }
  double wiggle() { return (r.nextDouble()-.5)*c.irregularity*2; }
  double angle(int i,int count) { return phase+i*Math.PI*2/count+wiggle()*.36; }
  V radial(double a,double radius,double y) { return new V(Math.cos(a)*radius,y,Math.sin(a)*radius); }
  void put(int x,int y,int z,Material m) {
   if(mirror)x=-x;for(int i=0;i<turn;i++){int k=x;x=-z;z=k;}
   if(Math.abs(x)>23||Math.abs(z)>23||y<0||y>63)throw new IllegalArgumentException("Shape escaped hard bounds: "+c.form+" "+x+","+y+","+z);
   var p=new Pos(x,y,z);var old=blocks.get(p);
   if(old==Material.WOOD&&m!=Material.WOOD)return;
   if(m==Material.LEAF&&old!=null&&old!=Material.LEAF)return;
   blocks.put(p,m);if(blocks.size()>16384)throw new IllegalArgumentException("Shape exceeds 16384 blocks");
  }
  void ball(V p,double rx,double ry,double rz,Material m) {
   rx=Math.max(.6,rx);ry=Math.max(.6,ry);rz=Math.max(.6,rz);
   for(int x=(int)Math.floor(p.x-rx);x<=Math.ceil(p.x+rx);x++)
    for(int y=Math.max(0,(int)Math.floor(p.y-ry));y<=Math.ceil(p.y+ry);y++)
     for(int z=(int)Math.floor(p.z-rz);z<=Math.ceil(p.z+rz);z++) {
      double q=Math.pow((x-p.x)/rx,2)+Math.pow((y-p.y)/ry,2)+Math.pow((z-p.z)/rz,2);
      if(q>1)continue;
      long hash=(x*73428767L)^(y*912931L)^(z*438289L)^seed;
      if(m==Material.LEAF&&q>.67&&Math.floorMod(hash,1000)>c.density*1000)continue;
      put(x,y,z,m);
     }
  }
  void stamp(V p,double radius,Material m) {
   put((int)Math.round(p.x),Math.max(0,(int)Math.round(p.y)),(int)Math.round(p.z),m);
   ball(p,radius,radius,radius,m);
  }
  V cubic(V a,V b,V c,V d,double t) { return a.mix(b,t).mix(b.mix(c,t),t).mix(b.mix(c,t).mix(c.mix(d,t),t),t); }
  void curve(V a,V b,V c,V d,double base,double tip,Material m) {
   int steps=Math.max(2,(int)Math.ceil((a.distance(b)+b.distance(c)+c.distance(d))*2.5));
   for(int i=0;i<=steps;i++) {
    double t=(double)i/steps;stamp(cubic(a,b,c,d,t),tip+(base-tip)*Math.pow(1-t,.85),m);
   }
  }
  void line(V a,V b,double radius,Material m) { curve(a,a.mix(b,.33),a.mix(b,.67),b,radius,radius,m); }

  /** Upward growth starts steep, then spreads toward light; girth decreases at the tip. */
  void limb(V a,V b,double base,double tip) {
   double dx=b.x-a.x,dz=b.z-a.z,dy=b.y-a.y,bend=wiggle()*.16;
   curve(a,a.add(dx*.18-dz*bend,dy*.53,dz*.18+dx*bend),
    b.add(-dx*.28-dz*bend,-dy*.12,-dz*.28+dx*bend),b,base,tip,Material.WOOD);
  }
  V axis(double y) {
   double t=Math.min(1,y/Math.max(1,trunkHeight));
   return new V(leanX*t*t+1.15*Math.sin(t*Math.PI),y,leanZ*t*t+.5*Math.sin(t*Math.PI*2));
  }
  void trunk(double top) { trunk(top,wiggle()*4.5,wiggle()*3.3); }
  void trunk(double top,double lx,double lz) {
   trunkHeight=top;leanX=lx;leanZ=lz;roots(ROOT,Math.max(3,s*.5));
   for(double y=0;y<top;y+=.35)stamp(axis(y),.48+1.05*Math.pow(1-y/top,1.25),Material.WOOD);
   stamp(axis(top),.48,Material.WOOD);
  }
  void roots(V base,double radius) {
   int count=4+n%3;
   for(int i=0;i<count;i++) {
    double a=angle(i,count),length=radius*(.55+r.nextDouble()*.45);
    V end=base.add(Math.cos(a)*length,0,Math.sin(a)*length),fork=base.mix(end,.65).add(0,.2,0);
    curve(base.add(0,2.4,0),base.add(Math.cos(a)*.7,1.3,Math.sin(a)*.7),fork,end,1.15,.38,Material.WOOD);
    if(i%2==0)limb(fork,end.add(-Math.sin(a)*1.2,0,Math.cos(a)*1.2),.55,.3);
   }
  }
  /** Overlapping leaf sprays are carried by smaller forks, rather than centered on poles. */
  void foliage(V p,double size,double flatness) {
   double a=r.nextDouble()*Math.PI*2;
   double depth=flatness<.6?.7:1.15;
   ball(p.add(0,.7,0),size*.78,Math.max(depth,size*flatness*.9),size*.72,Material.LEAF);
   int count=3+n%2;
   for(int j=0;j<count;j++) {
    double b=a+j*Math.PI*2/count+wiggle()*.4,reach=size*(.4+wiggle()*.12);
    V tip=p.add(Math.cos(b)*reach,.3+wiggle()*size*.4,Math.sin(b)*reach);
    limb(p.add(0,-.7,0),tip.add(0,-.2,0),.5,.3);
    double lobe=size*(.56+r.nextDouble()*.18);
    ball(tip.add(Math.cos(b)*.4,.8,Math.sin(b)*.4),lobe,Math.max(depth,lobe*flatness),lobe*.9,Material.LEAF);
   }
  }
  void crown(V p,double size) { foliage(p,size,1.05); }
  void bough(V from,V tip,double size) {
   double dx=tip.x-from.x,dz=tip.z-from.z,dy=tip.y-from.y;
   V c1=from.add(dx*.2,dy*.65,dz*.2),c2=tip.add(-dx*.3,-dy*.08,-dz*.3);
   curve(from,c1,c2,tip,1.1,.4,Material.WOOD);
   crown(tip,size*.85);
   double a=Math.atan2(dz,dx);
   for(int side:new int[]{-1,1}) {
    double t=side<0?.56:.78;V fork=cubic(from,c1,c2,tip,t);
    V shoot=fork.add(Math.cos(a+side*.95)*size*.95,1+wiggle()*1.2,Math.sin(a+side*.95)*size*.95);
    limb(fork,shoot,.65,.3);crown(shoot,size*.64);
   }
  }
  void hang(V from,V to,double thickness) {
   double dx=to.x-from.x,dz=to.z-from.z;
   curve(from,from.add(dx*.7,-.8,dz*.7),to.add(-dx*.1,1,-dz*.1),to,thickness,.35,Material.WOOD);
  }
  /** Uneven cambium surrounding an actual cavity; door faces local negative Z. */
  void shell(V p,double rx,double ry,double rz,Material m,boolean door,boolean openTop) {
   double offset=r.nextDouble()*Math.PI*2;
   for(int x=(int)Math.floor(p.x-rx-1);x<=Math.ceil(p.x+rx+1);x++)
    for(int y=Math.max(0,(int)Math.floor(p.y-ry-1));y<=Math.ceil(p.y+ry+1);y++)
     for(int z=(int)Math.floor(p.z-rz-1);z<=Math.ceil(p.z+rz+1);z++) {
      double a=Math.atan2(z-p.z,x-p.x),v=(y-p.y)/ry;
      double bulge=1+.07*Math.sin(3*a+offset)+.04*Math.sin(5*a-v*2+offset);
      double q=(Math.pow((x-p.x)/rx,2)+Math.pow((z-p.z)/rz,2))/(bulge*bulge)+v*v;
      if(q>1||q<.43||openTop&&y>p.y+.25)continue;
      if(door&&z<p.z&&Math.abs(x-p.x)<rx*.55&&y>p.y-ry*.6&&y<p.y+ry*.35)continue;
      put(x,y,z,m);
     }
  }
  void bowl(V p,double size) {
   shell(p,size,size*.62,size*.9,Material.WOOD,false,true);
   ball(p.add(0,-.35,0),size*.7,.6,size*.63,Material.MEMBRANE);
   for(int i=0;i<3;i++) {
    double a=angle(i,3);V rim=p.add(Math.cos(a)*size*.85,-.1,Math.sin(a)*size*.77);
    V bottom=p.add(0,-size*.62,0);
    curve(bottom,bottom.add(Math.cos(a)*size*.7,0,Math.sin(a)*size*.65),rim.add(0,-.4,0),rim,.6,.4,Material.WOOD);
    V tip=rim.add(Math.cos(a)*.6,1+r.nextDouble(),Math.sin(a)*.6);
    limb(rim,tip,.65,.3);foliage(tip,1.3,.6);
   }
  }
  void pod(V p,double radius,boolean cutaway) {
   shell(p,radius,radius*1.4,radius*.9,Material.FRUIT,cutaway,false);
   // A continuous rear rib carries the fruit even when its front mouth is open.
   curve(p.add(0,radius*1.4,0),p.add(0,radius*.7,radius*.9),
    p.add(0,-radius*.8,radius*.9),p.add(0,-radius*1.3,0),.4,.4,Material.FRUIT);
  }
  void fruit(V from,double length,double radius) {
   V p=from.add(wiggle()*.5,-length-radius,wiggle()*.5);
   hang(from,p.add(0,radius,0),.45);ball(p,radius,radius*1.25,radius*.85,Material.FRUIT);
  }
  void petal(V p,double a,double length,boolean fold) {
   double asym=wiggle()*.25;V prev=p;
   for(double t=0;t<=length;t+=.4) {
    double f=t/length,cy=p.y+Math.sin(f*Math.PI)*1.5-(fold?f*f*length*.72:0);
    double cx=p.x+Math.cos(a+asym*f)*t,cz=p.z+Math.sin(a+asym*f)*t,width=Math.sin(f*Math.PI)*length*.4;
    for(double v=-width;v<=width;v+=.6) {
     double crease=Math.abs(v)/Math.max(.1,width)*(.6+f);
     put((int)Math.round(cx-Math.sin(a)*v),Math.max(0,(int)Math.round(cy+crease)),(int)Math.round(cz+Math.cos(a)*v),Material.LEAF);
    }
    V now=new V(cx,Math.max(0,cy),cz);line(prev,now,.32,Material.WOOD);prev=now;
   }
  }
  void garden(V p,double size) {
   bowl(p,size);
   for(int j=0;j<2;j++) {
    double a=angle(j,2);V base=p.add(Math.cos(a)*size*.35,0,Math.sin(a)*size*.35);
    V tip=base.add(wiggle(),2.1+j*.5,wiggle());limb(base,tip,.55,.3);crown(tip,1.35);
   }
   for(int j=0;j<3;j++) {
    double a=angle(j,3);V start=p.add(Math.cos(a)*size*.6,-size*.35,Math.sin(a)*size*.6);
    hang(start,start.add(wiggle(),-2-j*.6,wiggle()),.45);
   }
  }

  void build() {
   switch(c.form) {
    case "oru"->arch();case "tessel"->plates();case "nacreth"->pontoons();case "khur"->chambers();
    case "vezhra"->cage();case "ulun"->inverted();case "avelune"->nurseryFruit();case "istral"->missingLimbs();
    case "deluvia"->reservoirs();case "zhaur"->vessels();case "serath"->nests();case "eidra"->gardens(false);
    case "osselle"->spiral();case "khevara"->cooling();case "varesh"->arcade();case "nymora"->flowers();
    case "akhurim"->multipleCrowns();case "thaumel"->rooms();case "ilvara"->curtains();case "uth"->hollowCrown();
    case "maereth"->shells();case "zhessai"->fans();case "enorai"->gardens(true);case "avareth"->vault();
    case "iridhel"->swept();case "otheryn"->walking();case "savael"->cascades();case "druven"->horns();
    case "eshuun"->eye();case "tzaleth"->creeping();case "iolune"->sails();case "auneth"->renewal();
    default->throw new IllegalArgumentException(c.form);
   }
   put(0,0,0,Material.WOOD);
   if(blocks.values().stream().noneMatch(m->m==Material.LEAF))throw new IllegalArgumentException("No pollinatable foliage");
  }

  void arch() {
   double width=s*.6,top=h*.72;V join=new V(wiggle()*2.8,top,wiggle()*2);
   for(int side:new int[]{-1,1}) {
    V foot=new V(side*width,0,wiggle()*1.8);roots(foot,2.8);limb(ROOT,foot,1,.45);
    V c1=foot.add(side*1.5,top*.48,side*1.4),c2=join.add(side*width*.65,-1,0);
    V shoulder=cubic(foot,c1,c2,join,.6);
    curve(foot,c1,c2,join,1.6,.8,Material.WOOD);
    for(int j=0;j<3;j++) {
     V tip=join.add(side*(2.5+j*1.1),wiggle()*2.7,(j-1)*s*.5+wiggle());
     bough(shoulder,tip,s*(.27+r.nextDouble()*.1));if(j==1)fruit(tip,2.2,.9);
    }
   }
   crown(join.add(0,1,0),s*.36);
  }
  void plates() {
   trunk(h*.9);
   for(int i=0;i<n+2;i++) {
    double a=angle(i,n+2),y=h*(.32+.53*i/(n+1))+wiggle();
    V start=axis(y-2.8),tip=radial(a,s*(.78+wiggle()*.15),y);
    limb(start,tip,1-i*.055,.35);foliage(tip,2.5+wiggle()*.6,.38);
    V fork=start.mix(tip,.7).add(-Math.sin(a)*1.4,1,Math.cos(a)*1.4);
    limb(start,fork,.65,.3);foliage(fork,1.8,.4);
   }
   foliage(axis(h*.9),2,.5);
  }
  void pontoons() {
   double joint=h*.36;V center=new V(wiggle(),joint,wiggle());
   for(int i=0;i<4;i++) {
    double a=angle(i,4);V foot=radial(a,s*(.52+wiggle()*.08),0);
    roots(foot,2);ball(foot.add(0,1.2,0),2+wiggle()*.3,1.6,1.8,Material.WOOD);
    limb(ROOT,foot,.9,.5);curve(foot,foot.add(0,joint*.65,0),center.add(-Math.cos(a),-1,-Math.sin(a)),center,1.45,.9,Material.WOOD);
   }
   V leader=center.add(wiggle(),h*.4,wiggle());limb(center,leader,1.1,.4);crown(leader,2.6);
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V rim=radial(a,s*.68,h*(.57+i%3*.1)+wiggle());
    limb(center,rim.add(0,-1.6,0),1.1,.65);bowl(rim,2.5+r.nextDouble()*.6);
   }
  }
  void chambers() {
   roots(ROOT,3.5);V previous=ROOT;
   for(int i=0;i<4;i++) {
    double y=2.2+i*(h-3)/4d;V p=new V(Math.sin(phase+i*.9)*.8,y,Math.cos(phase+i)*.7);
    double size=2.5-i*.16+wiggle()*.25;
    limb(previous,p.add(0,-size*.7,0),.9,.6);shell(p,size,2.25,size*.9,Material.WOOD,true,false);
    double a=angle(i,4);V tip=p.add(Math.cos(a)*s*.45,1.4,Math.sin(a)*s*.45);
    limb(p.add(0,1.3,0),tip,.85,.35);petal(tip,a,3+wiggle()*.5,true);
    foliage(tip.add(0,.6,0),1.8,.6);previous=p.add(0,1.8,0);
   }
  }
  void cage() {
   trunk(h*.65);crown(axis(h*.56),s*.43);crown(axis(h*.7),s*.33);
   V top=axis(h*.65).add(.5,h*.3,0);
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V foot=radial(a,s*(.72+wiggle()*.08),0);
    roots(foot,1.6);limb(ROOT,foot,.75,.4);
    V c1=foot.add(-Math.sin(a)*1.8,h*.56,Math.cos(a)*1.8),c2=top.add(Math.cos(a+.3)*s*.55,-h*.08,Math.sin(a+.3)*s*.55);
    curve(foot,c1,c2,top,1.1,.4,Material.WOOD);
    for(double t:new double[]{.32,.63}) {V p=cubic(foot,c1,c2,top,t);limb(p,p.add(Math.cos(a)*2,1.4,Math.sin(a)*2),.6,.3);}
   }
  }
  void inverted() {
   // Planted adaptation: old leaning rootstock carries the underside-growing crown.
   double y=h*.57;trunk(y-1,-s*.24,wiggle());V anchor=axis(y-1).add(s*.18,2,0);
   limb(axis(y-1),anchor,1.15,.85);ball(anchor,2.8,1.2,2.2,Material.ACCENT);
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V from=anchor.add(Math.cos(a)*1.7,-.3,Math.sin(a)*1.4);
    V tip=anchor.add(Math.cos(a)*s*.65,2+i%3,Math.sin(a)*s*.6);
    curve(from,from.add(Math.cos(a),-3,Math.sin(a)),tip.add(-Math.cos(a)*1.5,-3,-Math.sin(a)*1.5),tip,.95,.35,Material.WOOD);
    V shoot=tip.add(Math.cos(a+.8)*1.6,1.4,Math.sin(a+.8)*1.6);
    limb(tip,shoot,.5,.3);foliage(shoot,1.25,.6);
    ball(tip.add(Math.cos(a)*1.2,2.4,Math.sin(a)*1.2),.85,1,.85,Material.FRUIT);
   }
  }
  void nurseryFruit() {
   trunk(h*.8);
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V tip=radial(a,s*(.76+wiggle()*.12),h*(.61+i%3*.1)+wiggle());
    bough(axis(h*(.38+i%3*.09)),tip,2.3);
    double size=1.65+r.nextDouble()*.4;V p=tip.add(Math.cos(a)*.6,-size*1.4-1.4,Math.sin(a)*.6);
    hang(tip,p.add(0,size*1.4,0),.65);pod(p,size,true);
    V sprout=p.add(0,-size*1.15,0);limb(sprout,sprout.add(.3,2.1,0),.4,.25);crown(sprout.add(.3,1.9,0),.9);
   }
   shell(new V(s*.4,1.2,-s*.5),2.2,1.4,1.8,Material.FRUIT,true,true);
  }
  void missingLimbs() {
   trunk(h*.86);
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V from=axis(h*(.3+i%3*.12)),tip=radial(a,s*(.8+wiggle()*.1),h*(.59+i%3*.12));
    V scar=from.mix(tip,.48).add(0,1,0),regrowth=from.mix(tip,.68).add(0,.8,0);
    limb(from,scar,1,.7);limb(regrowth,tip,.6,.35);
    curve(scar,scar.add(0,1.2,0),regrowth.add(0,1,0),regrowth,.48,.4,Material.ACCENT);
    crown(tip,2.5);V newTip=scar.add(-Math.sin(a)*1.4,2.4,Math.cos(a)*1.4);
    limb(scar,newTip,.5,.3);crown(newTip,1.4);
   }
   crown(axis(h*.86),2);
  }
  void reservoirs() {
   trunk(h*.86);
   for(int i=0;i<3;i++) {
    double a=angle(i,3);V p=radial(a,s*(.7+wiggle()*.12),h*(.43+i*.2));
    limb(axis(h*(.2+i*.12)),p.add(0,-1.2,0),1.15,.7);bowl(p,2.4+i*.17+wiggle()*.3);
    V spill=p.add(Math.cos(a)*2,-.6,Math.sin(a)*2);
    for(int j=0;j<3;j++)ball(spill.add(wiggle()*.3,-1-j*1.7,wiggle()*.3),.6,.8,.6,Material.MEMBRANE);
   }
   crown(axis(h*.86),2.2);
  }
  void vessels() {
   trunk(h*.77);
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V tip=radial(a,s*(.77+wiggle()*.14),h*(.6+i%3*.1));
    bough(axis(h*(.38+i%3*.09)),tip,1.9);
    double size=1.5+r.nextDouble()*.5;V p=tip.add(Math.cos(a)*.6,-size*1.4-1,Math.sin(a)*.6);
    hang(tip,p.add(0,size*1.4,0),.65);pod(p,size,i==0);
    if(i==0)for(int j=0;j<3;j++)petal(p.add(0,.4,0),a+(j-1)*.55,2.5,true);
   }
  }
  void nests() {
   trunk(h*.78);
   for(int i=0;i<n+1;i++) {
    double a=angle(i,n+1);V tip=radial(a,s*(.73+wiggle()*.12),h*(.6+i%3*.1));
    bough(axis(h*(.38+i%3*.08)),tip,2.7);
    if(i%2==0) {
     V p=tip.add(-Math.cos(a)*.7,-2.2,-Math.sin(a)*.7);
     hang(tip,p.add(0,1.5,0),.75);shell(p,1.9,1.8,1.65,Material.WOOD,true,false);
    }
   }
   crown(axis(h*.78),2.8);
  }
  void gardens(boolean floating) {
   trunk(h*.88);int count=floating?4:3;
   for(int i=0;i<count;i++) {
    double a=angle(i,count);V p=radial(a,s*(.68+wiggle()*.1),h*(.38+i*.13));
    V hook=p.add(-Math.cos(a)*.8,4,-Math.sin(a)*.8);
    limb(axis(Math.min(h*.85,p.y+2)),hook,.95,.45);
    // Forked pedicels wrap the sides, leaving the garden's center open.
    for(int side:new int[]{-1,1}) {
     V rim=p.add(-Math.sin(a)*side*1.7,0,Math.cos(a)*side*1.7);
     hang(hook,rim,floating?.4:.65);
    }
    garden(p,floating?2.6:2.25);
   }
   crown(axis(h*.88),2.6);
  }
  void spiral() {
   int count=2+n%2;
   for(int i=0;i<count;i++) {
    double a=phase+i*Math.PI*2/count,rad=s*.29;V foot=radial(a,rad,0);roots(foot,2.1);limb(ROOT,foot,.9,.45);
    V prev=foot;
    for(double y=.4;y<=h*.86;y+=.4) {
     double t=y/(h*.86),theta=a+t*Math.PI*1.45,radius=rad*(1-.36*t)+Math.sin(t*Math.PI)*.45;
     V p=radial(theta,radius,y).add(wiggle()*.07,0,0);line(prev,p,1.05-.55*t,Material.WOOD);prev=p;
    }
    crown(prev,2.5);V shoot=prev.add(Math.cos(a)*2.1,1.5,Math.sin(a)*2.1);bough(prev,shoot,1.7);
   }
   for(int i=0;i<2;i++) {
    double y=h*(.3+i*.25),a=phase+y/(h*.86)*Math.PI*1.45;
    limb(radial(a,s*.26,y),radial(a+Math.PI*.6,s*.26,y+1),.55,.4);
   }
  }
  void cooling() {
   trunk(h*.55,-s*.12,wiggle());
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V tip=radial(a,s*(.8+wiggle()*.12),h*(.45+i%3*.1)+wiggle());
    bough(axis(h*.32),tip,2.2);V p=tip.add(Math.cos(a)*.5,-3,Math.sin(a)*.5);
    hang(tip,p.add(0,2,0),.65);pod(p,1.65+r.nextDouble()*.25,false);petal(tip.add(0,.8,0),a,3.2,true);
    for(int j=0;j<2;j++)ball(p.add(wiggle()*.5,-2.6-j*1.3,wiggle()*.5),.6,.65,.6,Material.MEMBRANE);
   }
  }
  void arcade() {
   int count=3+n%2;V join=new V(wiggle(),h*.73,wiggle());
   for(int i=0;i<count;i++) {
    double a=angle(i,count);V foot=radial(a,s*(.55+wiggle()*.06),0);
    roots(foot,2.6);limb(ROOT,foot,.8,.4);
    V c1=foot.add(Math.sin(a)*1.7,h*.45,-Math.cos(a)*1.7),c2=join.add(Math.cos(a)*2,-1,Math.sin(a)*2);
    V shoulder=cubic(foot,c1,c2,join,.5);
    curve(foot,c1,c2,join,1.45,.7,Material.WOOD);
    V tip=foot.add(Math.cos(a)*1.1,h*(.73+wiggle()*.06),Math.sin(a)*1.1);
    bough(shoulder,tip,3);bough(join,tip.add(-Math.sin(a)*1.7,1.1,Math.cos(a)*1.7),2.1);
    curve(foot.add(Math.sin(a)*.8,1,-Math.cos(a)*.8),shoulder,shoulder,join,.32,.3,Material.ACCENT);
   }
   crown(join.add(0,1.3,0),2.8);
  }
  void flowers() {
   trunk(h*.72);
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V p=radial(a,s*(.76+wiggle()*.13),h*(.52+i%3*.12)+wiggle());
    limb(axis(h*(.32+i%3*.09)),p,1,.45);
    for(int j=0;j<4+i%2;j++)petal(p,angle(j,4+i%2),3.1+wiggle()*.6,true);
    fruit(p,1.1,.85);
   }
   crown(axis(h*.72),1.8);
  }
  void multipleCrowns() {
   trunk(h*.44);
   for(int i=0;i<3;i++) {
    double a=angle(i,3);V p=radial(a,s*(.68+wiggle()*.08),h*(.57+i*.14));
    limb(axis(h*.35),p.add(0,-1.5,0),1.25,.75);
    shell(p.add(0,-1.4,0),1.8,2,1.7,Material.FRUIT,false,false);bowl(p,2.5+wiggle()*.25);
    for(int j=0;j<2;j++) {
     V tip=p.add(Math.cos(a+(j-.5)*1.3)*2.2,1.8+j,Math.sin(a+(j-.5)*1.3)*2.2);
     bough(p.add(0,-1,0),tip,1.9);
    }
   }
  }
  void rooms() {
   trunk(h*.84);
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V p=radial(a,s*(.73+wiggle()*.08),h*(.38+i%3*.18));
    double size=2.1+r.nextDouble()*.5;
    limb(axis(p.y-2),p.add(0,-size*.75,0),1.15,.8);shell(p,size,size*1.2,size*.9,Material.WOOD,true,false);
    V tip=p.add(Math.cos(a)*1.2,size,Math.sin(a)*1.2);
    limb(p.add(-Math.cos(a)*size*.7,0,-Math.sin(a)*size*.7),tip,.65,.35);crown(tip,2.1);
   }
   crown(axis(h*.84),2.1);
  }
  void curtains() {
   trunk(h*.71,s*.43,wiggle());
   for(int i=0;i<n+1;i++) {
    double a=angle(i,n+1);V p=radial(a,s*(.66+wiggle()*.08),h*(.57+i%3*.1)).add(s*.2,0,0);
    bough(axis(h*.42),p,2.35);
    for(int j=0;j<2+i%2;j++) {
     V start=p.add(-Math.sin(a)*(j-1),0,Math.cos(a)*(j-1));
     double length=Math.min(start.y-1,h*(.31+r.nextDouble()*.21));V end=start.add(.4+wiggle()*.4,-length,wiggle()*.5);
     hang(start,end,.45);if(j==0)foliage(start.add(.3,-2,0),1.1,.9);
    }
   }
  }
  void hollowCrown() {
   trunk(h*.42);double y=h*.65,rad=s*.62;
   shell(new V(0,y,0),rad,rad*.6,rad,Material.WOOD,false,true);
   for(int i=0;i<n+2;i++) {
    double a=angle(i,n+2);V rim=radial(a,rad*.92,y);
    limb(axis(h*.34),rim,1,.5);
    V tip=rim.add(Math.cos(a)*2,h*(.19+wiggle()*.07),Math.sin(a)*2);
    curve(rim,rim.add(Math.cos(a)*2,1,Math.sin(a)*2),tip.add(Math.cos(a)*.8,-1,Math.sin(a)*.8),tip,.65,.3,Material.ACCENT);
    foliage(rim.add(Math.cos(a)*.3,.4,Math.sin(a)*.3),1.3,.5);
    if(i%2==0)fruit(rim,1.3,1.2);
   }
  }
  void shells() {
   roots(ROOT,4.5);
   for(int j=0;j<3;j++) {
    double rad=1.7+j*.85;
    for(double y=0;y<=h*.69;y+=.5) {
     double t=y/(h*.69),rr=rad*(1-.24*t)+Math.sin(t*Math.PI)*.5;
     for(int i=0;i<48;i++) {
      double a=i*Math.PI*2/48+.16*Math.sin(t*3+phase);
      if(j>0&&Math.cos(a)>.45&&y>2&&y<h*.57)continue;
      double rib=1+.055*Math.sin(a*5+t*2+phase);
      stamp(radial(a,rr*rib,y).add(1.4*Math.sin(t*2.1),0,.8*t*t),.43,j==1?Material.MEMBRANE:Material.WOOD);
     }
    }
   }
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V from=radial(a,2,h*.57).add(1.3,0,.6),tip=radial(a,s*(.75+wiggle()*.1),h*(.69+i%3*.08));
    bough(from,tip,2.6);if(i%2==0)petal(tip,a,2.7,true);
   }
  }
  void fans() {
   trunk(h*.83);
   for(int i=0;i<n+1;i++) {
    double a=angle(i,n+1);V p=radial(a,s*(.57+wiggle()*.08),h*(.5+i%3*.14));
    limb(axis(h*(.32+i%3*.11)),p,.95,.45);
    for(int j=0;j<3;j++)petal(p,a+(j-1)*.5,3.6+wiggle()*.7,true);
    foliage(p.add(0,.7,0),1.15,.5);if(i%2==0)fruit(p,2,.7);
   }
  }
  void vault() {
   double radius=s*.6,top=h*.77;V join=new V(wiggle()*1.6,top,wiggle());
   for(int i=0;i<4;i++) {
    double a=angle(i,4);V foot=radial(a,radius*(1+wiggle()*.1),0);
    roots(foot,3);limb(ROOT,foot,1.05,.5);
    V c1=foot.add(Math.cos(a)*1.7-Math.sin(a),top*.57,Math.sin(a)*1.7+Math.cos(a)),c2=join.add(Math.cos(a)*radius*.6,-1.5,Math.sin(a)*radius*.6);
    curve(foot,c1,c2,join,1.8,.9,Material.WOOD);
    V shoulder=cubic(foot,c1,c2,join,.57),tip=radial(a,radius*.95,top+wiggle()*1.5);
    bough(shoulder,tip,3.3);V fork=tip.add(-Math.sin(a)*2,1.2,Math.cos(a)*2);bough(shoulder,fork,2.4);
    V p=shoulder.add(Math.cos(a)*1.3,1,Math.sin(a)*1.3);
    limb(shoulder,p.add(0,-.8,0),.8,.5);bowl(p,1.8);fruit(tip,3,1.1);
   }
   crown(join.add(0,1.5,0),s*.33);
  }

  /** Iridhel: growth shares a prevailing direction, with secondary shoots turning upward. */
  void swept() {
   trunk(h*.67,s*.27,-s*.1);
   V leader=axis(h*.67).add(s*.28,h*.13,.5);bough(axis(h*.42),leader,2.8);
   for(int i=0;i<n;i++) {
    double side=i%2==0?-1:1;
    V from=axis(h*(.28+.075*i));
    V tip=new V(s*(.55+r.nextDouble()*.2),h*(.46+.075*i)+wiggle(),side*s*(.25+r.nextDouble()*.2));
    bough(from,tip,2.2+wiggle()*.4);
    if(i%2==0)fruit(tip,1.2,.75);
   }
  }

  /** Otheryn: bowed old limbs root again; their upper forks become a small irregular grove. */
  void walking() {
   trunk(h*.63,-s*.14,wiggle());
   crown(axis(h*.63),3.3);
   for(int i=0;i<3;i++) {
    double a=angle(i,3),reach=s*(.62+wiggle()*.1);
    V from=axis(h*(.31+i*.065)),foot=radial(a,reach,0);
    V c1=from.add(Math.cos(a)*reach*.5,h*.24,Math.sin(a)*reach*.5);
    V c2=foot.add(-Math.cos(a),h*(.32+i*.03),-Math.sin(a));
    curve(from,c1,c2,foot,1.1,.85,Material.WOOD);roots(foot,2.2);
    V node=cubic(from,c1,c2,foot,.55);
    V shoot=node.add(Math.cos(a)*1.3,h*(.2+i*.025),Math.sin(a)*1.3);
    bough(node,shoot,2.7);
    V young=foot.add(Math.cos(a)*1.1,h*.26,Math.sin(a)*1.1);
    bough(foot,young,1.9);
   }
  }

  /** Savael: pendent limbs carry tapered leaf curtains; the parent forks stay visible. */
  void cascades() {
   trunk(h*.77,s*.13,wiggle());crown(axis(h*.77),2.8);
   for(int i=0;i<n+1;i++) {
    double a=angle(i,n+1);V from=axis(h*(.34+i%3*.09));
    V shoulder=radial(a,s*(.62+wiggle()*.08),h*(.62+i%3*.08));
    limb(from,shoulder,1.1,.55);
    for(int j=0;j<2;j++) {
     double b=a+(j==0?-.22:.3),length=h*(.26+r.nextDouble()*.14);
     V end=shoulder.add(Math.cos(b)*1.5,-length,Math.sin(b)*1.5);
     V c1=shoulder.add(Math.cos(b)*2.3,.8,Math.sin(b)*2.3),c2=end.add(0,2,0);
     curve(shoulder,c1,c2,end,.6,.3,Material.WOOD);
     for(int k=0;k<4;k++) {
      double t=k/4d;V p=cubic(shoulder,c1,c2,end,t);
      ball(p.add(0,.3,0),1.7-t*.9,1.4,1.65-t*.85,Material.LEAF);
     }
    }
   }
  }

  /** Druven: each horn grows from a thick fork and narrows toward a recurved seed tip. */
  void horns() {
   trunk(h*.58,-s*.12,wiggle());crown(axis(h*.58),2.2);
   for(int i=0;i<n;i++) {
    double a=angle(i,n);V base=radial(a,s*(.5+wiggle()*.08),h*(.4+i%3*.09));
    limb(axis(h*(.22+i%3*.07)),base,1.2,.85);
    V end=base.add(Math.cos(a)*1.4,h*(.2+i%2*.09+wiggle()*.04),Math.sin(a)*1.4);
    V c1=base.add(Math.cos(a)*3.7,-1,Math.sin(a)*3.7),c2=end.add(Math.cos(a)*2.1,-1.2,Math.sin(a)*2.1);
    curve(base,c1,c2,end,1.3,.3,Material.FRUIT);
    V brace=cubic(base,c1,c2,end,.34);limb(base,brace,.7,.35);
    foliage(base.add(-Math.sin(a),.6,Math.cos(a)),2,.5);
    petal(base,a+.7,2.4,true);
   }
  }

  /** Eshuun: two unequal continuations of one trunk graft around a vertical living eye. */
  void eye() {
   trunk(h*.2);V base=axis(h*.2),join=new V(s*.15,h*.78,wiggle());
   for(int side:new int[]{-1,1}) {
    V c1=base.add(side*s*.66,h*.1,side*.8),c2=join.add(side*s*.55,-h*.18,side*.5);
    curve(base,c1,c2,join,1.35,.7,Material.WOOD);
    for(double t:new double[]{.46,.76}) {
     V node=cubic(base,c1,c2,join,t);
     V tip=node.add(side*1.9,2+wiggle(),(t<.5?-1:1)*s*.22);
     bough(node,tip,2.1);
    }
   }
   bough(join,join.add(s*.2,2.4,-1.3),2.8);
  }

  /** Tzaleth: a creeping parent axes through low knees with younger, smaller reiterations. */
  void creeping() {
   roots(ROOT,3);
   V previous=new V(-s*.65,0,0);roots(previous,2.2);limb(ROOT,previous,.95,.5);
   for(int i=0;i<3;i++) {
    V foot=new V(-s*.65+(i+1)*s*.5,0,Math.sin(phase+i*1.1)*s*.3);
    V c1=previous.add(.6,h*.22,0),c2=foot.add(-.6,h*.22,0);
    curve(previous,c1,c2,foot,1.2-i*.15,.75,Material.WOOD);roots(foot,2);
    V node=cubic(previous,c1,c2,foot,.5);
    V tip=node.add(i==0?-s*.12:s*.08,h*(.3-i*.04),i%2==0?s*.2:-s*.2);
    bough(node,tip,2.7-i*.35);
    for(int side:new int[]{-1,1}) {
     V branch=tip.add(side*s*.2,-1.5+wiggle(),side*1.4);
     bough(node,branch,1.9-i*.15);
    }
    previous=foot;
   }
  }

  /** Iolune: broad leaf sails have continuous curving midribs and narrow living attachments. */
  void sails() {
   trunk(h*.85,s*.16,-s*.08);crown(axis(h*.85),1.9);
   for(int i=0;i<3;i++) {
    double start=phase+i*2.1,y=h*(.25+i*.18),radius=s*(.54+i*.025);
    V root=axis(y),first=root.add(Math.cos(start)*radius,1,Math.sin(start)*radius);
    limb(root,first,.95,.55);V prev=first;
    for(int k=0;k<=24;k++) {
     double t=k/24d,a=start+t*Math.PI*1.25,rr=radius*(1-.32*t);
     V center=root.add(Math.cos(a)*rr,1+h*.35*t,Math.sin(a)*rr);
     line(prev,center,.38,Material.WOOD);prev=center;
     double width=Math.sin(t*Math.PI)*1.9+.35;
     for(double w=-width;w<=width;w+=.55)
      ball(center.add(Math.cos(a)*w,.55+Math.abs(w)*.35,Math.sin(a)*w),.65,.65,.65,Material.LEAF);
    }
   }
  }

  /** Auneth: a scarred hollow heart persists while younger leaders grow from its shoulders. */
  void renewal() {
   roots(ROOT,4.5);V heart=new V(.8,h*.27,.2);
   shell(heart,3,h*.27,2.8,Material.WOOD,true,false);
   V oldTip=new V(1.2,h*.58,1.1);
   curve(ROOT,new V(-2,h*.22,1.4),oldTip.add(-1,-2,1),oldTip,1.5,.8,Material.WOOD);
   for(int i=0;i<n;i++) {
    double a=angle(i,n);
    if(Math.sin(a)<-.5)a=Math.cos(a)>0?-.45:Math.PI+.45;
    V node=heart.add(Math.cos(a)*2.2,h*.12,Math.sin(a)*2);
    limb(heart.add(Math.cos(a)*1.7,-h*.19,Math.sin(a)*1.6),node,.85,.6);
    V tip=radial(a,s*(.6+wiggle()*.12),h*(.67+i%3*.09));
    bough(node,tip,2.6+wiggle()*.4);
   }
   for(int i=0;i<3;i++)ball(heart.add((i-1)*.8,-h*.1+i*.45,1.7),.85,1,.7,Material.FRUIT);
  }
 }
 private FantasyShapes() {}
}
