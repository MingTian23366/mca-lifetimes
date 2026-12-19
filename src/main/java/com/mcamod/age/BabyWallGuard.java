package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.server.world.data.FamilyTreeNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

import java.util.UUID;

/**
 * Pulls a baby out of a solid block without moving it across dimensions.
 *
 * <p>MCA babies are short enough to be pushed into a wall by a closing door or a piston. The
 * search is deliberately small: the current block, one and two blocks up, the eight neighbours
 * and their upper half, then the mother's feet. If none of those has room, the baby stays where it
 * is and only the wall damage is suppressed.</p>
 */
public final class BabyWallGuard {
    private BabyWallGuard() {
    }

    public static boolean rescue(VillagerEntityMCA baby) {
        if (!ElderConfig.babyWallGuard || baby == null || !baby.isAlive()
                || !BabyFeed.isBaby(baby) || baby.isPassenger() || baby.isVehicle()
                || !(baby.level() instanceof ServerLevel level) || !baby.isInWall()) {
            return false;
        }

        BlockPos origin = baby.blockPosition();
        if (tryMove(level, baby, origin)) {
            return true;
        }
        for (int dy = 1; dy <= 2; dy++) {
            if (tryMove(level, baby, origin.above(dy))) {
                return true;
            }
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos side = origin.relative(direction);
            if (tryMove(level, baby, side) || tryMove(level, baby, side.above())) {
                return true;
            }
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (direction.getAxis() == Direction.Axis.X) {
                continue;
            }
            for (Direction other : Direction.Plane.HORIZONTAL) {
                if (other.getAxis() == Direction.Axis.Z) {
                    continue;
                }
                BlockPos corner = origin.offset(direction.getStepX() + other.getStepX(), 0,
                        direction.getStepZ() + other.getStepZ());
                if (tryMove(level, baby, corner) || tryMove(level, baby, corner.above())) {
                    return true;
                }
            }
        }

        FamilyTreeNode node = baby.getRelationships().getFamilyEntry();
        if (node == null || !FamilyTreeNode.isValid(node.mother())) {
            return false;
        }
        UUID motherId = node.mother();
        Entity mother = level.getEntity(motherId);
        if (mother == null || mother == baby) {
            return false;
        }
        BlockPos motherPos = mother.blockPosition();
        return tryMove(level, baby, motherPos) || tryMove(level, baby, motherPos.above());
    }

    private static boolean tryMove(ServerLevel level, VillagerEntityMCA baby, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
            return false;
        }

        double dx = pos.getX() + 0.5 - baby.getX();
        double dy = pos.getY() - baby.getY();
        double dz = pos.getZ() + 0.5 - baby.getZ();
        AABB box = baby.getBoundingBox().move(dx, dy, dz);
        if (!level.noCollision(baby, box)) {
            return false;
        }

        baby.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        baby.getNavigation().stop();
        return true;
    }
}

