package com.mcamod.age;

import com.mcamod.age.mixin.ScreenInvoker;
import net.conczin.mca.client.gui.InteractScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.ArrayList;
import java.util.List;

/**
 * Column geometry shared by the two buttons this mod appends to MCA's interaction page.
 *
 * <p>MCA lays its own rows out at {@code x = width - 90}, 80 wide, 21 apart. Appended buttons copy
 * that column and stack under the lowest native row, so a native button hidden by a constraint
 * never leaves a hole. Both appended buttons anchor to the native floor and never to each other:
 * anchoring to each other made the pair creep down one row on every layout pass.</p>
 */
public final class ScreenButtons {

    static final int ROW_HEIGHT = 21;
    static final int NATIVE_WIDTH = 80;
    static final int NATIVE_RIGHT = 90;

    static final Component IMPRISON = Component.translatable("gui.button.imprison");
    static final Component RELEASE = Component.translatable("gui.button.release_prisoner");

    private ScreenButtons() {
    }

    private static final String IMPRISON_KEY = "gui.button.imprison";
    private static final String RELEASE_KEY = "gui.button.release_prisoner";

    /**
     * Translation key of a plain (argument-free) label; {@code null} for anything that has to be
     * resolved to text. Both appended buttons and MCA's own layout labels are plain translatables,
     * so comparing keys keeps the per-tick scan free of translation lookups and string copies.
     */
    private static String plainKey(Component message) {
        if (message == null) {
            return null;
        }
        if (message.getContents() instanceof TranslatableContents contents) {
            Object[] args = contents.getArgs();
            if (args == null || args.length == 0) {
                return contents.getKey();
            }
        }
        return null;
    }

    private static boolean own(Component message) {
        if (message == IMPRISON || message == RELEASE) {
            return true;
        }
        String key = plainKey(message);
        return IMPRISON_KEY.equals(key) || RELEASE_KEY.equals(key);
    }

    private static boolean same(Component left, Component right) {
        if (left == right) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        String leftKey = plainKey(left);
        if (leftKey != null) {
            String rightKey = plainKey(right);
            if (rightKey != null) {
                return leftKey.equals(rightKey);
            }
        }
        return left.getString().equals(right.getString());
    }

    static int columnX(InteractScreen screen) {
        return Math.max(4, screen.width - NATIVE_RIGHT);
    }

    /** Lowest visible native row, ignoring every button this mod added. */
    private static int nativeFloor(InteractScreen screen) {
        int lowest = Integer.MIN_VALUE;
        for (var child : screen.children()) {
            // Only real buttons form the native row. Labels and scroll containers may sit lower
            // than every button and used to push the appended pair into the bottom clamp.
            if (!(child instanceof Button button) || !button.visible) {
                continue;
            }
            if (own(button.getMessage())) {
                continue;
            }
            lowest = Math.max(lowest, button.getY());
        }
        return lowest;
    }

    /** Y for the {@code row}-th appended slot, {@code row} starting at 0. */
    static int rowY(InteractScreen screen, int row) {
        int floor = nativeFloor(screen);
        if (floor == Integer.MIN_VALUE) {
            return Math.max(4, 10 + ROW_HEIGHT * (row + 1));
        }
        return Math.min(floor + ROW_HEIGHT * (row + 1), screen.height - 24);
    }

    static Button find(InteractScreen screen, Component label) {
        for (var child : screen.children()) {
            if (child instanceof Button button && same(button.getMessage(), label)) {
                return button;
            }
        }
        return null;
    }

    /** Finds a button by the translation key it currently displays. */
    static Button findByKey(InteractScreen screen, String key) {
        if (key == null) {
            return null;
        }
        String label = null;
        for (var child : screen.children()) {
            if (!(child instanceof Button button)) {
                continue;
            }
            Component message = button.getMessage();
            if (key.equals(plainKey(message))) {
                return button;
            }
            // A button whose label was baked into a literal still matches on its visible text.
            if (plainKey(message) == null) {
                if (label == null) {
                    label = Component.translatable(key).getString();
                }
                if (message.getString().equals(label)) {
                    return button;
                }
            }
        }
        return null;
    }

    static int count(InteractScreen screen, Component label) {
        int count = 0;
        for (var child : screen.children()) {
            if (child instanceof Button button && same(button.getMessage(), label)) {
                count++;
            }
        }
        return count;
    }

    static void remove(InteractScreen screen, Component... labels) {
        List<Button> stale = null;
        for (var child : screen.children()) {
            if (!(child instanceof Button button)) {
                continue;
            }
            for (Component label : labels) {
                if (same(button.getMessage(), label)) {
                    if (stale == null) {
                        stale = new ArrayList<>(2);
                    }
                    stale.add(button);
                    break;
                }
            }
        }
        if (stale == null) {
            return;
        }
        for (Button button : stale) {
            ((ScreenInvoker) (Object) screen).mcaage$removeWidget(button);
        }
    }

    static void add(InteractScreen screen, Button button) {
        ((ScreenInvoker) (Object) screen).mcaage$addRenderableWidget(button);
    }
}
