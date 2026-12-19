package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Death messages and the persistent obituary queue.
 *
 * <p>A death near a player is buffered for twenty ticks: fewer than five deaths are shown one by
 * one, five or more become one digest. Historical deaths go into the persistent queue and are
 * delivered when a player next comes near, or on login. Entries carry the owner UUID and the exact
 * death clock, so a crash or a chunk reload cannot produce the same obituary twice.</p>
 */
public final class DeathNotice {
    private static final double WITNESS_RADIUS_SQR = 32.0 * 32.0;
    private static final double FLUSH_RADIUS_SQR = 64.0 * 64.0;
    private static final int MAX_PENDING = 50;
    private static final int SAVE_INTERVAL_TICKS = 6_000;
    private static final int FLUSH_INTERVAL_TICKS = 40;
    private static final int WITNESS_BUFFER_TICKS = 20;
    private static final int DIGEST_THRESHOLD = 5;
    private static final int DIGEST_NAMES = 10;
    private static final int FILE_VERSION = 2;
    private static final String FILE_NAME = "mca-age_obituaries.dat";

    /** Under 19 this one fixed sentence is used: a child death never rolls the adult pools. */
    private static final String CHILD_LINE = "mcaage.death.line.child";

    private static final String[] MID_LINES = {
            "mcaage.death.line.mid.1",
            "mcaage.death.line.mid.2",
            "mcaage.death.line.mid.3"
    };
    private static final String[] OLD_LINES = {
            "mcaage.death.line.old.1",
            "mcaage.death.line.old.2",
            "mcaage.death.line.old.3",
            "mcaage.death.line.old.4",
            "mcaage.death.line.old.5"
    };
    private static final String[] HIGH_LINES = {
            "mcaage.death.line.high.1",
            "mcaage.death.line.high.2",
            "mcaage.death.line.high.3",
            "mcaage.death.line.high.4",
            "mcaage.death.line.high.5",
            "mcaage.death.line.high.6"
    };
    /** Battle deaths get their own pool so 阵亡 never reads like a peaceful passing. */
    private static final String[] BATTLE_LINES = {
            "mcaage.death.line.battle.1",
            "mcaage.death.line.battle.2",
            "mcaage.death.line.battle.3",
            "mcaage.death.line.battle.4",
            "mcaage.death.line.battle.5"
    };
    private static final String MONSTER_LINE = "mcaage.death.line.monster";
    private static final String SLAIN_LINE = "mcaage.death.line.slain";
    private static final String ACCIDENT_FALL = "mcaage.death.line.accident.fall";
    private static final String ACCIDENT_FIRE = "mcaage.death.line.accident.fire";
    private static final String ACCIDENT_LAVA = "mcaage.death.line.accident.lava";
    private static final String ACCIDENT_DROWN = "mcaage.death.line.accident.drown";
    private static final String ACCIDENT_STARVE = "mcaage.death.line.accident.starve";
    private static final String ACCIDENT_SUFFOCATE = "mcaage.death.line.accident.suffocate";
    private static final String ACCIDENT_VOID = "mcaage.death.line.accident.void";
    private static final String ACCIDENT_EXPLOSION = "mcaage.death.line.accident.explosion";
    private static final String ACCIDENT_GENERIC = "mcaage.death.line.accident.generic";
    private static final Set<String> KNOWN_LINES = new LinkedHashSet<>();

    static {
        KNOWN_LINES.add(CHILD_LINE);
        KNOWN_LINES.addAll(Arrays.asList(MID_LINES));
        KNOWN_LINES.addAll(Arrays.asList(OLD_LINES));
        KNOWN_LINES.addAll(Arrays.asList(HIGH_LINES));
        KNOWN_LINES.addAll(Arrays.asList(BATTLE_LINES));
        KNOWN_LINES.add(MONSTER_LINE);
        KNOWN_LINES.add(SLAIN_LINE);
        KNOWN_LINES.add(ACCIDENT_FALL);
        KNOWN_LINES.add(ACCIDENT_FIRE);
        KNOWN_LINES.add(ACCIDENT_LAVA);
        KNOWN_LINES.add(ACCIDENT_DROWN);
        KNOWN_LINES.add(ACCIDENT_STARVE);
        KNOWN_LINES.add(ACCIDENT_SUFFOCATE);
        KNOWN_LINES.add(ACCIDENT_VOID);
        KNOWN_LINES.add(ACCIDENT_EXPLOSION);
        KNOWN_LINES.add(ACCIDENT_GENERIC);
        KNOWN_LINES.add("mcaage.death.line.left");
    }

