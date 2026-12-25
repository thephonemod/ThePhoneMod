package dev.thephonemod.ui;

import dev.thephonemod.call.Ringtones;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.tools.Alarms;
import dev.thephonemod.tools.Calc;
import dev.thephonemod.tools.Notes;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

abstract class ToolScreens extends GameScreens {
    static final int CALC_COLOR = 0xFF3A3A3C;
    static final int NOTES_COLOR = 0xFFFFCC00;
    static final int CLOCK_COLOR = 0xFF1C1C1E;
    private static final int ORANGE = 0xFFFF9F0A;
    final Calc calc = new Calc();
    private static final String[][] CALC_KEYS = new String[][]{
        {"C", "~", "%", "/"}, {"7", "8", "9", "*"}, {"4", "5", "6", "-"}, {"1", "2", "3", "+"}, {"<", "0", ".", "="}
    };
    final PhoneUiBase.Field noteField = new PhoneUiBase.Field(4000);
    private Notes.Note editing;
    private long noteSavedAt;
    private boolean confirmDeleteNote;
    private int clockTab;
    private Alarms.Alarm editingAlarm;
    final PhoneUiBase.Field alarmLabelField = new PhoneUiBase.Field(30);
    private boolean confirmDeleteAlarm;

    void drawCalc(Gfx g) {
        int top = this.header(g, "Calculator", true);
        int pad = 5;
        int gap = 4;
        int bw = (this.sw - pad * 2 - gap * 3) / 4;
        int bh = Math.min(bw, (this.sh - (top - this.sy) - 70) / 5 - gap);
        int keysTop = this.sy + this.sh - 12 - 5 * (bh + gap);
        String hist = this.calc.history();
        if (!hist.isEmpty()) {
            hist = this.ellipsize(hist, (int)((this.sw - 12) / 0.75F));
            g.textScaled(hist, this.sx + this.sw - 6 - this.font().width(hist) * 0.75F, keysTop - 34, 0.75F, 0xFF9A9AA4);
        }

        String d = this.calc.display().replace("-", "−");
        float s = Math.min(2.5F, (float)(this.sw - 12) / Math.max(1, this.font().width(d)));
        g.textScaled(d, this.sx + this.sw - 6 - this.font().width(d) * s, keysTop - 8 - 8.0F * s, s, -1);
        this.hit(this.sx, keysTop - 40, this.sx + this.sw, keysTop - 2, () -> this.calc.press('<'));

        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 4; c++) {
                String k = CALC_KEYS[r][c];
                char ch = k.charAt(0);
                int x = this.sx + pad + c * (bw + gap);
                int y = keysTop + r * (bh + gap);
                boolean op = "+-*/=".indexOf(ch) >= 0;
                boolean fn = r == 0 && c < 3;
                boolean lit = op && ch != '=' && this.calc.pending() == ch;
                int bg = op ? (lit ? -1 : 0xFFFF9F0A) : (fn ? 0xFFA5A5A5 : 0xFF333338);
                int fg = lit ? 0xFFFF9F0A : (fn ? 0xFF111111 : -1);

                String label = switch (ch) {
                    case '<' -> "⌫";
                    case 'C' -> this.calc.clearsAll() ? "AC" : "C";
                    case '~' -> "+/−";
                    default -> Calc.symbolOf(ch);
                };
                roundRect(g, x, y, bw, bh, Math.min(bw, bh) / 2, bg);
                if (ch == '<') {
                    Icons.centered(g, Icons.BACK, x + bw / 2.0F, y + bh / 2.0F, Math.round(bh * 0.4F), fg);
                } else {
                    this.centeredScaled(
                        g, label, x + bw / 2, y + bh / 2 - Math.round(4.0F * (label.length() > 1 ? 1.0F : 1.4F)), label.length() > 1 ? 1.0F : 1.4F, fg
                    );
                }

                this.hit(x, y, x + bw, y + bh, () -> this.calc.press(ch));
            }
        }
    }

    boolean calcChar(char c) {
        if (this.app == PhoneUiBase.App.CALC && this.focused == null) {
            char k = switch (c) {
                case ',' -> '.';
                case 'C', 'c' -> 'C';
                case 'X', 'x' -> '*';
                default -> c;
            };
            if ("0123456789.+-*/=%C".indexOf(k) < 0) {
                return false;
            }

            this.calc.press(k);
            return true;
        } else {
            return false;
        }
    }

    void drawNotes(Gfx g) {
        int top = this.header(g, "Notes", true);
        this.iconButton(g, Icons.PLUS, this.sx + this.sw - 9, this.sy + 22, 9, 0xFFFFCC00, () -> this.openNote(Notes.create()));
        List<Notes.Note> all = Notes.all();
        int bottom = this.sy + this.sh - 10;
        if (!all.isEmpty()) {
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top + 4 - this.scroll;

            for (Notes.Note n : all) {
                int h = 28;
                if (y + h > top - 30 && y < bottom + 30) {
                    roundRect(g, this.sx + 4, y, this.sw - 8, h, 6, 0xFF1C1C22);
                    this.fitText(g, "§l" + n.title(), this.sx + 9, y + 5, this.sw - 18, -1);
                    String when = noteDate(n.updated);
                    String prev = n.preview();
                    g.textScaled(
                        this.ellipsize(when + (prev.isEmpty() ? "" : "  " + prev), (int)((this.sw - 18) / 0.65F)), this.sx + 9, y + 17, 0.65F, 0xFF9A9AA4
                    );
                    Notes.Note target = n;
                    this.hit(this.sx + 4, y, this.sx + this.sw - 4, y + h, () -> this.openNote(target));
                }

                y += h + 4;
            }

            g.endScissor();
            int content = y + this.scroll - top;
            this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
            this.clipHits(firstHit, top, bottom);
        } else {
            this.centered(g, "No notes yet", this.sx + this.sw / 2, top + 40, 0xFF9A9AA4);
            int y = top + 54;

            for (String l : this.wrap("Tap + to write one. Notes stay on this computer.", (int)((this.sw - 20) / 0.7F))) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, y, 0.7F, 0xFF5E5E68);
                y += 8;
            }
        }
    }

    private static String noteDate(long time) {
        LocalDate d = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate();
        if (d.equals(LocalDate.now())) {
            return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("H:mm"));
        } else {
            return d.equals(LocalDate.now().minusDays(1L))
                ? "Yesterday"
                : d.format(DateTimeFormatter.ofPattern(d.getYear() == LocalDate.now().getYear() ? "MMM d" : "MMM d, yyyy", Locale.ENGLISH));
        }
    }

    void openNote(Notes.Note n) {
        this.editing = n;
        this.noteField.set(n.text);
        this.confirmDeleteNote = false;
        this.go(PhoneUiBase.App.NOTE_EDIT);
        this.focused = this.noteField;
    }

    void drawNoteEdit(Gfx g) {
        if (this.editing == null) {
            this.goBack();
        } else {
            int top = this.header(g, "", true);
            this.button(
                g,
                this.sx + this.sw - 44,
                this.sy + 16,
                40,
                12,
                this.confirmDeleteNote ? "Sure?" : "Delete",
                this.confirmDeleteNote ? 0xFFFF3B30 : 0xFF2C2C33,
                -1,
                () -> {
                    if (!this.confirmDeleteNote) {
                        this.confirmDeleteNote = true;
                    } else {
                        Notes.delete(this.editing);
                        this.editing = null;
                        this.focused = null;
                        this.goBack();
                        this.toast("Note deleted");
                    }
                }
            );
            if (this.editing != null) {
                int x = this.sx + 5;
                int w = this.sw - 10;
                int by = top + 4;
                int bh = this.sh - (by - this.sy) - 12;
                this.hit(x, by, x + w, by + bh, () -> this.focused = this.noteField);
                float s = 0.8F;
                int lineH = 9;
                int maxLines = (bh - 4) / lineH;
                if (this.noteField.text.isEmpty() && this.focused != this.noteField) {
                    g.textScaled("Start typing...", x + 2, by + 2, s, 0xFF5E5E68);
                } else {
                    boolean blink = this.focused == this.noteField && System.currentTimeMillis() / 500L % 2L == 0L;
                    List<String> lines = new ArrayList<>();

                    for (String para : (this.noteField.get() + (blink ? "_" : " ")).split("\n", -1)) {
                        if (para.isEmpty()) {
                            lines.add("");
                        } else {
                            lines.addAll(this.wrap(para, (int)((w - 4) / s)));
                        }
                    }

                    int first = Math.max(0, lines.size() - maxLines);

                    for (int i = first; i < lines.size(); i++) {
                        String l = lines.get(i);
                        boolean title = i == 0;
                        g.textScaled(title ? "§l" + l : l, x + 2, by + 2 + (i - first) * lineH, s, title ? -1 : 0xFFE0E0E6);
                    }
                }

                String count = this.noteField.text.length() + "/" + this.noteField.max;
                g.textScaled(count, this.sx + this.sw - 6 - this.font().width(count) * 0.55F, this.sy + this.sh - 10, 0.55F, 0xFF5E5E68);
                if (!this.noteField.get().equals(this.editing.text) && System.currentTimeMillis() - this.noteSavedAt > 1000L) {
                    this.saveNote();
                }
            }
        }
    }

    private void saveNote() {
        if (this.editing != null) {
            this.noteSavedAt = System.currentTimeMillis();
            if (!this.noteField.get().isBlank() || !this.editing.text.isEmpty()) {
                if (this.editing.text.isEmpty()) {
                    dev.thephonemod.games.Rewards.count("notes");
                }

                Notes.save(this.editing, this.noteField.get());
            }
        }
    }

    void drawClock(Gfx g) {
        int top = this.header(g, "Clock", true);
        String[] tabs = new String[]{"Alarms", "Stopwatch"};
        int tw = (this.sw - 12) / 2;
        roundRect(g, this.sx + 5, top + 4, this.sw - 10, 14, 6, 0xFF202027);

        for (int i = 0; i < 2; i++) {
            int x = this.sx + 6 + i * tw;
            if (this.clockTab == i) {
                roundRect(g, x, top + 5, tw, 12, 5, 0xFF3A3A44);
            }

            this.centeredScaled(g, tabs[i], x + tw / 2, top + 8, 0.8F, this.clockTab == i ? -1 : 0xFF9A9AA4);
            int t = i;
            this.hit(x, top + 4, x + tw, top + 18, () -> {
                this.clockTab = t;
                this.scroll = 0;
            });
        }

        top += 22;
        if (this.clockTab == 0) {
            this.drawAlarms(g, top);
        } else {
            this.drawStopwatch(g, top);
        }
    }

    private void drawAlarms(Gfx g, int top) {
        this.iconButton(g, Icons.PLUS, this.sx + this.sw - 9, this.sy + 22, 9, 0xFFFF9F0A, () -> {
            LocalTime t = LocalTime.now().plusHours(1L);
            this.openAlarm(Alarms.create(t.getHour(), 0));
            dev.thephonemod.games.Rewards.count("alarms");
        });
        String next = Alarms.nextText();
        Alarms.Alarm sn = Alarms.snoozed();
        if (sn != null) {
            next = "Snoozed until " + Instant.ofEpochMilli(Alarms.snoozeUntil()).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("H:mm"));
        }

        if (next != null) {
            this.centeredScaled(g, next, this.sx + this.sw / 2, top, 0.7F, 0xFFFF9F0A);
        }

        top += 10;
        List<Alarms.Alarm> all = Alarms.all();
        int bottom = this.sy + this.sh - 10;
        if (!all.isEmpty()) {
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top + 2 - this.scroll;

            for (Alarms.Alarm a : all) {
                int h = 32;
                if (y + h > top - 40 && y < bottom + 40) {
                    roundRect(g, this.sx + 4, y, this.sw - 8, h, 6, 0xFF1C1C22);
                    int col = a.on ? -1 : 0xFF5E5E68;
                    g.textScaled(a.time(), this.sx + 9, y + 4, 2.0F, col);
                    String sub = (a.label.isEmpty() ? "Alarm" : a.label) + " · " + a.repeatText();
                    g.textScaled(this.ellipsize(sub, (int)((this.sw - 50) / 0.65F)), this.sx + 9, y + 22, 0.65F, a.on ? 0xFF9A9AA4 : 0xFF5E5E68);
                    Alarms.Alarm target = a;
                    this.hit(this.sx + 4, y, this.sx + this.sw - 34, y + h, () -> this.openAlarm(target));
                    int swx = this.sx + this.sw - 30;
                    int swy = y + 10;
                    roundRect(g, swx, swy, 22, 12, 6, a.on ? 0xFF34C759 : 0xFF3A3A44);
                    circle(g, a.on ? swx + 16 : swx + 6, swy + 6, 5, -1);
                    this.hit(swx - 4, y, this.sx + this.sw - 4, y + h, () -> {
                        target.on = !target.on;
                        Alarms.save();
                    });
                }

                y += h + 4;
            }

            g.endScissor();
            int content = y + this.scroll - top;
            this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
            this.clipHits(firstHit, top, bottom);
        } else {
            this.centered(g, "No alarms", this.sx + this.sw / 2, top + 30, 0xFF9A9AA4);
            int y = top + 44;

            for (String l : this.wrap("Tap + to add one. Alarms go off while the game is running, even on Do not disturb.", (int)((this.sw - 20) / 0.7F))) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, y, 0.7F, 0xFF5E5E68);
                y += 8;
            }
        }
    }

    private void drawStopwatch(Gfx g, int top) {
        long ms = Alarms.stopwatchMs();
        String t = Alarms.stopwatchText(ms);
        float s = Math.min(2.2F, (float)(this.sw - 12) / this.font().width(t));
        this.centeredScaled(g, t, this.sx + this.sw / 2, top + 14, s, -1);
        int by = top + 54;
        int r = 15;
        boolean running = Alarms.stopwatchRunning();
        boolean any = ms > 0L;
        this.roundButtonText(g, this.sx + 30, by, r, running ? "Lap" : "Reset", 0xFF333338, !running && !any ? 0xFF5E5E68 : -1, Alarms::stopwatchLapOrReset);
        this.roundButtonText(
            g,
            this.sx + this.sw - 30,
            by,
            r,
            running ? "Stop" : "Start",
            running ? 0xFF4A1A17 : 0xFF153A1E,
            running ? 0xFFFF6B60 : 0xFF4CD964,
            Alarms::stopwatchToggle
        );
        int y = by + r + 10;
        g.fill(this.sx + 6, y - 3, this.sx + this.sw - 6, y - 2, 0xFF2A2A32);
        List<Long> laps = Alarms.laps;
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, y - 2, this.sx + this.sw, bottom);
        long prev = 0L;
        long[] splits = new long[laps.size()];

        for (int i = laps.size() - 1; i >= 0; i--) {
            splits[i] = laps.get(i) - prev;
            prev = laps.get(i);
        }

        if (running) {
            String cur = Alarms.stopwatchText(ms - (laps.isEmpty() ? 0L : laps.get(0)));
            g.textScaled("Lap " + (laps.size() + 1), this.sx + 8, y, 0.75F, -1);
            g.textScaled(cur, this.sx + this.sw - 8 - this.font().width(cur) * 0.75F, y, 0.75F, -1);
            y += 10;
        }

        long best = Long.MAX_VALUE;
        long worst = -1L;
        if (laps.size() > 1) {
            for (long sp : splits) {
                best = Math.min(best, sp);
                worst = Math.max(worst, sp);
            }
        }

        for (int i = 0; i < laps.size() && y < bottom; i++) {
            int col = splits[i] == best ? 0xFF34C759 : (splits[i] == worst ? 0xFFFF3B30 : -1);
            String lt = Alarms.stopwatchText(splits[i]);
            g.textScaled("Lap " + (laps.size() - i), this.sx + 8, y, 0.75F, col);
            g.textScaled(lt, this.sx + this.sw - 8 - this.font().width(lt) * 0.75F, y, 0.75F, col);
            y += 10;
        }

        g.endScissor();
    }

    private void roundButtonText(Gfx g, int cx, int cy, int r, String label, int bg, int fg, Runnable action) {
        circle(g, cx, cy, r, bg);
        this.centeredScaled(g, label, cx, cy - 3, 0.8F, fg);
        this.hit(cx - r, cy - r, cx + r, cy + r, action);
    }

    void openAlarm(Alarms.Alarm a) {
        this.editingAlarm = a;
        this.alarmLabelField.set(a.label);
        this.confirmDeleteAlarm = false;
        this.go(PhoneUiBase.App.ALARM_EDIT);
    }

    void drawAlarmEdit(Gfx g) {
        Alarms.Alarm a = this.editingAlarm;
        if (a == null) {
            this.goBack();
        } else {
            int top = this.header(g, "Alarm", true);
            int cy = top + 32;
            int hx = this.sx + this.sw / 2 - 22;
            int mx = this.sx + this.sw / 2 + 22;
            this.centeredScaled(g, String.valueOf(a.hour), hx, cy - 8, 2.5F, -1);
            this.centeredScaled(g, ":", this.sx + this.sw / 2, cy - 8, 2.5F, -1);
            this.centeredScaled(g, String.format("%02d", a.minute), mx, cy - 8, 2.5F, -1);
            this.arrowButton(g, Icons.BACK, hx, cy - 18, 12, 1, () -> bump(a, 60));
            this.arrowButton(g, Icons.BACK, hx, cy + 22, 12, 3, () -> bump(a, -60));
            this.arrowButton(g, Icons.BACK, mx, cy - 18, 12, 1, () -> bump(a, 1));
            this.arrowButton(g, Icons.BACK, mx, cy + 22, 12, 3, () -> bump(a, -1));
            this.smallChip(g, mx + 12, cy - 23, "+10", () -> bump(a, 10));
            this.smallChip(g, mx + 12, cy + 17, "-10", () -> bump(a, -10));
            int y = cy + 34;
            g.textScaled("REPEAT", this.sx + 7, y, 0.6F, 0xFF9A9AA4);
            g.textScaled(a.repeatText(), this.sx + this.sw - 7 - this.font().width(a.repeatText()) * 0.6F, y, 0.6F, 0xFF9A9AA4);
            y += 7;
            int cell = (this.sw - 12) / 7;

            for (int i = 0; i < 7; i++) {
                int cx = this.sx + 6 + i * cell + cell / 2;
                boolean onDay = (a.days & 1 << i) != 0;
                circle(g, cx, y + 8, Math.min(8, cell / 2 - 1), onDay ? 0xFFFF9F0A : 0xFF2C2C33);
                this.centeredScaled(g, Alarms.DAY_LETTERS[i], cx, y + 5, 0.8F, onDay ? 0xFF111111 : -1);
                int bit = 1 << i;
                this.hit(cx - cell / 2, y, cx + cell / 2, y + 16, () -> {
                    a.days ^= bit;
                    Alarms.save();
                });
            }

            y += 20;
            String[] picks = new String[]{"Once", "Mon-Fri", "Daily"};
            int[] masks = new int[]{0, 31, 127};
            int pw = (this.sw - 16) / 3;

            for (int i = 0; i < 3; i++) {
                int m = masks[i];
                this.button(g, this.sx + 5 + i * (pw + 3), y, pw, 11, picks[i], a.days == m ? 0xFF3A3A44 : 0xFF202027, a.days == m ? -1 : 0xFF9A9AA4, () -> {
                    a.days = m;
                    Alarms.save();
                });
            }

            y += 16;
            g.textScaled("LABEL", this.sx + 7, y, 0.6F, 0xFF9A9AA4);
            this.field(g, this.alarmLabelField, this.sx + 5, y + 6, this.sw - 10, 14, "Alarm");
            if (!this.alarmLabelField.get().equals(a.label)) {
                a.label = this.alarmLabelField.get().strip();
                Alarms.save();
            }

            y += 25;
            y = this.toggle(g, y, "Sound", Ringtones.nameOf(a.sound), () -> {
                List<Ringtones.Choice> cs = Ringtones.choices();
                int at = 0;

                for (int ix = 0; ix < cs.size(); ix++) {
                    if (cs.get(ix).id().equals(a.sound)) {
                        at = ix;
                    }
                }

                a.sound = cs.get((at + 1) % cs.size()).id();
                Alarms.save();
                Ringtones.preview(a.sound);
            });
            y = this.toggle(g, y, "On", a.on ? "Yes" : "No", () -> {
                a.on = !a.on;
                Alarms.save();
            });
            this.button(
                g,
                this.sx + 5,
                this.sy + this.sh - 26,
                this.sw - 10,
                14,
                this.confirmDeleteAlarm ? "Tap again to delete" : "Delete alarm",
                this.confirmDeleteAlarm ? 0xFFFF3B30 : 0xFF2C2C33,
                this.confirmDeleteAlarm ? -1 : 0xFFFF3B30,
                () -> {
                    if (!this.confirmDeleteAlarm) {
                        this.confirmDeleteAlarm = true;
                    } else {
                        Alarms.delete(a);
                        this.editingAlarm = null;
                        this.goBack();
                    }
                }
            );
        }
    }

    private void smallChip(Gfx g, int x, int y, String label, Runnable r) {
        int w = Math.round(this.font().width(label) * 0.6F) + 6;
        roundRect(g, x, y, w, 10, 4, 0xFF2C2C33);
        g.textScaled(label, x + 3, y + 3, 0.6F, 0xFF9A9AA4);
        this.hit(x - 1, y - 1, x + w + 1, y + 11, r);
    }

    private static void bump(Alarms.Alarm a, int minutes) {
        int t = Math.floorMod(a.hour * 60 + a.minute + minutes, 1440);
        a.hour = t / 60;
        a.minute = t % 60;
        a.on = true;
        Alarms.save();
    }

    void drawAlarmRing(Gfx g) {
        Alarms.Alarm a = Alarms.ringing();

        for (int i = 0; i < 16; i++) {
            int y1 = this.sy + this.sh * i / 16;
            int y2 = this.sy + this.sh * (i + 1) / 16;
            g.fill(this.sx + (i != 0 && i != 15 ? 0 : 3), y1, this.sx + this.sw - (i != 0 && i != 15 ? 0 : 3), y2, lerpColor(0xFF3A1C00, 0xFF120A20, i / 15.0F));
        }

        if (a == null) {
            this.centered(g, "Alarm stopped", this.sx + this.sw / 2, this.sy + this.sh / 2 - 4, 0xFF9A9AA4);
            this.button(g, this.sx + 20, this.sy + this.sh / 2 + 12, this.sw - 40, 14, "OK", 0xFF2C2C33, -1, this::goBack);
        } else {
            boolean pulse = System.currentTimeMillis() / 500L % 2L == 0L;
            circle(g, this.sx + this.sw / 2, this.sy + 52, pulse ? 20 : 18, 872390410);
            Icons.centered(g, Icons.CLOCK, this.sx + this.sw / 2, this.sy + 52, 18.0F, 0xFFFF9F0A);
            this.centeredScaled(g, a.time(), this.sx + this.sw / 2, this.sy + 82, 3.0F, -1);
            this.centered(g, this.ellipsize(a.label.isEmpty() ? "Alarm" : a.label, this.sw - 12), this.sx + this.sw / 2, this.sy + 112, -570425345);
            this.button(g, this.sx + 14, this.sy + this.sh - 74, this.sw - 28, 18, "Snooze 5 min", 0xFFFF9F0A, 0xFF111111, () -> {
                Alarms.snooze();
                this.toast("Snoozed for 5 minutes");
                this.goBack();
            });
            this.button(g, this.sx + 14, this.sy + this.sh - 48, this.sw - 28, 18, "Stop", 0xFF2C2C33, -1, () -> {
                Alarms.stop();
                this.goBack();
            });
        }
    }

    public void onAlarm() {
        if (Compat.phoneOpen() && this.app != PhoneUiBase.App.ALARM_RING && this.app != PhoneUiBase.App.CALL) {
            this.go(PhoneUiBase.App.ALARM_RING);
        }
    }

    @Override
    void onLeave(PhoneUiBase.App from) {
        super.onLeave(from);
        if (from == PhoneUiBase.App.NOTE_EDIT) {
            this.saveNote();
            this.editing = null;
        }

        if (from == PhoneUiBase.App.ALARM_EDIT) {
            Ringtones.stop();
            this.editingAlarm = null;
        }
    }

    boolean toolKey(int key) {
        if (this.focused != null) {
            return false;
        }

        if (this.app == PhoneUiBase.App.CALC) {
            switch (key) {
                case 40:
                case 88:
                    this.calc.press('=');
                    break;
                case 42:
                    this.calc.press('<');
                    break;
                case 76:
                    this.calc.press('C');
                    break;
                default:
                    return false;
            }

            return true;
        } else if (this.app == PhoneUiBase.App.CLOCK && this.clockTab == 1 && key == 44) {
            Alarms.stopwatchToggle();
            return true;
        } else if (this.app == PhoneUiBase.App.ALARM_RING && Alarms.ringing() != null && key == 40) {
            Alarms.stop();
            this.goBack();
            return true;
        } else {
            return false;
        }
    }

    public void debugOpenNote(Notes.Note n) {
        this.openNote(n);
    }

    public void debugOpenAlarm(Alarms.Alarm a) {
        this.openAlarm(a);
    }

    public Calc debugCalc() {
        return this.calc;
    }

    public void debugClockTab(int tab) {
        this.clockTab = tab;
    }
}
