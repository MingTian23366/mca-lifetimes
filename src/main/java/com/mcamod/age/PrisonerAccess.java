package com.mcamod.age;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Prison state lives on the villager itself. That keeps the sentence and the original home with
 * the entity through chunk unloads and server restarts, without a global prisoner list to scan.
 */
public interface PrisonerAccess {

    boolean mcaage$isPrisoner();

    int mcaage$prisonBuildingId();

    BlockPos mcaage$prisonPos();

    BlockPos mcaage$prisonBed();

    /** Interior floor-cell bounds captured at intake; used when the building lookup fails. */
    BlockPos mcaage$prisonMin();

    BlockPos mcaage$prisonMax();

    long mcaage$prisonReleaseGameTime();

    ResourceKey<Level> mcaage$prisonDimension();

    GlobalPos mcaage$oldHome();

    void mcaage$setPrison(ResourceKey<Level> dimension, int buildingId, BlockPos pos,
                          BlockPos min, BlockPos max, long releaseGameTime, GlobalPos oldHome);

    void mcaage$setPrisonBed(BlockPos bed);

    /** Updates only the release stamp, used when a sentence is extended in place. */
    void mcaage$setPrisonRelease(long releaseGameTime);

    /** Transient counter: how many times the cross-dimension return teleport has failed. */
    int mcaage$prisonReturnFailures();

    void mcaage$setPrisonReturnFailures(int failures);

    /**
     * The death path clears the prison NBT before MCA copies the entity into its tombstone, so the
     * tombstone does not resurrect the villager as a prisoner. These transient bounds preserve the
     * cell location for the tombstone relocation that runs one server tick later.
     */
    void mcaage$markPrisonDeath(BlockPos min, BlockPos max);

    BlockPos mcaage$deathPrisonMin();

    BlockPos mcaage$deathPrisonMax();

    void mcaage$clearPrison();
}
