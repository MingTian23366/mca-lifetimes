package com.mcamod.age;

/** Implemented by the villager editor mixin so the native age slider can report its value. */
public interface EditorAgeHost {
    void mcaage$applyAge(int years);
}
