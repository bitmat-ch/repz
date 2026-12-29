package app.liegestuetze;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Prüft die Sit-up-Erkennung mit simulierten Messwerten. */
public final class SitupDetectorTest {
    private static final double G = 9.81;
    private static int failed = 0;

    private SitupDetector d = new SitupDetector();
    private long t = 0;
    private int reps = 0, readies = 0, seed = 1;
    private double noise = 0.4, deg = 0;

    /** Zufall mit festem Startwert, damit der Test immer gleich läuft. */
    private double rnd() {
        seed = (seed * 1103 + 12345) % 65536;
        return seed / 32768.0 - 1;
    }

    /** Oberkörper in ms von der aktuellen Lage auf to Grad bewegen (0 = flach auf dem Rücken, 90 = aufrecht). */
    private void move(double to, int ms) {
        double from = deg;
        for (int e = 20; e <= ms; e += 20) {
            double p = (1 - Math.cos(Math.PI * e / ms)) / 2;
            deg = from + (to - from) * p;
            double w = Math.toRadians(to - from) * Math.PI / 2 * Math.sin(Math.PI * e / ms) / (ms / 1000.0);
            double r = Math.toRadians(deg);
            t += 20;
            // Schwerkraft, dazu Fliehkraft entlang des Oberkörpers (Radius 0,4 m) und Rauschen
            int x = d.add(rnd() * noise, G * Math.sin(r) - 0.4 * w * w + rnd() * noise, G * Math.cos(r) + rnd() * noise, t);
            if (x == SitupDetector.REP) reps++;
            if (x == SitupDetector.READY) readies++;
        }
        deg = to;
    }

    private void hold(int ms) { move(deg, ms); }

    private void situps(int n, double low, double high, int ms) {
        for (int i = 0; i < n; i++) { move(high, ms); move(low, ms); }
    }

    private void expect(String name, int wantReps, int wantReadies) {
        boolean ok = reps == wantReps && readies == wantReadies;
        if (!ok) failed++;
        System.out.println((ok ? "ok      " : "FEHLER  ") + name + ": " + reps + " (soll " + wantReps + "), bereit " + readies);
    }

    /** Set beenden wie beim Tippen auf den Knopf. */
    private void end() { if (d.takeBack()) reps--; }

    @Test public void allCases() {
        SitupDetectorTest a = new SitupDetectorTest();
        a.hold(2000); a.situps(20, 0, 85, 1000); a.hold(500);
        a.expect("20 normale", 20, 1);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(20, 0, 85, 600); a.hold(500);
        a.expect("20 schnelle", 20, 1);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(10, 0, 85, 3000); a.hold(500);
        a.expect("10 langsame", 10, 1);

        a = new SitupDetectorTest();
        a.deg = 20; a.hold(2000); a.situps(20, 20, 95, 1000); a.hold(500);
        a.expect("20 mit schräg liegendem Handy", 20, 1);

        a = new SitupDetectorTest();
        a.hold(2000);
        for (int i = 0; i < 5; i++) { a.move(85, 900); a.hold(1500); a.move(0, 900); a.hold(1500); }
        a.expect("5 mit Pausen oben und unten", 5, 1);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(20, 0, 35, 700);
        a.expect("halbe zählen nicht", 0, 1);

        a = new SitupDetectorTest();
        a.deg = 80; a.hold(3000); a.move(0, 2000); a.hold(2000);
        a.expect("Hinlegen zählt nicht", 0, 1);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(3, 0, 85, 1000); a.move(90, 1200); a.hold(3000);
        a.expect("Aufstehen zählt nicht", 3, 1);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(5, 0, 85, 1000); a.situps(5, 15, 95, 1000); a.situps(5, 28, 100, 1000);
        a.expect("Handy verrutscht", 15, 1);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(2, 0, 85, 1000); a.d.reset(); a.hold(2000); a.situps(2, 0, 85, 1000);
        a.expect("neues Set, neue Startlage", 4, 2);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(3, 0, 85, 1000); a.move(85, 1200); a.hold(6000); a.move(20, 800); a.hold(3000);
        a.expect("lange sitzen, dann Handy weglegen", 3, 2);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(3, 0, 85, 1000); a.move(85, 1200); a.hold(1000); a.move(0, 800); a.hold(2000); a.end();
        a.expect("Handy gleich weglegen und beenden", 3, 1);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(3, 0, 85, 1000); a.move(85, 1200); a.hold(1000); a.end();
        a.expect("im Sitzen beenden", 3, 1);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(3, 0, 85, 1000); a.hold(300); a.move(150, 900); a.hold(500); a.end();
        a.expect("im Liegen Handy anheben und beenden", 3, 1);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(3, 0, 85, 1000); a.d.keep(); a.end();
        a.expect("von Hand korrigiert, dann beenden", 3, 1);

        a = new SitupDetectorTest();
        a.hold(5000); a.move(80, 1000); a.hold(5000); a.move(0, 2000); a.hold(2000); a.situps(5, 0, 85, 1000);
        a.expect("Handy vom Boden aufheben und hinlegen", 5, 2);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(3, 0, 85, 1000); a.move(85, 1000); a.hold(6000); a.move(0, 1000); a.situps(4, 0, 85, 1000);
        a.expect("nach langer Pause oben ohne Halt weiter", 7, 2);

        a = new SitupDetectorTest();
        a.hold(2000); a.situps(5, 0, 85, 4000);
        a.expect("5 mit 4 s hoch, 4 s runter", 5, 1);

        a = new SitupDetectorTest();
        a.d.setSlowest(30000); a.hold(2000);
        for (int i = 0; i < 3; i++) { a.move(85, 10000); a.hold(10000); a.move(0, 10000); }
        a.expect("langsamstes geführtes Tempo", 3, 1);

        assertEquals("Fehlgeschlagene Fälle, siehe Ausgabe", 0, failed);
    }
}
