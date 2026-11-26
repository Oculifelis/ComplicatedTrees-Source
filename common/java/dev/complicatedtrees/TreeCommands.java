package dev.complicatedtrees;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;
public final class TreeCommands {
 public static void register(CommandDispatcher<CommandSourceStack> dispatcher){
  dispatcher.register(Commands.literal("trees")
   .executes(c->{c.getSource().sendSuccess(()->Component.literal("Hold a sapling in your other hand and use the analyzer on the ground. Plant the genetic stock near working bees. Grafter: use on pollinated leaves. /trees species | crosses | stock <species> (Creative)"),false);return 1;})
   .then(Commands.literal("species").executes(c->{c.getSource().sendSuccess(()->Component.literal(String.join(", ",Definitions.current().species().keySet())),false);return 1;}))
   .then(Commands.literal("crosses").executes(c->{for(var r:Definitions.current().breeds())c.getSource().sendSuccess(()->Component.literal(r.first()+" + "+r.second()+" -> "+r.result()+" ("+Math.round(r.chance()*100)+"%, priority "+r.priority()+")"),false);return 1;}))
   .then(Commands.literal("stock").requires(s->s.getPlayer()!=null&&s.getPlayer().isCreative())
    .then(Commands.argument("species",StringArgumentType.greedyString()).suggests((c,b)->{Definitions.current().species().keySet().forEach(b::suggest);return b.buildFuture();}).executes(c->{
     var s=Definitions.current().species().get(StringArgumentType.getString(c,"species"));if(s==null){c.getSource().sendFailure(Component.literal("Unknown tree species"));return 0;}
     var player=c.getSource().getPlayerOrException();var stack=Port.stock(Genome.defaults(s).analyze());if(!player.addItem(stack))player.drop(stack,false);return 1;
    }))));
 }
}
