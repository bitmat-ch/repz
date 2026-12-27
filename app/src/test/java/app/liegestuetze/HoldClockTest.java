package app.liegestuetze;

/** Prüft die Zeitmessung für Planks. Ohne Testframework, siehe ci.yml. */
public final class HoldClockTest {
    private static int failed = 0;

    private static void expect(String name, String got, String want) {
        boolean ok = got.equals(want);
        if (!ok) failed++;
        System.out.println((ok ? "ok      " : "FEHLER  ") + name + ": " + got + (ok ? "" : " (soll " + want + ")"));
    }

    /** Alle Signale bis endMs, Abfrage alle stepMs. */
    private static String cues(int target, long endMs, int stepMs) {
        HoldClock c = new HoldClock(0, target);
        String out = "";
        for (long t = 0; t <= endMs; t += stepMs) {
            int x = c.poll(t);
            if (x != HoldClock.NONE) out += "-TGHZ".charAt(x);
        }
        return out;
    }

    public static void main(String[] args) {
        expect("Signale 30 s", cues(30, 60000, 50), "TTTGHTTTZ");
        expect("Signale 5 s, ohne Hälfte", cues(5, 60000, 50), "TTTGTTTZ");
        expect("Signale ohne Ziel", cues(0, 60000, 50), "TTTG");
        expect("Signale bei stockender Anzeige", cues(30, 60000, 730), "TTTGHTTTZ");

        HoldClock c = new HoldClock(1000, 45);
        expect("Countdown", c.shown(1000, true) + " " + c.shown(5999, true) + " " + c.holding(5999), "5 1 false");
        expect("Start", c.shown(6000, true) + " " + c.seconds(6000) + " " + c.holding(6000), "45 0 true");
        expect("Tippen erst nach 1 s", c.canTap(6999) + " " + c.canTap(7000), "false true");
        expect("Ziel", c.seconds(50999) + " " + c.seconds(51000) + " " + c.shown(51000, true), "44 45 45");
        expect("über das Ziel hinaus", "" + c.shown(61000, true), "55");
        expect("5 Minuten genau", "" + new HoldClock(0, 0).seconds(305000), "300");

        if (failed > 0) System.exit(1);
    }
}
