package dev.thephonemod.tools;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

public final class Calc {
    private static final MathContext MC = new MathContext(16, RoundingMode.HALF_EVEN);
    private static final int MAX_DIGITS = 12;
    private String entry = "0";
    private BigDecimal acc;
    private char op;
    private boolean fresh = true;
    private char lastOp;
    private BigDecimal lastOperand;
    private boolean error;
    private String history = "";

    public String display() {
        return this.error ? "Error" : this.entry;
    }

    public String history() {
        return this.history;
    }

    public char pending() {
        return this.fresh ? this.op : '\u0000';
    }

    public boolean clearsAll() {
        return this.fresh || this.entry.equals("0");
    }

    public void press(char k) {
        if (this.error && k != 'C') {
            this.clear();
        }

        switch (k) {
            case '%':
                BigDecimal v = this.value();
                v = this.acc == null || this.op == 0 || this.op != '+' && this.op != '-'
                    ? v.divide(BigDecimal.valueOf(100L), MC)
                    : this.acc.multiply(v, MC).divide(BigDecimal.valueOf(100L), MC);
                this.entry = format(v);
            case '&':
            case '\'':
            case '(':
            case ')':
            case ',':
            case ':':
            case ';':
            case '>':
            case '?':
            case '@':
            case 'A':
            case 'B':
            case 'D':
            case 'E':
            case 'F':
            case 'G':
            case 'H':
            case 'I':
            case 'J':
            case 'K':
            case 'L':
            case 'M':
            case 'N':
            case 'O':
            case 'P':
            case 'Q':
            case 'R':
            case 'S':
            case 'T':
            case 'U':
            case 'V':
            case 'W':
            case 'X':
            case 'Y':
            case 'Z':
            case '[':
            case '\\':
            case ']':
            case '^':
            case '_':
            case '`':
            case 'a':
            case 'b':
            case 'c':
            case 'd':
            case 'e':
            case 'f':
            case 'g':
            case 'h':
            case 'i':
            case 'j':
            case 'k':
            case 'l':
            case 'm':
            case 'n':
            case 'o':
            case 'p':
            case 'q':
            case 'r':
            case 's':
            case 't':
            case 'u':
            case 'v':
            case 'w':
            case 'x':
            case 'y':
            case 'z':
            case '{':
            case '|':
            case '}':
            default:
                break;
            case '*':
            case '+':
            case '-':
            case '/':
                this.operation(k);
                break;
            case '.':
                if (this.fresh) {
                    this.entry = "0";
                    this.fresh = false;
                }

                if (!this.entry.contains(".")) {
                    this.entry = this.entry + ".";
                }
                break;
            case '0':
            case '1':
            case '2':
            case '3':
            case '4':
            case '5':
            case '6':
            case '7':
            case '8':
            case '9':
                this.digit(k);
                break;
            case '<':
                if (this.fresh) {
                    return;
                }

                this.entry = this.entry.length() > 1 && (this.entry.length() != 2 || !this.entry.startsWith("-"))
                    ? this.entry.substring(0, this.entry.length() - 1)
                    : "0";
                break;
            case '=':
                this.equals();
                break;
            case 'C':
                if (this.clearsAll()) {
                    this.clear();
                } else {
                    this.entry = "0";
                    this.fresh = true;
                }
                break;
            case '~':
                if (this.entry.equals("0")) {
                    return;
                }

                this.entry = this.entry.startsWith("-") ? this.entry.substring(1) : "-" + this.entry;
        }
    }

    private void digit(char d) {
        if (this.fresh) {
            this.entry = "0";
            this.fresh = false;
            if (this.op == 0) {
                this.history = "";
            }
        }

        if (this.entry.replace("-", "").replace(".", "").length() < 12) {
            this.entry = this.entry.equals("0") ? String.valueOf(d) : (this.entry.equals("-0") ? "-" + d : this.entry + d);
        }
    }

    private void operation(char k) {
        if (this.op != 0 && !this.fresh) {
            if (!this.apply()) {
                return;
            }
        } else if (this.op == 0) {
            this.acc = this.value();
        }

        this.op = k;
        this.fresh = true;
        this.history = format(this.acc) + " " + symbol(k);
    }

    private void equals() {
        if (this.op != 0) {
            BigDecimal b = this.fresh ? this.acc : this.value();
            this.lastOp = this.op;
            this.lastOperand = b;
            this.history = format(this.acc) + " " + symbol(this.op) + " " + format(b) + " =";
            this.entry = format(b);
            this.fresh = false;
            if (!this.apply()) {
                return;
            }

            this.op = 0;
        } else if (this.lastOp != 0) {
            this.acc = this.value();
            this.history = format(this.acc) + " " + symbol(this.lastOp) + " " + format(this.lastOperand) + " =";
            this.op = this.lastOp;
            this.entry = format(this.lastOperand);
            this.fresh = false;
            if (!this.apply()) {
                return;
            }

            this.op = 0;
        }

        this.fresh = true;
    }

    private boolean apply() {
        BigDecimal b = this.value();
        BigDecimal r;
        switch (this.op) {
            case '*':
                r = this.acc.multiply(b, MC);
                break;
            case '+':
                r = this.acc.add(b, MC);
                break;
            case ',':
            case '.':
            default:
                r = b;
                break;
            case '-':
                r = this.acc.subtract(b, MC);
                break;
            case '/':
                if (b.signum() == 0) {
                    this.error = true;
                    this.history = "Can't divide by zero";
                    return false;
                }

                r = this.acc.divide(b, MC);
        }

        if (r.abs().compareTo(new BigDecimal("1e100")) > 0) {
            this.error = true;
            this.history = "Too big";
            return false;
        } else {
            this.acc = r;
            this.entry = format(r);
            this.fresh = true;
            return true;
        }
    }

    private BigDecimal value() {
        try {
            return new BigDecimal(this.entry);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private void clear() {
        this.entry = "0";
        this.acc = null;
        this.op = 0;
        this.lastOp = 0;
        this.fresh = true;
        this.error = false;
        this.history = "";
    }

    public static String symbolOf(char op) {
        return symbol(op);
    }

    static String symbol(char op) {
        return switch (op) {
            case '*' -> "×";
            case '-' -> "−";
            case '/' -> "÷";
            default -> String.valueOf(op);
        };
    }

    public static String format(BigDecimal v) {
        if (v == null) {
            return "0";
        } else if (v.signum() == 0) {
            return "0";
        } else {
            BigDecimal a = v.abs();
            if (a.compareTo(new BigDecimal("1e12")) < 0 && a.compareTo(new BigDecimal("1e-9")) >= 0) {
                BigDecimal r = v.round(new MathContext(12, RoundingMode.HALF_EVEN)).stripTrailingZeros();
                return r.toPlainString();
            } else {
                String s = String.format(Locale.ROOT, "%.8e", v);
                String mant = s.substring(0, s.indexOf('e')).replaceAll("0+$", "").replaceAll("\\.$", "");
                int exp = Integer.parseInt(s.substring(s.indexOf('e') + 1));
                return mant + "e" + exp;
            }
        }
    }
}
