package com.mcamod.age;

/** Per-villager storage used by the elder layered-hair system. */
public interface ElderHairAccess {

    String mcaage$elderHair();

    void mcaage$setElderHair(String style);

    OriginalHair mcaage$originalHair();

    void mcaage$setOriginalHair(OriginalHair original);

    boolean mcaage$hairNormalized();

    void mcaage$setHairNormalized(boolean normalized);

    /** Version of the male short-hair policy that has already been applied to this villager. */
    int mcaage$hairRev();

    void mcaage$setHairRev(int revision);

    /** True when a player picked this villager's hair in the editor and the age policy must not overwrite it. */
    boolean mcaage$hairOptOut();

    void mcaage$setHairOptOut(boolean optOut);
}