    /** Last chosen index per band, used to avoid the same sentence twice in a row. */
    private static final int[] LAST_LINE = {-1, -1, -1, -1};
    private static final List<Entry> PENDING = new ArrayList<>();
    private static final Map<UUID, WitnessBuffer> WITNESS = new HashMap<>();
    private static MinecraftServer server;
    private static boolean dirty;

    private record Entry(ResourceKey<Level> dimension, double x, double y, double z,
                         String name, int age, String lineKey, long day,
                         UUID owner, long deathClock) {
    }

    public enum Cause {
        NATURAL, BATTLE, MONSTER, ACCIDENT, SLAIN
    }

    private static final class WitnessBuffer {
        private final List<Entry> entries = new ArrayList<>();
        private final int startedAt;

        private WitnessBuffer(int startedAt) {
            this.startedAt = startedAt;
        }
    }

    private DeathNotice() {
    }

    /** A new server/world must not inherit obituaries or line history from the previous one. */
    public static void reset() {
        synchronized (PENDING) {
            PENDING.clear();
            WITNESS.clear();
            server = null;
            dirty = false;
            Arrays.fill(LAST_LINE, -1);
        }
    }

    /** Reads the queue after the world directory is available. */
    public static void load(MinecraftServer minecraftServer) {
        synchronized (PENDING) {
            server = minecraftServer;
            PENDING.clear();
            WITNESS.clear();
            dirty = false;
            Path file = file(minecraftServer);
            if (file == null || !Files.isRegularFile(file)) {
                return;
            }

            CompoundTag root;
            try {
                root = NbtIo.readCompressed(file, NbtAccounter.defaultQuota());
            } catch (IOException | RuntimeException e) {
                McaAgeMod.log("Could not read obituaries from {}: {}", file, e.toString());
                backup(file, ".corrupt");
                return;
            }

            int version = root.getIntOr("version", 0);
            if (version > FILE_VERSION) {
                McaAgeMod.log("Obituary file {} has newer version {}; backing it up",
                        file, version);
                backup(file, ".bak");
                return;
            }

            ListTag list = root.getListOrEmpty("entries");
            for (Tag raw : list) {
                if (!(raw instanceof CompoundTag tag)) {
                    continue;
                }
                Entry entry = readEntry(tag, minecraftServer);
                if (entry != null && !containsLocked(entry)) {
                    PENDING.add(entry);
                }
            }
            while (PENDING.size() > MAX_PENDING) {
                PENDING.remove(0);
            }

            if (version < FILE_VERSION) {
                dirty = true;
            }
            if (!PENDING.isEmpty()) {
                McaAgeMod.log("Loaded {} obituary entries from {}", PENDING.size(), file);
            }
        }
        if (dirty) {
            save();
        }
    }

    /** Flushes periodically and delivers nearby entries to every eligible player. */
    public static void tick(MinecraftServer minecraftServer) {
        if (minecraftServer == null) {
            return;
        }
        if (minecraftServer.getTickCount() % SAVE_INTERVAL_TICKS == 0) {
            save();
        }
        tickWitness(minecraftServer);
        if (PENDING.isEmpty() || minecraftServer.getTickCount() % FLUSH_INTERVAL_TICKS != 0) {
            return;
        }
        if (DeathSettlementBudget.recentlySettled(minecraftServer.getTickCount(),
                FLUSH_INTERVAL_TICKS)) {
            // A historical batch is still being settled; wait so its digest stays one message.
            return;
        }
        List<ServerPlayer> players = minecraftServer.getPlayerList().getPlayers();
        if (players.isEmpty()) {
            return;
        }

        Map<ServerPlayer, List<Entry>> deliveries = new LinkedHashMap<>();
        for (ServerPlayer player : players) {
            deliveries.put(player, new ArrayList<>());
        }
        Set<Entry> reached = new LinkedHashSet<>();
        synchronized (PENDING) {
            for (Entry entry : PENDING) {
                for (ServerPlayer player : players) {
                    if (!player.level().dimension().equals(entry.dimension())) {
                        continue;
                    }
                    if (distanceSqr(player, entry) <= FLUSH_RADIUS_SQR) {
                        deliveries.get(player).add(entry);
                        reached.add(entry);
                    }
                }
            }
            if (reached.isEmpty()) {
                return;
            }
        }

        for (Map.Entry<ServerPlayer, List<Entry>> delivery : deliveries.entrySet()) {
            sendBatch(delivery.getKey(), delivery.getValue(), false);
        }
        synchronized (PENDING) {
            PENDING.removeAll(reached);
            dirty = true;
        }
        save();
    }

