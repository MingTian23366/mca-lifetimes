package com.mcamod.age;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.EntityRelationship;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.conczin.mca.server.world.data.FamilyTreeNode;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Chinese villager names, restored for the 8.2 age model. A name is surname + given name; a child
 * inherits the father's surname, or the mother's when no father is recorded. Existing villagers
 * are never renamed, so old saves and family trees stay stable.
 */
public final class ChineseNames {
    private static final String RESOURCE = "/assets/mca-age/chinese_names.json";

    private static List<String> maleGiven = List.of();
    private static List<String> femaleGiven = List.of();
    private static List<String> surnames = List.of();
    private static List<String> compoundSurnames = List.of();
    private static boolean loaded;

    private ChineseNames() {
    }

    public static boolean isEnabled() {
        return switch (ElderConfig.chineseNamesMode) {
            case "chinese" -> true;
            case "english" -> false;
            default -> isGameLanguageChinese();
        };
    }

    /** Client language; a dedicated server has no client and therefore falls back to English. */
    public static boolean isGameLanguageChinese() {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) {
            return false;
        }
        try {
            Class<?> minecraftClass = Class.forName("net.minecraft.client.Minecraft");
            Object minecraft = minecraftClass.getMethod("getInstance").invoke(null);
            Object languageManager = minecraftClass.getMethod("getLanguageManager").invoke(minecraft);
            String selected = (String) languageManager.getClass().getMethod("getSelected")
                    .invoke(languageManager);
            return selected != null && selected.toLowerCase(Locale.ROOT).startsWith("zh");
        } catch (Throwable t) {
            McaAgeMod.log("Could not read the game language: {}", t.toString());
            return false;
        }
    }

    private static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        try (InputStream in = ChineseNames.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                McaAgeMod.log("Chinese name list is missing: {}", RESOURCE);
                return;
            }
            JsonElement root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            maleGiven = readList(root, "male");
            femaleGiven = readList(root, "female");
            surnames = readList(root, "surnames");
            compoundSurnames = readList(root, "compound");
        } catch (Exception e) {
            McaAgeMod.log("Could not read the Chinese name list: {}", e.toString());
        }
    }

    private static List<String> readList(JsonElement root, String key) {
        if (!root.isJsonObject()) {
            return List.of();
        }
        JsonElement element = root.getAsJsonObject().get(key);
        if (element == null || !element.isJsonArray()) {
            return List.of();
        }
        JsonArray array = element.getAsJsonArray();
        List<String> list = new ArrayList<>(array.size());
        for (JsonElement entry : array) {
            if (entry.isJsonPrimitive()) {
                String value = entry.getAsString().trim();
                if (!value.isEmpty()) {
                    list.add(value);
                }
            }
        }
        return Collections.unmodifiableList(list);
    }

    public static String pickName(Gender gender) {
        load();
        if (surnames.isEmpty()) {
            return null;
        }
        List<String> given = gender == Gender.FEMALE ? femaleGiven
                : gender == Gender.MALE ? maleGiven
                : ThreadLocalRandom.current().nextBoolean() ? maleGiven : femaleGiven;
        if (given.isEmpty()) {
            return null;
        }
        return pickSurname() + pick(given);
    }

    private static String pickSurname() {
        if (!compoundSurnames.isEmpty() && ThreadLocalRandom.current().nextInt(10) == 0) {
            return pick(compoundSurnames);
        }
        return pick(surnames);
    }

    private static String pick(List<String> list) {
        return list.get(ThreadLocalRandom.current().nextInt(list.size()));
    }

    public static boolean isChineseName(String name) {
        if (name == null) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) {
                return true;
            }
        }
        return false;
    }

    public static String surnameOf(String full) {
        load();
        String name = full == null ? "" : full.trim();
        if (name.isEmpty()) {
            return "";
        }
        for (String compound : compoundSurnames) {
            if (name.startsWith(compound) && name.length() > compound.length()) {
                return compound;
            }
        }
        return name.substring(0, 1);
    }

    public static String givenOf(String full) {
        String surname = surnameOf(full);
        String name = full == null ? "" : full.trim();
        return surname.isEmpty() ? name : name.substring(surname.length());
    }

    public static String inheritedSurname(EntityRelationship relationships, FamilyTreeNode self) {
        String fromFather = surnameOfParent(relationships, self.father());
        if (fromFather != null) {
            return fromFather;
        }
        return surnameOfParent(relationships, self.mother());
    }

    private static String surnameOfParent(EntityRelationship relationships, UUID id) {
        FamilyTreeNode parent = lookup(relationships, id);
        if (parent == null || parent.isPlayer() || !isChineseName(parent.getName())) {
            return null;
        }
        String surname = surnameOf(parent.getName());
        return surname.isEmpty() ? null : surname;
    }

    private static FamilyTreeNode lookup(EntityRelationship relationships, UUID id) {
        if (id == null || id.equals(new UUID(0L, 0L))) {
            return null;
        }
        return relationships.getFamilyTree().getOrEmpty(id).orElse(null);
    }

    /**
     * Keeps a child's surname consistent with the family tree. Idempotent; only names containing
     * Chinese characters are touched, so English and player-renamed villagers are never rewritten.
     */
    public static void applySurname(VillagerEntityMCA villager, EntityRelationship relationships,
                                    FamilyTreeNode self) {
        String name = self.getName();
        if (!isChineseName(name)) {
            return;
        }
        String given = givenOf(name);
        if (given.isEmpty()) {
            return;
        }
        String surname = surnameOf(name);
        if (villager instanceof SurnameAccess access) {
            if (access.mcaage$surnameLocked()) {
                return;
            }
            String stored = access.mcaage$surname();
            if (!stored.isEmpty() && !stored.equals(surname)) {
                // The visible surname no longer matches what this mod last applied. Treat it as a
                // manual rename (editor, name tag, command) and never overwrite it again.
                access.mcaage$setSurname(surname);
                access.mcaage$setSurnameLocked(true);
                return;
            }
        }
        String inherited = inheritedSurname(relationships, self);
        if (inherited != null && !inherited.isEmpty()) {
            surname = inherited;
        }
        if (surname.isEmpty()) {
            return;
        }
        String target = surname + given;
        if (!target.equals(name)) {
            self.setName(target);
        }
        if (villager instanceof SurnameAccess access) {
            access.mcaage$setSurname(surname);
        }
    }
}
