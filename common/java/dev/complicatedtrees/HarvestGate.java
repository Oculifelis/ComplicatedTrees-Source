package dev.complicatedtrees;
/** Loot previews must not consume a real pollinated leaf. */
public final class HarvestGate {
 private static final ThreadLocal<Integer> DEPTH=ThreadLocal.withInitial(()->0);
 public static void begin(){DEPTH.set(DEPTH.get()+1);}
 public static void end(){DEPTH.set(Math.max(0,DEPTH.get()-1));}
 public static boolean active(){return DEPTH.get()>0;}
}
