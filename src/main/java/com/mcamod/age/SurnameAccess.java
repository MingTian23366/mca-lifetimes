package com.mcamod.age;

/** The family surname stored on a Chinese-named villager. */
public interface SurnameAccess {
    String mcaage$surname();

    void mcaage$setSurname(String surname);

    boolean mcaage$surnameLocked();

    void mcaage$setSurnameLocked(boolean locked);
}
