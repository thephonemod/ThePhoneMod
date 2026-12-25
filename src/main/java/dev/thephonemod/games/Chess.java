package dev.thephonemod.games;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class Chess {
    public static final int PAWN = 1;
    public static final int KNIGHT = 2;
    public static final int BISHOP = 3;
    public static final int ROOK = 4;
    public static final int QUEEN = 5;
    public static final int KING = 6;
    public final int[] board = new int[64];
    public boolean white = true;
    private boolean wk = true;
    private boolean wq = true;
    private boolean bk = true;
    private boolean bq = true;
    private int ep = -1;
    private int halfmoves;
    public int fullmove = 1;
    public final List<Move> history = new ArrayList<>();
    private final Map<Long, Integer> seen = new HashMap<>();
    public Move last;
    private static final int[] KNIGHT_D = new int[]{17, 15, 10, 6, -6, -10, -15, -17};
    private static final int[][] KNIGHT_FR = new int[][]{{1, 2}, {-1, 2}, {2, 1}, {-2, 1}, {2, -1}, {-2, -1}, {1, -2}, {-1, -2}};
    private static final int[][] KING_FR = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final int[][] ROOK_FR = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] BISHOP_FR = new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final int[] VALUE = new int[]{0, 100, 320, 330, 500, 900, 0};
    private static final int[] PST_PAWN = new int[]{
        0,
        0,
        0,
        0,
        0,
        0,
        0,
        0,
        5,
        10,
        10,
        -20,
        -20,
        10,
        10,
        5,
        5,
        -5,
        -10,
        0,
        0,
        -10,
        -5,
        5,
        0,
        0,
        0,
        20,
        20,
        0,
        0,
        0,
        5,
        5,
        10,
        25,
        25,
        10,
        5,
        5,
        10,
        10,
        20,
        30,
        30,
        20,
        10,
        10,
        50,
        50,
        50,
        50,
        50,
        50,
        50,
        50,
        0,
        0,
        0,
        0,
        0,
        0,
        0,
        0
    };
    private static final int[] PST_KNIGHT = new int[]{
        -50,
        -40,
        -30,
        -30,
        -30,
        -30,
        -40,
        -50,
        -40,
        -20,
        0,
        5,
        5,
        0,
        -20,
        -40,
        -30,
        5,
        10,
        15,
        15,
        10,
        5,
        -30,
        -30,
        0,
        15,
        20,
        20,
        15,
        0,
        -30,
        -30,
        5,
        15,
        20,
        20,
        15,
        5,
        -30,
        -30,
        0,
        10,
        15,
        15,
        10,
        0,
        -30,
        -40,
        -20,
        0,
        0,
        0,
        0,
        -20,
        -40,
        -50,
        -40,
        -30,
        -30,
        -30,
        -30,
        -40,
        -50
    };
    private static final int[] PST_BISHOP = new int[]{
        -20,
        -10,
        -10,
        -10,
        -10,
        -10,
        -10,
        -20,
        -10,
        5,
        0,
        0,
        0,
        0,
        5,
        -10,
        -10,
        10,
        10,
        10,
        10,
        10,
        10,
        -10,
        -10,
        0,
        10,
        10,
        10,
        10,
        0,
        -10,
        -10,
        5,
        5,
        10,
        10,
        5,
        5,
        -10,
        -10,
        0,
        5,
        10,
        10,
        5,
        0,
        -10,
        -10,
        0,
        0,
        0,
        0,
        0,
        0,
        -10,
        -20,
        -10,
        -10,
        -10,
        -10,
        -10,
        -10,
        -20
    };
    private static final int[] PST_KING = new int[]{
        20,
        30,
        10,
        0,
        0,
        10,
        30,
        20,
        20,
        20,
        0,
        0,
        0,
        0,
        20,
        20,
        -10,
        -20,
        -20,
        -20,
        -20,
        -20,
        -20,
        -10,
        -20,
        -30,
        -30,
        -40,
        -40,
        -30,
        -30,
        -20,
        -30,
        -40,
        -40,
        -50,
        -50,
        -40,
        -40,
        -30,
        -30,
        -40,
        -40,
        -50,
        -50,
        -40,
        -40,
        -30,
        -30,
        -40,
        -40,
        -50,
        -50,
        -40,
        -40,
        -30,
        -30,
        -40,
        -40,
        -50,
        -50,
        -40,
        -40,
        -30
    };
    private long deadline;
    private int nodes;

    public Chess() {
        int[] back = new int[]{4, 2, 3, 5, 6, 3, 2, 4};

        for (int f = 0; f < 8; f++) {
            this.board[f] = back[f];
            this.board[8 + f] = 1;
            this.board[48 + f] = -1;
            this.board[56 + f] = -back[f];
        }

        this.seen.merge(this.key(), 1, Integer::sum);
    }

    public static String sq(int s) {
        return "" + (char)(97 + s % 8) + (char)(49 + s / 8);
    }

    public boolean attacked(int s, boolean byWhite) {
        int f = s % 8;
        int r = s / 8;
        int sign = byWhite ? 1 : -1;
        int pr = r - sign;
        if (pr >= 0 && pr < 8) {
            if (f > 0 && this.board[pr * 8 + f - 1] == sign * 1) {
                return true;
            }

            if (f < 7 && this.board[pr * 8 + f + 1] == sign * 1) {
                return true;
            }
        }

        for (int[] d : KNIGHT_FR) {
            int nf = f + d[0];
            int nr = r + d[1];
            if (nf >= 0 && nf < 8 && nr >= 0 && nr < 8 && this.board[nr * 8 + nf] == sign * 2) {
                return true;
            }
        }

        for (int[] d : KING_FR) {
            int nf = f + d[0];
            int nr = r + d[1];
            if (nf >= 0 && nf < 8 && nr >= 0 && nr < 8 && this.board[nr * 8 + nf] == sign * 6) {
                return true;
            }
        }

        return this.slides(f, r, ROOK_FR, sign * 4, sign * 5) ? true : this.slides(f, r, BISHOP_FR, sign * 3, sign * 5);
    }

    private boolean slides(int f, int r, int[][] dirs, int a, int b) {
        for (int[] d : dirs) {
            int nf = f + d[0];
            int nr = r + d[1];

            while (nf >= 0 && nf < 8 && nr >= 0 && nr < 8) {
                int p = this.board[nr * 8 + nf];
                if (p == 0) {
                    nf += d[0];
                    nr += d[1];
                } else {
                    if (p == a || p == b) {
                        return true;
                    }
                    break;
                }
            }
        }

        return false;
    }

    public int kingSquare(boolean ofWhite) {
        int k = ofWhite ? 6 : -6;

        for (int i = 0; i < 64; i++) {
            if (this.board[i] == k) {
                return i;
            }
        }

        return -1;
    }

    public boolean inCheck() {
        int k = this.kingSquare(this.white);
        return k >= 0 && this.attacked(k, !this.white);
    }

    public List<Move> legalMoves() {
        List<Move> out = new ArrayList<>();

        for (Move m : this.pseudoMoves()) {
            Undo u = this.make(m);
            int k = this.kingSquare(!this.white);
            boolean ok = k >= 0 && !this.attacked(k, this.white);
            this.unmake(m, u);
            if (ok) {
                out.add(m);
            }
        }

        return out;
    }

    public List<Move> movesFrom(int from) {
        List<Move> out = new ArrayList<>();

        for (Move m : this.legalMoves()) {
            if (m.from() == from) {
                out.add(m);
            }
        }

        return out;
    }

    private List<Move> pseudoMoves() {
        List<Move> out = new ArrayList<>(48);
        int sign = this.white ? 1 : -1;

        for (int s = 0; s < 64; s++) {
            int p = this.board[s] * sign;
            if (p > 0) {
                int f = s % 8;
                int r = s / 8;
                int last;
                int one;
                switch (p) {
                    case 1:
                        int dir = sign * 8;
                        int start = this.white ? 1 : 6;
                        last = this.white ? 7 : 0;
                        one = s + dir;
                        if (one >= 0 && one < 64 && this.board[one] == 0) {
                            addPawn(out, s, one, last);
                            if (r == start && this.board[one + dir] == 0) {
                                out.add(new Move(s, one + dir, 0));
                            }
                        }
                        break;
                    case 2:
                        this.jumps(out, s, f, r, KNIGHT_FR, sign);
                        continue;
                    case 3:
                        this.rays(out, s, f, r, BISHOP_FR, sign);
                        continue;
                    case 4:
                        this.rays(out, s, f, r, ROOK_FR, sign);
                        continue;
                    case 5:
                        this.rays(out, s, f, r, ROOK_FR, sign);
                        this.rays(out, s, f, r, BISHOP_FR, sign);
                        continue;
                    case 6:
                        this.jumps(out, s, f, r, KING_FR, sign);
                        this.castles(out, s);
                    default:
                        continue;
                }

                for (int df : new int[]{-1, 1}) {
                    int nf = f + df;
                    if (nf >= 0 && nf <= 7) {
                        int t = one + df;
                        if (t >= 0 && t < 64 && (this.board[t] * sign < 0 || t == this.ep)) {
                            addPawn(out, s, t, last);
                        }
                    }
                }
            }
        }

        return out;
    }

    private static void addPawn(List<Move> out, int from, int to, int lastRank) {
        if (to / 8 == lastRank) {
            for (int pr = 5; pr >= 2; pr--) {
                out.add(new Move(from, to, pr));
            }
        } else {
            out.add(new Move(from, to, 0));
        }
    }

    private void jumps(List<Move> out, int s, int f, int r, int[][] dirs, int sign) {
        for (int[] d : dirs) {
            int nf = f + d[0];
            int nr = r + d[1];
            if (nf >= 0 && nf <= 7 && nr >= 0 && nr <= 7) {
                int t = nr * 8 + nf;
                if (this.board[t] * sign <= 0) {
                    out.add(new Move(s, t, 0));
                }
            }
        }
    }

    private void rays(List<Move> out, int s, int f, int r, int[][] dirs, int sign) {
        for (int[] d : dirs) {
            int nf = f + d[0];

            for (int nr = r + d[1]; nf >= 0 && nf < 8 && nr >= 0 && nr < 8; nr += d[1]) {
                int t = nr * 8 + nf;
                if (this.board[t] * sign > 0) {
                    break;
                }

                out.add(new Move(s, t, 0));
                if (this.board[t] != 0) {
                    break;
                }

                nf += d[0];
            }
        }
    }

    private void castles(List<Move> out, int s) {
        if (this.white && s == 4) {
            if (this.wk
                && this.board[5] == 0
                && this.board[6] == 0
                && this.board[7] == 4
                && !this.attacked(4, false)
                && !this.attacked(5, false)
                && !this.attacked(6, false)) {
                out.add(new Move(4, 6, 0));
            }

            if (this.wq
                && this.board[3] == 0
                && this.board[2] == 0
                && this.board[1] == 0
                && this.board[0] == 4
                && !this.attacked(4, false)
                && !this.attacked(3, false)
                && !this.attacked(2, false)) {
                out.add(new Move(4, 2, 0));
            }
        } else if (!this.white && s == 60) {
            if (this.bk
                && this.board[61] == 0
                && this.board[62] == 0
                && this.board[63] == -4
                && !this.attacked(60, true)
                && !this.attacked(61, true)
                && !this.attacked(62, true)) {
                out.add(new Move(60, 62, 0));
            }

            if (this.bq
                && this.board[59] == 0
                && this.board[58] == 0
                && this.board[57] == 0
                && this.board[56] == -4
                && !this.attacked(60, true)
                && !this.attacked(59, true)
                && !this.attacked(58, true)) {
                out.add(new Move(60, 58, 0));
            }
        }
    }

    private Undo make(Move m) {
        int p = this.board[m.from()];
        int cap = this.board[m.to()];
        int capAt = m.to();
        Undo u = new Undo(cap, capAt, this.wk, this.wq, this.bk, this.bq, this.ep, this.halfmoves);
        if (Math.abs(p) == 1 && m.to() == this.ep && cap == 0) {
            capAt = m.to() - (p > 0 ? 8 : -8);
            cap = this.board[capAt];
            this.board[capAt] = 0;
            u = new Undo(cap, capAt, this.wk, this.wq, this.bk, this.bq, this.ep, this.halfmoves);
        }

        this.board[m.to()] = m.promo() != 0 ? (p > 0 ? m.promo() : -m.promo()) : p;
        this.board[m.from()] = 0;
        if (Math.abs(p) == 6 && Math.abs(m.to() - m.from()) == 2) {
            int rFrom = m.to() > m.from() ? m.from() + 3 : m.from() - 4;
            int rTo = m.to() > m.from() ? m.from() + 1 : m.from() - 1;
            this.board[rTo] = this.board[rFrom];
            this.board[rFrom] = 0;
        }

        this.ep = Math.abs(p) == 1 && Math.abs(m.to() - m.from()) == 16 ? (m.to() + m.from()) / 2 : -1;
        if (p == 6) {
            this.wk = this.wq = false;
        }

        if (p == -6) {
            this.bk = this.bq = false;
        }

        if (m.from() == 0 || m.to() == 0) {
            this.wq = false;
        }

        if (m.from() == 7 || m.to() == 7) {
            this.wk = false;
        }

        if (m.from() == 56 || m.to() == 56) {
            this.bq = false;
        }

        if (m.from() == 63 || m.to() == 63) {
            this.bk = false;
        }

        this.halfmoves = Math.abs(p) != 1 && cap == 0 ? this.halfmoves + 1 : 0;
        this.white = !this.white;
        return u;
    }

    private void unmake(Move m, Undo u) {
        this.white = !this.white;
        int p = this.board[m.to()];
        if (m.promo() != 0) {
            p = p > 0 ? 1 : -1;
        }

        this.board[m.from()] = p;
        this.board[m.to()] = 0;
        this.board[u.capturedAt()] = u.captured();
        if (Math.abs(p) == 6 && Math.abs(m.to() - m.from()) == 2) {
            int rFrom = m.to() > m.from() ? m.from() + 3 : m.from() - 4;
            int rTo = m.to() > m.from() ? m.from() + 1 : m.from() - 1;
            this.board[rFrom] = this.board[rTo];
            this.board[rTo] = 0;
        }

        this.wk = u.wk();
        this.wq = u.wq();
        this.bk = u.bk();
        this.bq = u.bq();
        this.ep = u.ep();
        this.halfmoves = u.halfmoves();
    }

    public boolean play(Move want) {
        for (Move m : this.legalMoves()) {
            if (m.from() == want.from() && m.to() == want.to() && (m.promo() == want.promo() || want.promo() == 0 && m.promo() == 5)) {
                this.make(m);
                if (this.white) {
                    this.fullmove++;
                }

                this.history.add(m);
                this.last = m;
                this.seen.merge(this.key(), 1, Integer::sum);
                return true;
            }
        }

        return false;
    }

    public boolean promotes(int from, int to) {
        return Math.abs(this.board[from]) == 1 && (to / 8 == 7 || to / 8 == 0);
    }

    public long perft(int depth) {
        if (depth == 0) {
            return 1L;
        }

        long n = 0L;

        for (Move m : this.legalMoves()) {
            Undo u = this.make(m);
            n += this.perft(depth - 1);
            this.unmake(m, u);
        }

        return n;
    }

    public static Chess fromFen(String fen) {
        Chess c = new Chess();
        Arrays.fill(c.board, 0);
        String[] parts = fen.split(" ");
        int r = 7;
        int f = 0;

        for (char ch : parts[0].toCharArray()) {
            if (ch == '/') {
                r--;
                f = 0;
            } else if (Character.isDigit(ch)) {
                f += ch - '0';
            } else {
                int t = "pnbrqk".indexOf(Character.toLowerCase(ch)) + 1;
                c.board[r * 8 + f++] = Character.isUpperCase(ch) ? t : -t;
            }
        }

        c.white = parts[1].equals("w");
        String cs = parts[2];
        c.wk = cs.contains("K");
        c.wq = cs.contains("Q");
        c.bk = cs.contains("k");
        c.bq = cs.contains("q");
        c.ep = parts[3].equals("-") ? -1 : parts[3].charAt(0) - 'a' + (parts[3].charAt(1) - '1') * 8;
        c.seen.clear();
        return c;
    }

    public Result result() {
        if (this.legalMoves().isEmpty()) {
            return this.inCheck() ? (this.white ? Result.BLACK_MATES : Result.WHITE_MATES) : Result.STALEMATE;
        } else if (this.halfmoves >= 100) {
            return Result.FIFTY_MOVES;
        } else if (this.seen.getOrDefault(this.key(), 0) >= 3) {
            return Result.REPETITION;
        } else {
            return this.notEnough() ? Result.MATERIAL : Result.PLAYING;
        }
    }

    private boolean notEnough() {
        int minors = 0;

        for (int p : this.board) {
            int a = Math.abs(p);
            if (a == 1 || a == 4 || a == 5) {
                return false;
            }

            if (a == 2 || a == 3) {
                minors++;
            }
        }

        return minors <= 1;
    }

    private long key() {
        long h = this.white ? 1L : 2L;

        for (int i = 0; i < 64; i++) {
            h = h * 31L + this.board[i] + 7L;
        }

        h = h * 31L + (this.wk ? 1 : 0) + (this.wq ? 2 : 0) + (this.bk ? 4 : 0) + (this.bq ? 8 : 0);
        return h * 31L + this.ep;
    }

    private int evaluate() {
        int score = 0;

        for (int s = 0; s < 64; s++) {
            int p = this.board[s];
            if (p != 0) {
                int a = Math.abs(p);
                int sq = p > 0 ? s : (7 - s / 8) * 8 + s % 8;

                int v = VALUE[a] + switch (a) {
                    case 1 -> PST_PAWN[sq];
                    case 2 -> PST_KNIGHT[sq];
                    case 3 -> PST_BISHOP[sq];
                    case 4 -> sq / 8 == 6 ? 15 : 0;
                    default -> 0;
                    case 6 -> PST_KING[sq];
                };
                score += p > 0 ? v : -v;
            }
        }

        return this.white ? score : -score;
    }

    public Move botMove(Level level, Random random) {
        List<Move> moves = this.legalMoves();
        if (moves.isEmpty()) {
            return null;
        }

        if (random.nextDouble() < level.randomness) {
            return moves.get(random.nextInt(moves.size()));
        }

        this.deadline = System.currentTimeMillis() + 2000L;
        Collections.shuffle(moves, random);
        Move best = null;

        for (int depth = 1; depth <= level.depth; depth++) {
            Move found = null;
            int bestScore = -2147483647;
            this.order(moves);
            if (best != null && moves.remove(best)) {
                moves.add(0, best);
            }

            boolean outOfTime = false;

            for (Move m : moves) {
                Undo u = this.make(m);
                int sc = -this.search(depth - 1, -2147483647, -bestScore, level.depth >= 3);
                this.unmake(m, u);
                if (System.currentTimeMillis() > this.deadline && depth > 1) {
                    outOfTime = true;
                    break;
                }

                if (sc > bestScore) {
                    bestScore = sc;
                    found = m;
                }
            }

            if (outOfTime) {
                break;
            }

            if (found != null) {
                best = found;
            }
        }

        return best != null ? best : moves.get(0);
    }

    private int search(int depth, int alpha, int beta, boolean quiesce) {
        this.nodes++;
        if (depth <= 0) {
            if (this.inCheck() && this.legalMoves().isEmpty()) {
                return -100000;
            } else {
                return quiesce ? this.quiescence(alpha, beta, 4) : this.evaluate();
            }
        } else {
            List<Move> moves = this.legalMoves();
            if (moves.isEmpty()) {
                return this.inCheck() ? -100000 - depth : 0;
            }

            this.order(moves);

            for (Move m : moves) {
                Undo u = this.make(m);
                int sc = -this.search(depth - 1, -beta, -alpha, quiesce);
                this.unmake(m, u);
                if (sc >= beta) {
                    return beta;
                }

                if (sc > alpha) {
                    alpha = sc;
                }

                if ((this.nodes & 1023) == 0 && System.currentTimeMillis() > this.deadline) {
                    break;
                }
            }

            return alpha;
        }
    }

    private int quiescence(int alpha, int beta, int left) {
        int stand = this.evaluate();
        if (stand >= beta) {
            return beta;
        }

        if (stand > alpha) {
            alpha = stand;
        }

        if (left == 0) {
            return alpha;
        }

        List<Move> caps = new ArrayList<>();

        for (Move m : this.legalMoves()) {
            if (this.board[m.to()] != 0 || m.promo() != 0) {
                caps.add(m);
            }
        }

        this.order(caps);

        for (Move m : caps) {
            Undo u = this.make(m);
            int sc = -this.quiescence(-beta, -alpha, left - 1);
            this.unmake(m, u);
            if (sc >= beta) {
                return beta;
            }

            if (sc > alpha) {
                alpha = sc;
            }
        }

        return alpha;
    }

    private void order(List<Move> moves) {
        moves.sort((a, b) -> Integer.compare(this.guess(b), this.guess(a)));
    }

    private int guess(Move m) {
        int victim = Math.abs(this.board[m.to()]);
        return (victim == 0 ? 0 : 10 * VALUE[victim] - VALUE[Math.abs(this.board[m.from()])]) + (m.promo() != 0 ? 800 : 0);
    }

    public enum Level {
        BEGINNER("Beginner", 1, 0.45),
        EASY("Easy", 1, 0.12),
        MEDIUM("Medium", 2, 0.03),
        HARD("Hard", 3, 0.0),
        EXPERT("Expert", 5, 0.0);

        public final String label;
        final int depth;
        final double randomness;

        Level(String label, int depth, double randomness) {
            this.label = label;
            this.depth = depth;
            this.randomness = randomness;
        }
    }

    public record Move(int from, int to, int promo) {
        public String uci() {
            return Chess.sq(this.from) + Chess.sq(this.to) + (this.promo == 0 ? "" : String.valueOf("..nbrq".charAt(this.promo)));
        }
    }

    public enum Result {
        PLAYING,
        WHITE_MATES,
        BLACK_MATES,
        STALEMATE,
        FIFTY_MOVES,
        REPETITION,
        MATERIAL;
    }

    private record Undo(int captured, int capturedAt, boolean wk, boolean wq, boolean bk, boolean bq, int ep, int halfmoves) {
    }
}
