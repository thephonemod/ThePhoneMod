package dev.thephonemod.ui;

import dev.thephonemod.net.Admin;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

abstract class AdminScreens extends PartyScreens {
    static final int ADMIN_COLOR = 0xFFE8A33D;
    final PhoneUiBase.Field adminField = new PhoneUiBase.Field(300);
    private String adminPending;
    private long adminPendingAt;
    private int adminSeen;
    private boolean reportsShowAll;
    private int reportsSeen = -1;

    @Override
    int adminRow(Gfx g, int y) {
        if (!Admin.admin) {
            return y;
        }

        roundRect(g, this.sx + 5, y, this.sw - 10, 16, 5, 0xFF2A2418);
        Icons.centered(g, Icons.SHIELD, this.sx + 13, y + 8, 9.0F, 0xFFE8A33D);
        this.fitText(g, Admin.panel(), this.sx + 21, y + 4, this.sw - 34, -1);
        g.textScaled("›", this.sx + this.sw - 12, y + 4, 1.0F, 0xFF9A9AA4);
        this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 16, () -> {
            this.go(PhoneUiBase.App.ADMIN);
            this.scroll = 0;
        });
        return y + 20;
    }

    static boolean adminChanges(String cmd) {
        String c = cmd.strip().toLowerCase(Locale.ROOT);
        return c.startsWith("announce ")
            || c.startsWith("say ")
            || c.startsWith("block ")
            || c.startsWith("unblock ")
            || c.startsWith("blog delete")
            || c.startsWith("mine delete")
            || c.startsWith("mod add")
            || c.startsWith("mod remove");
    }

    void runAdmin() {
        String c = this.adminField.get().strip();
        if (!c.isEmpty()) {
            long now = System.currentTimeMillis();
            if (!adminChanges(c) || c.equals(this.adminPending) && now - this.adminPendingAt < 8000L) {
                this.adminPending = null;
                Admin.run(c);
                this.adminField.set("");
                this.scroll = 0;
            } else {
                this.adminPending = c;
                this.adminPendingAt = now;
                this.toast("Tap Run again to do it: " + this.ellipsize(c, 140));
            }
        }
    }

    @Override
    boolean submitExtra(PhoneUiBase.Field f) {
        if (f == this.adminField) {
            this.runAdmin();
            return true;
        } else {
            return super.submitExtra(f);
        }
    }

    void drawAdmin(Gfx g) {
        int top = this.header(g, Admin.panel(), true);
        if (!Admin.admin) {
            this.centeredScaled(g, "You're not an admin or moderator on this relay", this.sx + this.sw / 2, top + 30, 0.75F, 0xFF9A9AA4);
        } else {
            int y = top + 4;
            this.smallButton(g, this.sx + 5, y, this.sw - 10, 14, "Reports", 0xFF3A2E1A, 0xFFE8A33D, this::openReports);
            y += 17;
            String[][] quick = new String[][]{
                {"Online", "list"}, {"Live", "live"}, {"Stats", "stats"}, {"Blog", "blog"}, {"Mine", "mine"}, {"Bans", "blocks"}, {"Help", "help"}
            };
            if (!Admin.moderator) {
                quick = Arrays.copyOf(quick, quick.length + 1);
                quick[quick.length - 1] = new String[]{"Mods", "mods"};
            }

            int cols = 4;
            int bw = (this.sw - 10 - (cols - 1) * 2) / cols;

            for (int i = 0; i < quick.length; i++) {
                int bx = this.sx + 5 + i % cols * (bw + 2);
                int by = y + i / cols * 15;
                String cmd = quick[i][1];
                this.smallButton(g, bx, by, bw, 13, quick[i][0], cmd.isEmpty() ? 0xFF3A2E1A : 0xFF2C2C33, cmd.isEmpty() ? 0xFFE8A33D : -1, () -> {
                    if (cmd.isEmpty()) {
                        this.openReports();
                    } else {
                        Admin.run(cmd);
                        this.scroll = 0;
                    }
                });
            }

            y += (quick.length + cols - 1) / cols * 15 + 2;
            String[][] fill = Admin.moderator
                ? new String[][]{{"Ban", "block name "}, {"Unban", "unblock name "}, {"Remove post", "blog delete "}, {"Remove video", "mine delete "}}
                : new String[][]{
                    {"Announce", "announce "},
                    {"Ban", "block name "},
                    {"Unban", "unblock name "},
                    {"Remove post", "blog delete "},
                    {"Remove video", "mine delete "},
                    {"Add mod", "mod add "},
                    {"Remove mod", "mod remove "}
                };
            int[] rowOf = new int[fill.length];
            int[] colOf = new int[fill.length];
            int[] perRow = new int[4];
            int i = 0;
            int r = 0;
            int c = 0;

            while (i < fill.length) {
                int cap = fill.length != 4 && r <= 0 ? 3 : 2;
                if (c == cap) {
                    r++;
                    c = 0;
                }

                rowOf[i] = r;
                colOf[i] = c++;
                perRow[r]++;
                i++;
            }

            i = rowOf[fill.length - 1] + 1;

            for (int ix = 0; ix < fill.length; ix++) {
                String pre = fill[ix][1];
                int per = perRow[rowOf[ix]];
                int col = colOf[ix];
                int row = rowOf[ix];
                int fw = (this.sw - 10 - (per - 1) * 2) / per;
                this.smallButton(g, this.sx + 5 + col * (fw + 2), y + row * 14, fw, 12, fill[ix][0], 0xFF3A2E1A, 0xFFE8A33D, () -> {
                    this.adminField.set(pre);
                    this.focused = this.adminField;
                });
            }

            y += i * 14 + 2;
            boolean pending = this.adminPending != null
                && this.adminPending.equals(this.adminField.get().strip())
                && System.currentTimeMillis() - this.adminPendingAt < 8000L;
            this.field(g, this.adminField, this.sx + 5, y, this.sw - 36, 14, "Command (type help)");
            this.button(g, this.sx + this.sw - 29, y, 24, 14, pending ? "Sure?" : "Run", pending ? 0xFFD9534F : 0xFFE8A33D, -1, this::runAdmin);
            y += 18;
            c = this.sy + this.sh - 18;
            g.fill(this.sx + 4, y, this.sx + this.sw - 4, c, 0xFF101014);
            if (Admin.version != this.adminSeen) {
                this.adminSeen = Admin.version;
                this.scroll = 0;
            }

            List<String[]> rows = new ArrayList<>();
            int textW = (int)((this.sw - 14) / 0.6F);
            List<String[]> all = new ArrayList<>(Admin.log);
            List<List<String[]>> blocks = new ArrayList<>();

            for (String[] e : all) {
                if (e[0].equals("cmd") || blocks.isEmpty()) {
                    blocks.add(new ArrayList<>());
                }

                blocks.get(blocks.size() - 1).add(e);
            }

            for (int b = blocks.size() - 1; b >= 0; b--) {
                for (String[] e : blocks.get(b)) {
                    for (String l : this.wrap(e[0].equals("cmd") ? "> " + e[1] : e[1], textW)) {
                        rows.add(new String[]{e[0], l});
                    }
                }
            }

            if (rows.isEmpty()) {
                rows.add(new String[]{"out", "Tap a button or type a command. Everything you run here is checked and logged by the relay."});
            }

            g.scissor(this.sx + 4, y + 1, this.sx + this.sw - 4, c - 1);
            int ly = y + 3 - this.scroll;

            for (String[] rx : rows) {
                if (ly > y - 8 && ly < c) {
                    g.textScaled(rx[1], this.sx + 7, ly, 0.6F, rx[0].equals("cmd") ? 0xFFE8A33D : 0xFFD8D8E0);
                }

                ly += 7;
            }

            g.endScissor();
            int content = rows.size() * 7 + 6;
            this.scroll = Math.max(0, Math.min(this.scroll, content - (c - y)));
            this.centeredScaled(g, this.ellipsize("All actions are logged", (int)((this.sw - 12) / 0.55F)), this.sx + this.sw / 2, c + 3, 0.55F, 0xFF5E5E68);
        }
    }

    void openReports() {
        this.go(PhoneUiBase.App.ADMIN_REPORTS);
        this.scroll = 0;
        this.refreshReports();
    }

    private void refreshReports() {
        Admin.run("reports 60");
    }

    private void reportAction(String cmd, String done) {
        Admin.run(cmd);
        this.toast(done);
        this.refreshReports();
    }

    void drawAdminReports(Gfx g) {
        int top = this.header(g, "Reports", true);
        if (!Admin.admin) {
            this.centeredScaled(g, "You're not an admin or moderator on this relay", this.sx + this.sw / 2, top + 30, 0.75F, 0xFF9A9AA4);
        } else {
            if (Admin.reportsVersion != this.reportsSeen) {
                this.reportsSeen = Admin.reportsVersion;
            }

            int open = 0;

            for (Admin.Report r : Admin.reports) {
                if (!r.handled()) {
                    open++;
                }
            }

            int y = top + 2;
            int half = (this.sw - 10 - 30) / 2;
            this.smallButton(
                g, this.sx + 5, y, half, 13, "Open (" + open + ")", this.reportsShowAll ? 0xFF2C2C33 : 0xFFE8A33D, this.reportsShowAll ? -1 : 0xFF1A1206, () -> {
                    this.reportsShowAll = false;
                    this.scroll = 0;
                }
            );
            this.smallButton(
                g,
                this.sx + 7 + half,
                y,
                half,
                13,
                "All (" + Admin.reports.size() + ")",
                this.reportsShowAll ? 0xFFE8A33D : 0xFF2C2C33,
                this.reportsShowAll ? 0xFF1A1206 : -1,
                () -> {
                    this.reportsShowAll = true;
                    this.scroll = 0;
                }
            );
            this.smallButton(g, this.sx + this.sw - 31, y, 26, 13, "Refresh", 0xFF2C2C33, -1, this::refreshReports);
            y += 17;
            int bottom = this.sy + this.sh - 6;
            List<Admin.Report> shown = new ArrayList<>();

            for (Admin.Report r : Admin.reports) {
                if (this.reportsShowAll || !r.handled()) {
                    shown.add(r);
                }
            }

            if (!Admin.reportsLoaded) {
                this.centeredScaled(g, "Loading reports...", this.sx + this.sw / 2, y + 20, 0.7F, 0xFF9A9AA4);
            } else if (shown.isEmpty()) {
                this.centeredScaled(g, this.reportsShowAll ? "No reports yet" : "No open reports. Nice!", this.sx + this.sw / 2, y + 20, 0.75F, 0xFF9A9AA4);
            } else {
                g.scissor(this.sx + 4, y, this.sx + this.sw - 4, bottom);
                int cy = y - this.scroll;
                int textW = (int)((this.sw - 20) / 0.6F);

                for (Admin.Report r : shown) {
                    List<String> body = new ArrayList<>();

                    for (String l : this.wrap("“" + r.content() + "”", textW)) {
                        if (body.size() == 3) {
                            body.set(2, this.ellipsize(body.get(2), textW - 10));
                            break;
                        }

                        body.add(l);
                    }

                    List<String> reason = this.wrap("Reason: " + (r.reason().isBlank() ? "none given" : r.reason()), textW);
                    if (reason.size() > 2) {
                        reason = reason.subList(0, 2);
                    }

                    int h = 30 + body.size() * 7 + reason.size() * 7 + 16;
                    if (cy + h > y && cy < bottom) {
                        roundRect(g, this.sx + 5, cy, this.sw - 10, h, 5, r.handled() ? 0xFF17171C : 0xFF1C1C22);
                        String kind = r.kind().substring(0, 1).toUpperCase(Locale.ROOT) + r.kind().substring(1);
                        g.textScaled(kind, this.sx + 10, cy + 4, 0.7F, r.handled() ? 0xFF9A9AA4 : 0xFFE8A33D);
                        g.textScaled(
                            r.handled() ? "Handled" : (r.time().length() >= 16 ? r.time().substring(5, 16) : r.time()),
                            this.sx
                                + this.sw
                                - 10
                                - (int)(this.font().width(r.handled() ? "Handled" : (r.time().length() >= 16 ? r.time().substring(5, 16) : r.time())) * 0.55F),
                            cy + 5,
                            0.55F,
                            r.handled() ? 0xFF5FBF6A : 0xFF5E5E68
                        );
                        g.textScaled(this.ellipsize("About " + r.about() + "  ·  by " + r.reporter(), textW), this.sx + 10, cy + 14, 0.6F, -1);
                        int ly = cy + 23;

                        for (String l : reason) {
                            g.textScaled(l, this.sx + 10, ly, 0.6F, 0xFFB8B8C2);
                            ly += 7;
                        }

                        for (String l : body) {
                            g.textScaled(l, this.sx + 10, ly, 0.6F, 0xFFD8D8E0);
                            ly += 7;
                        }

                        ly += 3;
                        int bh = 12;
                        List<Object[]> buttons = new ArrayList<>();
                        if (r.removable()) {
                            String what = r.kind().equals("blog post") ? "post" : "video";
                            String cmd = (r.kind().equals("blog post") ? "blog delete " : "mine delete ") + r.id();
                            buttons.add(
                                new Object[]{
                                    "Remove",
                                    0xFF3A2328,
                                    0xFFFF6961,
                                    (Runnable)() -> this.openPopup(
                                        "Remove this " + what + " for everyone?",
                                        List.of(new PhoneUiBase.PopItem("Remove " + what, 0xFFFF3B30, () -> this.reportAction(cmd, "Removed")))
                                    )
                                }
                            );
                        }

                        if (r.about().matches("[A-Za-z0-9_]{1,16}")) {
                            String who = r.about();
                            buttons.add(
                                new Object[]{
                                    "Ban",
                                    0xFF3A2328,
                                    0xFFFF6961,
                                    (Runnable)() -> this.openPopup(
                                        "Ban " + who + "?",
                                        List.of(
                                            new PhoneUiBase.PopItem(
                                                "Ban and delete their posts and videos", 0xFFFF3B30, () -> this.reportAction("block name " + who, "Banned " + who)
                                            )
                                        )
                                    )
                                }
                            );
                        }

                        if (!r.key().isEmpty() && !r.handled()) {
                            String key = r.key();
                            buttons.add(
                                new Object[]{"Handled", 0xFF1F3323, 0xFF5FBF6A, (Runnable)() -> this.reportAction("report done " + key, "Marked handled")}
                            );
                        }

                        if (!buttons.isEmpty()) {
                            int n = buttons.size();
                            int bw = (this.sw - 20 - (n - 1) * 3) / n;

                            for (int i = 0; i < n; i++) {
                                Object[] bt = buttons.get(i);
                                this.smallButton(g, this.sx + 10 + i * (bw + 3), ly, bw, bh, (String)bt[0], (Integer)bt[1], (Integer)bt[2], (Runnable)bt[3]);
                            }
                        }
                    }

                    cy += h + 4;
                }

                g.endScissor();
                int content = cy + this.scroll - y;
                this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - y)));
            }
        }
    }

    public void debugReports(boolean all) {
        this.reportsShowAll = all;
        this.openReports();
    }

    void smallButton(Gfx g, int x, int y, int w, int h, String label, int bg, int fg, Runnable r) {
        roundRect(g, x, y, w, h, 4, bg);
        float sc = Math.min(0.7F, (float)(w - 4) / Math.max(1, this.font().width(label)));
        this.centeredScaled(g, label, x + w / 2, y + h / 2 - Math.round(4.0F * sc), sc, fg);
        this.hit(x, y, x + w, y + h, r);
    }

    public void debugAdmin(String typed, boolean run) {
        this.go(PhoneUiBase.App.ADMIN);
        this.adminField.set(typed);
        if (run) {
            this.runAdmin();
        }
    }
}