    /** Sends the buffered witnessed deaths after their twenty-tick window. */
    private static void tickWitness(MinecraftServer minecraftServer) {
        if (WITNESS.isEmpty()) {
            return;
        }
        int now = minecraftServer.getTickCount();
        Iterator<Map.Entry<UUID, WitnessBuffer>> iterator = WITNESS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, WitnessBuffer> item = iterator.next();
            if (now - item.getValue().startedAt < WITNESS_BUFFER_TICKS) {
                continue;
            }
            ServerPlayer player = minecraftServer.getPlayerList().getPlayer(item.getKey());
            if (player != null && !item.getValue().entries.isEmpty()) {
                sendBatch(player, item.getValue().entries, true);
            } else {
                // The witness disconnected inside the buffer window. Do not silently drop the
                // obituary; queue it like an offline death so it arrives on the next login.
                for (Entry entry : item.getValue().entries) {
                    enqueue(entry);
                }
            }
            iterator.remove();
        }
    }

    /**
     * A graceful shutdown can happen before the twenty-tick witness buffer is flushed. Move those
     * entries into the persistent queue so the last deaths before a stop are not lost.
     */
    public static void flushWitness() {
        synchronized (PENDING) {
            if (WITNESS.isEmpty()) {
                return;
            }
            for (WitnessBuffer buffer : WITNESS.values()) {
                for (Entry entry : buffer.entries) {
                    enqueue(entry);
                }
            }
            WITNESS.clear();
        }
    }

    /**
     * Called on login. With cross-dimension delivery enabled, every pending obituary is delivered
     * regardless of the player's dimension; otherwise the old same-dimension 256-block rule stays.
     */
    public static void tryFlush(ServerPlayer player, double radius) {
        if (player == null || PENDING.isEmpty()) {
            return;
        }
        List<Entry> reached = new ArrayList<>();
        double limit = radius * radius;
        synchronized (PENDING) {
            for (Entry entry : PENDING) {
                boolean crossDimension = ElderConfig.crossDimensionObituary;
                boolean sameDimension = player.level().dimension().equals(entry.dimension());
                if (crossDimension || (sameDimension && distanceSqr(player, entry) <= limit)) {
                    reached.add(entry);
                }
            }
            if (reached.isEmpty()) {
                return;
            }
        }
        sendBatch(player, reached, false);
        synchronized (PENDING) {
            PENDING.removeAll(reached);
            dirty = true;
        }
        save();
    }

    /** True when a non-spectator player is close enough to see this death now. */
    public static boolean hasWitness(VillagerEntityMCA villager) {
        if (villager == null || !(villager.level() instanceof ServerLevel level)) {
            return false;
        }
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.distanceToSqr(villager) <= WITNESS_RADIUS_SQR) {
                return true;
            }
        }
        return false;
    }

    /** Old age, not a wound. A stale last-damage source must never turn a natural death into 战死. */
    public static void record(VillagerEntityMCA villager, int age, int lifespan, long deathClock,
                              boolean historical) {
        record(villager, age, lifespan, deathClock, historical, Cause.NATURAL, null);
    }

    /**
     * Death with an explicit cause. The caller knows the killing source; after the entity has been
     * removed, {@code getLastDamageSource()} is not always safe to read.
     */
    public static void record(VillagerEntityMCA villager, int age, int lifespan, long deathClock,
                              boolean historical, Cause cause, DamageSource source) {
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }
        int safeAge = Math.max(0, Math.min(100, age));
        long clock = deathClock >= 0L ? deathClock : AgeClock.clock(level);
        String name = villager.getName().getString();

        List<ServerPlayer> witnesses = level.getPlayers(player ->
                !player.isSpectator() && player.distanceToSqr(villager) <= WITNESS_RADIUS_SQR);
        // A death with no witness is delivered later under the "missed" prefix, so the line pool
        // itself stays shared between witnessed and missed deaths.
        String lineKey = lineKey(cause, safeAge, source, villager.getRandom());
        Entry entry = entry(level, villager, name, safeAge, lineKey, clock);
        if (!historical && !witnesses.isEmpty()) {
            synchronized (PENDING) {
                if (server == null) {
                    server = level.getServer();
                }
                for (ServerPlayer player : witnesses) {
                    addWitnessLocked(player, entry);
                }
            }
            McaAgeMod.debug("{} passed away at {} years near {} player(s)",
                    name, safeAge, witnesses.size());
            return;
        }

        enqueue(entry);
        synchronized (PENDING) {
            if (server == null) {
                server = level.getServer();
            }
        }
        McaAgeMod.debug("{} passed away out of sight at {} years (lifespan {})",
                name, safeAge, lifespan);
    }

    /** Classifies a death while the damage source is still available. */
    public static Cause causeOf(VillagerEntityMCA villager, DamageSource source) {
        if (SoldierService.battleDeath(villager, source)) {
            return Cause.BATTLE;
        }
        if (SoldierService.hostileKill(villager, source)) {
            return Cause.MONSTER;
        }
        if (source == null) {
            return Cause.NATURAL;
        }
        return source.getEntity() instanceof LivingEntity ? Cause.SLAIN : Cause.ACCIDENT;
    }

    /** Historical death: never shown as a live death, always queued with the death-time age. */
    public static void recordHistorical(VillagerEntityMCA villager, int age, int lifespan,
                                        long deathClock) {
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }
        synchronized (PENDING) {
            if (server == null) {
                server = level.getServer();
            }
        }
        int safeAge = Math.max(0, Math.min(100, age));
        long clock = deathClock >= 0L ? deathClock : AgeClock.clock(level);
        Entry entry = entry(level, villager, villager.getName().getString(), safeAge,
                pickLine(safeAge, villager.getRandom()), clock);
        enqueue(entry);
        McaAgeMod.debug("{} was recorded historically at {} years (lifespan {})",
                villager.getName().getString(), safeAge, lifespan);
    }

    private static Entry entry(ServerLevel level, VillagerEntityMCA villager, String name,
                               int age, String lineKey, long clock) {
        long day = clock >= 0L
                ? Math.floorDiv(clock, AgeClock.TICKS_PER_DAY)
                : AgeClock.day(level);
        return new Entry(level.dimension(), villager.getX(), villager.getY(), villager.getZ(),
                name, age, lineKey, day, villager.getUUID(), clock);
    }

    /** Adds one witnessed death once. A retry must not put the same line in the buffer twice. */
    private static void addWitnessLocked(ServerPlayer player, Entry entry) {
        WitnessBuffer buffer = WITNESS.computeIfAbsent(player.getUUID(),
                ignored -> new WitnessBuffer(server == null ? 0 : server.getTickCount()));
        for (Entry existing : buffer.entries) {
            if (sameDeath(existing, entry)) {
                return;
            }
        }
        buffer.entries.add(entry);
    }

    private static void enqueue(Entry entry) {
        synchronized (PENDING) {
            if (containsLocked(entry)) {
                return;
            }
            if (PENDING.size() >= MAX_PENDING) {
                PENDING.remove(0);
            }
            PENDING.add(entry);
            dirty = true;
        }
    }

    private static boolean containsLocked(Entry candidate) {
        for (Entry entry : PENDING) {
            if (sameDeath(entry, candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sameDeath(Entry left, Entry right) {
        if (left.owner() != null && right.owner() != null) {
            return left.owner().equals(right.owner()) && left.deathClock() == right.deathClock();
        }
        // Legacy entries written before UUID/deathClock existed. Include position and dimension
        // so two same-named villagers dying on the same day are not merged into one obituary.
        return left.name().equals(right.name())
                && left.day() == right.day()
                && left.dimension().equals(right.dimension())
                && left.x() == right.x()
                && left.y() == right.y()
                && left.z() == right.z();
    }

    /** Forces a write when the server is stopping. */
    public static void save() {
        synchronized (PENDING) {
            if (server == null || !dirty) {
                return;
            }
            Path file = file(server);
            if (file == null) {
                return;
            }
            try {
                Path parent = file.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                CompoundTag root = new CompoundTag();
                root.putInt("version", FILE_VERSION);
                ListTag list = new ListTag();
                for (Entry entry : PENDING) {
                    list.add(writeEntry(entry));
                }
                root.put("entries", list);

                Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
                NbtIo.writeCompressed(root, temporary);
                try {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException atomicFailure) {
                    // Some Windows filesystems reject ATOMIC_MOVE when the target exists.  A
                    // normal replace is still safe here: the NBT file is small and the next
                    // periodic save can repair it if the process dies mid-move.
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
                }
                dirty = false;
                McaAgeMod.debug("Saved {} obituary entries to {}", PENDING.size(), file);
            } catch (IOException | RuntimeException e) {
                McaAgeMod.log("Could not save obituaries to {}: {}", file, e.toString());
            }
        }
    }

    private static void sendBatch(ServerPlayer player, List<Entry> entries, boolean witnessed) {
        if (entries.isEmpty()) {
            return;
        }
        if (entries.size() >= DIGEST_THRESHOLD) {
            player.sendSystemMessage(witnessed ? witnessDigest(entries) : digest(entries));
            return;
        }
        for (Entry entry : entries) {
            Component death = line(safeLineKey(entry.lineKey()), entry.name(), entry.age());
            MutableComponent line = witnessed
                    ? Component.translatable("mcaage.death.witness", death)
                    : Component.translatable("mcaage.death.missed", death);
            player.sendSystemMessage(line.withStyle(ChatFormatting.GRAY));
        }
    }

    private static Component digest(List<Entry> entries) {
        return digest(entries, "mcaage.death.digest.head", "mcaage.death.digest.more",
                ChatFormatting.DARK_GRAY);
    }

    private static Component witnessDigest(List<Entry> entries) {
        return digest(entries, "mcaage.death.witness.digest.head",
                "mcaage.death.witness.digest.more", ChatFormatting.DARK_GRAY);
    }

    private static Component digest(List<Entry> entries, String headKey, String moreKey,
                                    ChatFormatting color) {
        int shown = Math.min(DIGEST_NAMES, entries.size());
        MutableComponent names = Component.empty();
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                names.append(Component.translatable("mcaage.death.digest.separator"));
            }
            Entry entry = entries.get(i);
            names.append(Component.translatable("mcaage.death.digest.entry",
                    entry.name(), Integer.toString(entry.age())));
        }

        MutableComponent out = Component.translatable(headKey,
                Integer.toString(entries.size()), names);
        if (entries.size() > shown) {
            out.append(Component.translatable(moreKey,
                    Integer.toString(entries.size() - shown)));
        }
        return out.withStyle(color);
    }

    private static MutableComponent line(String lineKey, String name, int age) {
        return Component.translatable(safeLineKey(lineKey), name, ageText(age));
    }

    /**
     * Obituary ages read lighter than the tombstone. 夭折 is carved into stone, not said in chat,
     * and 享年 only starts once the villager was an adult.
     */
    private static Component ageText(int age) {
        if (age < 1) {
            return Component.translatable("mcaage.death.age.infant");
        }
        if (age < Lifetimes.ADULT_AGE) {
            return Component.translatable("mcaage.death.age.young", Integer.toString(age));
        }
        return Component.translatable("mcaage.death.age.enjoyed", Integer.toString(age));
    }

    private static String lineKey(Cause cause, int age, DamageSource source, RandomSource random) {
        return switch (cause) {
            case BATTLE -> pickBattleLine(random);
            case MONSTER -> MONSTER_LINE;
            case ACCIDENT -> accidentLine(source);
            case SLAIN -> SLAIN_LINE;
            case NATURAL -> pickLine(age, random);
        };
    }

    private static String accidentLine(DamageSource source) {
        if (source == null) {
            return ACCIDENT_GENERIC;
        }
        if (source.is(DamageTypes.LAVA)) {
            return ACCIDENT_LAVA;
        }
        if (source.is(DamageTypes.FALL)) {
            return ACCIDENT_FALL;
        }
        if (source.is(DamageTypeTags.IS_FIRE)) {
            return ACCIDENT_FIRE;
        }
        if (source.is(DamageTypes.DROWN)) {
            return ACCIDENT_DROWN;
        }
        if (source.is(DamageTypes.STARVE)) {
            return ACCIDENT_STARVE;
        }
        if (source.is(DamageTypes.IN_WALL)) {
            return ACCIDENT_SUFFOCATE;
        }
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            return ACCIDENT_VOID;
        }
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            return ACCIDENT_EXPLOSION;
        }
        return ACCIDENT_GENERIC;
    }

    private static String pickLine(int age, RandomSource random) {
        if (age < Lifetimes.ADULT_AGE) {
            return CHILD_LINE;
        }
        int band;
        String[] pool;
        if (age >= 90) {
            band = 2;
            pool = HIGH_LINES;
        } else if (age >= 75) {
            band = 1;
            pool = OLD_LINES;
        } else {
            band = 0;
            pool = MID_LINES;
        }
        int index = random.nextInt(pool.length);
        if (pool.length > 1 && index == LAST_LINE[band]) {
            index = (index + 1) % pool.length;
        }
        LAST_LINE[band] = index;
        return pool[index];
    }

    /** Battle-pool pick, kept independent of the age bands so a young soldier reads as 阵亡. */
    private static String pickBattleLine(RandomSource random) {
        int index = random.nextInt(BATTLE_LINES.length);
        if (BATTLE_LINES.length > 1 && index == LAST_LINE[3]) {
            index = (index + 1) % BATTLE_LINES.length;
        }
        LAST_LINE[3] = index;
        return BATTLE_LINES[index];
    }

    private static String safeLineKey(String key) {
        return key != null && KNOWN_LINES.contains(key) ? key : "mcaage.death.line.left";
    }

    private static double distanceSqr(ServerPlayer player, Entry entry) {
        double dx = player.getX() - entry.x();
        double dy = player.getY() - entry.y();
        double dz = player.getZ() - entry.z();
        return dx * dx + dy * dy + dz * dz;
    }

    private static CompoundTag writeEntry(Entry entry) {
        CompoundTag tag = new CompoundTag();
        tag.putString("name", entry.name());
        tag.putInt("age", entry.age());
        tag.putString("line", entry.lineKey());
        tag.putString("dimension", entry.dimension().identifier().toString());
        tag.putDouble("x", entry.x());
        tag.putDouble("y", entry.y());
        tag.putDouble("z", entry.z());
        tag.putLong("day", entry.day());
        if (entry.owner() != null) {
            tag.putString("owner", entry.owner().toString());
            tag.putLong("deathClock", entry.deathClock());
        }
        return tag;
    }

    private static Entry readEntry(CompoundTag tag, MinecraftServer minecraftServer) {
        String name = tag.getStringOr("name", "");
        int age = tag.getIntOr("age", 0);
        String lineKey = tag.getStringOr("line", "");
        String dimensionText = tag.getStringOr("dimension", "");
        if (name.isEmpty() || age < 0 || lineKey.isEmpty() || dimensionText.isEmpty()
                || !tag.contains("x") || !tag.contains("y") || !tag.contains("z")) {
            return null;
        }
        Identifier id = Identifier.tryParse(dimensionText);
        if (id == null) {
            return null;
        }
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, id);
        if (minecraftServer.getLevel(dimension) == null) {
            return null;
        }
        UUID owner = null;
        String ownerText = tag.getStringOr("owner", "");
        if (!ownerText.isEmpty()) {
            try {
                owner = UUID.fromString(ownerText);
            } catch (IllegalArgumentException ignored) {
                owner = null;
            }
        }
        return new Entry(dimension, tag.getDoubleOr("x", 0.0), tag.getDoubleOr("y", 0.0),
                tag.getDoubleOr("z", 0.0), name, Math.min(100, age),
                safeLineKey(lineKey), tag.getLongOr("day", 0L), owner,
                tag.getLongOr("deathClock", -1L));
    }

    private static Path file(MinecraftServer minecraftServer) {
        try {
            return minecraftServer.getWorldPath(LevelResource.DATA).resolve(FILE_NAME);
        } catch (RuntimeException e) {
            McaAgeMod.log("Could not resolve the world data directory: {}", e.toString());
            return null;
        }
    }

    private static void backup(Path file, String suffix) {
        Path target = file.resolveSibling(file.getFileName() + suffix);
        try {
            Files.move(file, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            McaAgeMod.log("Could not back up {} to {}: {}", file, target, e.toString());
        }
    }
}
