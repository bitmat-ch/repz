package app.liegestuetze.data;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * CSV-Export aller Trainings (Liegestütze und Klimmzüge), eine Zeile pro Training.
 * Trennzeichen ";" und UTF-8 mit BOM, damit Excel (deutsch) die Datei direkt richtig öffnet.
 */
public final class CsvExport {
    public static String build(Context c, List<Session> sessions) {
        List<Session> list = new ArrayList<Session>(sessions);
        Collections.sort(list, new Comparator<Session>() {
            @Override public int compare(Session a, Session b) { return Long.compare(a.startedAt, b.startedAt); }
        });
        int maxSets = 1;
        for (Session s : list) maxSets = Math.max(maxSets, s.sets.length);
        PlanStore store = PlanStore.get(c);
        SimpleDateFormat date = new SimpleDateFormat("yyyy-MM-dd", Locale.GERMANY);
        SimpleDateFormat time = new SimpleDateFormat("HH:mm", Locale.GERMANY);

        StringBuilder sb = new StringBuilder("﻿");
        boolean en = app.liegestuetze.L.en();
        sb.append(en ? "Date;Time;Exercise;Type;Level;Total;Target total;Target reached;Duration (s);Active (s)"
                : "Datum;Uhrzeit;Übung;Art;Pegel;Gesamt;Ziel gesamt;Ziel erreicht;Dauer (s);Aktiv (s)");
        for (int i = 1; i <= maxSets; i++) sb.append(en ? ";Set " : ";Satz ").append(i);
        for (int i = 1; i <= maxSets; i++) sb.append(en ? ";Target set " : ";Ziel Satz ").append(i);
        sb.append(en ? ";Unit" : ";Einheit");
        sb.append("\r\n");
        for (Session s : list) {
            Date d = new Date(s.startedAt);
            boolean training = Session.TRAINING.equals(s.type);
            String plan = planName(store, s);
            int targetSum = 0;
            for (int t : s.targets) targetSum += t;
            sb.append(date.format(d)).append(';').append(time.format(d)).append(';')
                    .append(Exercise.name(s.exercise)).append(';')
                    .append(typeName(s)).append(';')
                    .append(esc(plan)).append(';')
                    .append(s.total()).append(';')
                    .append(training ? String.valueOf(targetSum) : "").append(';')
                    .append(training ? (s.allTargetsMet() ? (en ? "yes" : "ja") : (en ? "no" : "nein")) : "").append(';')
                    .append(s.durationMs() > 0 ? sec(s.durationMs()) : "").append(';')
                    .append(s.activeMs() > 0 ? sec(s.activeMs()) : "");
            for (int i = 0; i < maxSets; i++) sb.append(';').append(i < s.sets.length ? String.valueOf(s.sets[i]) : "");
            for (int i = 0; i < maxSets; i++) sb.append(';').append(i < s.targets.length ? String.valueOf(s.targets[i]) : "");
            sb.append(';').append(unit(s)).append("\r\n");
        }
        return sb.toString();
    }

    /** Einheit der Werte: Wiederholungen oder Sekunden. */
    private static String unit(Session s) {
        return Exercise.timed(s.exercise) ? "s" : app.liegestuetze.L.t("Wdh.", "reps");
    }

    static String typeName(Session s) {
        boolean en = app.liegestuetze.L.en();
        if (Session.TRAINING.equals(s.type)) return en ? "Workout" : "Training";
        if (Session.TEST.equals(s.type)) return en ? "Max test" : "Maximaltest";
        return en ? "Practice" : "Praxis";
    }

    /** Sekunden mit Dezimalkomma (deutsch) bzw. -punkt (englisch). */
    static String sec(long ms) {
        return String.format(app.liegestuetze.L.locale(), "%.2f", ms / 1000.0);
    }

    static String planName(PlanStore store, Session s) {
        if (s.planName != null) return s.planName;
        if (s.planId == null) return "";
        Plan p = store.find(s.exercise, s.planId);
        if (p == null && !s.planId.contains(":")) p = store.find(s.exercise, "P:" + s.planId); // Daten aus 0.1
        if (p == null && s.planId.startsWith("PRG:")) return app.liegestuetze.L.t("Trainingsplan (gelöscht)", "Training plan (deleted)");
        return p != null ? p.name : s.planId;
    }

