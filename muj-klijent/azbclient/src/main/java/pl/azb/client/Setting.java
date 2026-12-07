package pl.azb.client;

/** Jedno ustawienie liczbowe modulu (zmieniasz kolkiem myszy w menu). */
public class Setting {
    public final String name;
    public float value;
    public final float min, max, step;

    public Setting(String name, float value, float min, float max, float step) {
        this.name = name;
        this.value = value;
        this.min = min;
        this.max = max;
        this.step = step;
    }

    public void adjust(int dir) {
        float v = Math.round((value + dir * step) * 100f) / 100f;
        value = Math.max(min, Math.min(max, v));
    }

    public String text() {
        return value == Math.rint(value) ? Integer.toString((int) value) : String.format("%.2f", value);
    }
}
