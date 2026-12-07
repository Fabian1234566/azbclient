package pl.azb.client;

public class Colors {
    public static final String[] NAMES = {
        "Fiolet", "Czerwony", "Pomarancz", "Zolty", "Zielony", "Cyjan", "Niebieski", "Rozowy", "Bialy", "Teczowy"
    };
    private static final int[] RGB = {
        0xB388FF, 0xFF5252, 0xFFAB40, 0xFFEB3B, 0x69F0AE, 0x18FFFF, 0x448AFF, 0xFF80AB, 0xFFFFFF
    };
    public static final int COUNT = NAMES.length;

    /** Aktualny motyw (kolor akcentu menu i HUD). */
    public static int themeIndex = 0;

    public static int accent(float offset) {
        return 0xFF000000 | get(themeIndex, offset);
    }

    public static int get(int index) { return get(index, 0f); }

    /** offset 0..1 przesuwa odcien przy trybie teczowym */
    public static int get(int index, float offset) {
        if (index >= 0 && index < RGB.length) return RGB[index];
        float h = ((System.currentTimeMillis() % 3000L) / 3000f + offset) % 1f;
        return hsv(h);
    }

    private static int hsv(float h) {
        int i = (int) (h * 6f);
        float f = h * 6f - i;
        float q = 1f - f;
        float r, g, b;
        switch (i % 6) {
            case 0: r = 1; g = f; b = 0; break;
            case 1: r = q; g = 1; b = 0; break;
            case 2: r = 0; g = 1; b = f; break;
            case 3: r = 0; g = q; b = 1; break;
            case 4: r = f; g = 0; b = 1; break;
            default: r = 1; g = 0; b = q; break;
        }
        return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }
}