    /**
     * Detail-Export: eine Zeile pro Wiederholung mit Zeitstempel und Dauer.
     * Sätze ohne Zeitstempel (manuelle Eingabe, ältere Daten) erscheinen als eine Zeile pro Satz.
     */
    public static String buildDetail(Context c, List<Session> sessions) {
        List<Session> list = new ArrayList<Session>(sessions);
        Collections.sort(list, new Comparator<Session>() {
            @Override public int compare(Session a, Session b) { return Long.compare(a.startedAt, b.startedAt); }
        });
        boolean en = app.liegestuetze.L.en();
        PlanStore store = PlanStore.get(c);
        SimpleDateFormat date = new SimpleDateFormat("yyyy-MM-dd", Locale.GERMANY);
        SimpleDateFormat time = new SimpleDateFormat("HH:mm:ss.SSS", Locale.GERMANY);
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append(en ? "Session ID;Date;Time;Exercise;Type;Level;Set;Set target;Set reps;Rep in set;Rep in session;"
                + "Rep duration (s);Since set start (s);Set duration (s);Rest before set (s);Session duration (s);Unit"
                : "Session-ID;Datum;Uhrzeit;Übung;Art;Pegel;Satz;Satzziel;Wdh. im Satz gesamt;Wdh. im Satz;Wdh. in Session;"
                + "Dauer Wdh. (s);Seit Satzbeginn (s);Satzdauer (s);Pause vor Satz (s);Sessiondauer (s);Einheit");
        sb.append("\r\n");
        for (Session s : list) {
            String plan = esc(planName(store, s));
            int repInSession = 0;
            for (int i = 0; i < s.sets.length; i++) {
                long start = i < s.setStart.length ? s.setStart[i] : 0;
                long end = i < s.setEnd.length ? s.setEnd[i] : 0;
                long prevEnd = i > 0 && i - 1 < s.setEnd.length ? s.setEnd[i - 1] : 0;
                String setDur = start > 0 && end > start ? sec(end - start) : "";
                String rest = start > 0 && prevEnd > 0 && start > prevEnd ? sec(start - prevEnd) : "";
                String target = i < s.targets.length ? String.valueOf(s.targets[i]) : "";
                long[] reps = i < s.repTimes.length ? s.repTimes[i] : new long[0];
                String common = s.id + ";";
                if (reps.length == 0) {
                    long t = start > 0 ? start : s.startedAt;
                    repInSession += s.sets[i];
                    sb.append(common).append(date.format(new Date(t))).append(';').append(time.format(new Date(t))).append(';')
                            .append(Exercise.name(s.exercise)).append(';').append(typeName(s)).append(';').append(plan).append(';')
                            .append(i + 1).append(';').append(target).append(';').append(s.sets[i]).append(";;;;;")
                            .append(setDur).append(';').append(rest).append(';')
                            .append(s.durationMs() > 0 ? sec(s.durationMs()) : "").append(';').append(unit(s)).append("\r\n");
                    continue;
                }
                long prev = start;
                for (int k = 0; k < reps.length; k++) {
                    long t = reps[k];
                    repInSession++;
                    sb.append(common).append(date.format(new Date(t))).append(';').append(time.format(new Date(t))).append(';')
                            .append(Exercise.name(s.exercise)).append(';').append(typeName(s)).append(';').append(plan).append(';')
                            .append(i + 1).append(';').append(target).append(';').append(s.sets[i]).append(';')
                            .append(k + 1).append(';').append(repInSession).append(';')
                            .append(prev > 0 && t > prev ? sec(t - prev) : "").append(';')
                            .append(start > 0 && t > start ? sec(t - start) : "").append(';')
                            .append(setDur).append(';').append(k == 0 ? rest : "").append(';')
                            .append(s.durationMs() > 0 ? sec(s.durationMs()) : "").append(';').append(unit(s)).append("\r\n");
                    prev = t;
                }
            }
        }
        return sb.toString();
    }

    private static String esc(String v) {
        if (v.indexOf(';') < 0 && v.indexOf('"') < 0 && v.indexOf('\n') < 0) return v;
        return '"' + v.replace("\"", "\"\"") + '"';
    }

    private CsvExport() {}
}
