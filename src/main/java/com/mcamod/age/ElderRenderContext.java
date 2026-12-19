package com.mcamod.age;

/**
 * Per-render-thread hand-over values for MCA's layer callbacks that do not receive the full
 * {@code VillagerVisuals}. The face skin and blink skin are requested from separate hooks, and
 * the clothing tint is applied at the inner {@code renderModel} call.
 */
public final class ElderRenderContext {
    private static final ThreadLocal<String> POOL = new ThreadLocal<>();
    private static final ThreadLocal<Integer> CLOTHES_AGE = new ThreadLocal<>();

    private ElderRenderContext() {
    }

    public static void setPool(String pool) {
        if (pool == null) {
            POOL.remove();
        } else {
            POOL.set(pool);
        }
    }

    public static String pool() {
        return POOL.get();
    }

    public static void setClothesAge(int age) {
        CLOTHES_AGE.set(age);
    }

    public static int clothesAge() {
        Integer age = CLOTHES_AGE.get();
        return age == null ? 0 : age;
    }

    public static void clearClothesAge() {
        CLOTHES_AGE.remove();
    }
}
