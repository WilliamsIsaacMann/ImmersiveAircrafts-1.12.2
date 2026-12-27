package immersive_aircraft.client.hud;

import net.minecraft.client.Minecraft;

/** 1.12.2 port of upstream hud/StringDrawer.java. */
public abstract class StringDrawer {
    private static final char[] REGULAR = new char[]{
            '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', '+', '-', '=', '(', ')'
    };
    private static final char[] SUPER = new char[]{
            '⁰', '¹', '²', '³', '⁴', '⁵', '⁶', '⁷', '⁸', '⁹', '⁺', '⁻', '⁼', '⁽', '⁾'
    };
    private static final char[] SUB = new char[]{
            '₀', '₁', '₂', '₃', '₄', '₅', '₆', '₇', '₈', '₉', '₊', '₋', '₌', '₍', '₎'
    };

    static void drawString1(HudCanvas context, Minecraft client, String text, int x, int y, int color, boolean dropShadow) {
        context.drawString(text, x + 1, y + 1, color, dropShadow);
    }

    static void drawString2(HudCanvas context, Minecraft client, String text, int x, int y, int color, boolean dropShadow) {
        context.drawString(text, x - context.stringWidth(text) / 2 - 1, y + 1, color, dropShadow);
    }

    static void drawString3(HudCanvas context, Minecraft client, String text, int x, int y, int color, boolean dropShadow) {
        context.drawString(text, x - context.stringWidth(text) - 2, y + 1, color, dropShadow);
    }

    static void drawString4(HudCanvas context, Minecraft client, String text, int x, int y, int color, boolean dropShadow) {
        context.drawString(text, x + 1, y - context.lineHeight() / 2 + 1, color, dropShadow);
    }

    static void drawString5(HudCanvas context, Minecraft client, String text, int x, int y, int color, boolean dropShadow) {
        context.drawString(text, x - context.stringWidth(text) / 2 - 1, y - context.lineHeight() / 2 + 1, color, dropShadow);
    }

    static void drawString6(HudCanvas context, Minecraft client, String text, int x, int y, int color, boolean dropShadow) {
        context.drawString(text, x - context.stringWidth(text) - 2, y - context.lineHeight() / 2 + 1, color, dropShadow);
    }

    static void drawString7(HudCanvas context, Minecraft client, String text, int x, int y, int color, boolean dropShadow) {
        context.drawString(text, x + 1, y - context.lineHeight() + 1, color, dropShadow);
    }

    static void drawString8(HudCanvas context, Minecraft client, String text, int x, int y, int color, boolean dropShadow) {
        context.drawString(text, x - context.stringWidth(text) / 2 - 1, y - context.lineHeight() + 1, color, dropShadow);
    }

    static void drawString9(HudCanvas context, Minecraft client, String text, int x, int y, int color, boolean dropShadow) {
        context.drawString(text, x - context.stringWidth(text) - 2, y - context.lineHeight() + 1, color, dropShadow);
    }

    static String toSuperScript(String s) {
        for (int i = 0; i < REGULAR.length; i++) {
            s = s.replace(REGULAR[i], SUPER[i]);
        }
        return s;
    }

    static String toSubScript(String s) {
        for (int i = 0; i < REGULAR.length; i++) {
            s = s.replace(REGULAR[i], SUB[i]);
        }
        return s;
    }
}
