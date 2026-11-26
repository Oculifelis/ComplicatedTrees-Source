package dev.complicatedtrees;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.*;
public final class GeneticSapling extends Block {
 public GeneticSapling(Properties p){super(p);}
 @Override public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){return Block.box(2,0,2,14,15,14);}
}
