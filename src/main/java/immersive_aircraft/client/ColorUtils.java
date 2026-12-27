package immersive_aircraft.client;

/** 1.12.2 port of upstream ColorUtils. */
public class ColorUtils {
    public static int[] hexToRGB(int color) {
        int r = (color & 0xff0000) >> 16;
        int g = (color & 0x00ff00) >> 8;
        int b = (color & 0x0000ff);
        return new int[]{r, g, b};
    }

    public static float[] hexToDecimalRGB(int color) {
        float r = ((color & 0xff0000) >> 16) / 255.0f;
        float g = ((color & 0x00ff00) >> 8) / 255.0f;
        float b = (color & 0x0000ff) / 255.0f;
        return new float[]{r, g, b};
    }
}
