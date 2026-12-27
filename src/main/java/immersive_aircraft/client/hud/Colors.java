package immersive_aircraft.client.hud;

/** 1.12.2 port of upstream hud/Colors.java (ARGB32 colors). */
public class Colors {
    public static int colorBG = color(255, 215, 215, 215);
    public static int colorFG = color(255, 31, 31, 31);
    public static int colorFG2 = color(255, 191, 31, 31);
    public static int colorSD = color(127, 0, 0, 0);
    public static int colorG = color(191, 255, 255, 255);

    public static int colorLt0 = color(255, 127, 127, 127);
    public static int colorLt1 = color(255, 255, 0, 0);
    public static int colorLt2 = color(255, 255, 191, 0);
    public static int colorLt3 = color(255, 191, 191, 191);

    public static int colorHD1 = color(255, 191, 0, 0);
    public static int colorHD2 = color(255, 191, 127, 0);

    public static int colorL1 = color(255, 188, 212, 245);
    public static int colorL2 = color(255, 201, 144, 100);
    public static int colorL3 = color(255, 172, 230, 130);

    public static int color(int a, int r, int g, int b) {
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
