package com.mcamod.age;

/**
 * Mixin-added age carrier on MCA's {@code VillagerVisuals} render snapshot.
 *
 * <p>MCA 8.2.2 removed the entity id from the snapshot, so elder render hooks read the numeric
 * age from the snapshot itself instead of looking the entity up by id every frame.</p>
 */
public interface ElderVisualsAge {

    int mcaage$visualAge();

    void mcaage$setVisualAge(int age);

    static int ageOf(Object visuals) {
        return visuals instanceof ElderVisualsAge holder ? holder.mcaage$visualAge() : 0;
    }
}