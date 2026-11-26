package dev.treeqa;
import java.lang.instrument.*;
import java.security.ProtectionDomain;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
/** Test-process-only guard, installed before either loader or GLFW initializes. */
public final class QuietGuard {
 public static void premain(String args,Instrumentation instrumentation){
  instrumentation.addTransformer(new ClassFileTransformer(){
   @Override public byte[] transform(ClassLoader loader,String name,Class<?> type,ProtectionDomain domain,byte[] bytes){
    if(name==null||!name.equals("org/lwjgl/glfw/GLFW")&&!name.equals("org/lwjgl/openal/AL10"))return null;
    try{
     var node=new ClassNode();new ClassReader(bytes).accept(node,0);int guarded=0;
     for(var m:node.methods){
      if((m.access&(Opcodes.ACC_NATIVE|Opcodes.ACC_ABSTRACT))!=0)continue;
      boolean silence=name.endsWith("AL10")&&(m.name.equals("alSourcePlay")||m.name.equals("alSourcePlayv")||m.name.equals("nalSourcePlayv"));
      boolean hide=name.endsWith("GLFW")&&((m.name.equals("glfwShowWindow")||m.name.equals("glfwFocusWindow")||m.name.equals("glfwSetCursorPos")||m.name.equals("glfwSetInputMode")||m.name.equals("glfwRequestWindowAttention")));
      if((silence||hide)&&m.desc.endsWith(")V")){m.instructions.clear();m.tryCatchBlocks.clear();m.localVariables=null;m.visibleLocalVariableAnnotations=null;m.invisibleLocalVariableAnnotations=null;m.instructions.add(new InsnNode(Opcodes.RETURN));}
      if(name.endsWith("GLFW")&&(m.name.equals("glfwCreateWindow")||m.name.equals("nglfwCreateWindow"))){guarded++;
       var prefix=new InsnList();
       for(int hint:new int[]{0x00020001,0x00020004,0x0002000C}){prefix.add(new LdcInsnNode(hint));prefix.add(new InsnNode(Opcodes.ICONST_0));prefix.add(new MethodInsnNode(Opcodes.INVOKESTATIC,name,"glfwWindowHint","(II)V",false));}
       prefix.add(new LdcInsnNode("trees.qa.window.guarded"));prefix.add(new LdcInsnNode("true"));prefix.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"java/lang/System","setProperty","(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",false));prefix.add(new InsnNode(Opcodes.POP));m.instructions.insert(prefix);
      }
     }
     if(name.endsWith("GLFW")&&guarded==0)throw new IllegalStateException("No GLFW creation entry point guarded");
     var writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);node.accept(writer);System.out.println("TREES_QUIET_GUARD "+name);return writer.toByteArray();
    }catch(Throwable e){e.printStackTrace();Runtime.getRuntime().halt(75);return null;}
   }
  });
 }
}
