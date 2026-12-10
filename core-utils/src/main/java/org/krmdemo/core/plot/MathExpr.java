package org.krmdemo.core.plot;

import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;

/**
 * A function of one variable {@code x} (or of {@code x} and {@code y}: {@link #parseXY}), parsed from the way people
 * write it: {@code x^2 - 2x - 3},
 * {@code 2 sin(x) + 1}, {@code (x - 1)(x + 3)}, {@code e^(-x^2/2)}.
 * <p>
 * Supported: {@code + - * / ^} (right-associative, {@code -x^2} is {@code -(x^2)}), parentheses, implicit
 * multiplication ({@code 2x}, {@code 3(x+1)}, {@code (x-1)(x+1)}), the constants {@code pi} and {@code e}, and the
 * functions {@code sin cos tan asin acos atan sinh cosh tanh exp ln log sqrt abs floor ceil sign}.
 * A mistake is reported with its position: {@code "x^2 - 2y": unknown name 'y' at 7}.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested CuPlotTest}</p>
 */
public final class MathExpr implements DoubleUnaryOperator {

    private static final Map<String, DoubleUnaryOperator> FUNCTIONS = Map.ofEntries(
        Map.entry("sin", Math::sin), Map.entry("cos", Math::cos), Map.entry("tan", Math::tan),
        Map.entry("asin", Math::asin), Map.entry("acos", Math::acos), Map.entry("atan", Math::atan),
        Map.entry("sinh", Math::sinh), Map.entry("cosh", Math::cosh), Map.entry("tanh", Math::tanh),
        Map.entry("exp", Math::exp), Map.entry("ln", Math::log), Map.entry("log", Math::log10),
        Map.entry("sqrt", Math::sqrt), Map.entry("abs", Math::abs), Map.entry("floor", Math::floor),
        Map.entry("ceil", Math::ceil), Map.entry("sign", Math::signum));

    private final String source;
    private final DoubleUnaryOperator compiled;

    private MathExpr(String source, DoubleUnaryOperator compiled) {
        this.source = source;
        this.compiled = compiled;
    }

    /**
     * @param source a function of {@code x}, like {@code x^2 - 2x - 3}
     * @return the parsed function
     * @throws IllegalArgumentException with the position of the mistake
     */
    public static MathExpr parse(String source) {
        DoubleBinaryOperator f = parse(source, false);
        return new MathExpr(source, x -> f.applyAsDouble(x, 0));
    }

    /**
     * @param source a function of {@code x} and {@code y}, like {@code e^(-(x^2 + y^2)/2)} or {@code sin(x) cos(y)};
     *               {@code xy} is {@code x * y}
     * @return the parsed function: {@code f.applyAsDouble(x, y)}
     * @throws IllegalArgumentException with the position of the mistake
     */
    public static DoubleBinaryOperator parseXY(String source) {
        return parse(source, true);
    }

    private static DoubleBinaryOperator parse(String source, boolean xy) {
        Parser parser = new Parser(source, xy);
        DoubleBinaryOperator f = parser.sum();
        parser.skipSpaces();
        if (parser.pos < parser.src.length()) {
            throw parser.error("unexpected '" + parser.src.charAt(parser.pos) + "'");
        }
        return f;
    }

    /**
     * @param x the value of the variable
     * @return the value of the function at {@code x}
     */
    public double at(double x) {
        return compiled.applyAsDouble(x);
    }

    @Override
    public double applyAsDouble(double x) {
        return at(x);
    }

    @Override
    public String toString() {
        return source;
    }

    // --------------------------------------------------------------------------------------------

    private static final class Parser {
        private final String src;
        private final boolean xy;
        private int pos;

        Parser(String src, boolean xy) {
            this.src = src == null ? "" : src;
            this.xy = xy;
        }

        DoubleBinaryOperator sum() {
            DoubleBinaryOperator left = product();
            while (true) {
                skipSpaces();
                if (eat('+')) {
                    DoubleBinaryOperator a = left, b = product();
                    left = (x, y) -> a.applyAsDouble(x, y) + b.applyAsDouble(x, y);
                } else if (eat('-') || eat('−')) {
                    DoubleBinaryOperator a = left, b = product();
                    left = (x, y) -> a.applyAsDouble(x, y) - b.applyAsDouble(x, y);
                } else {
                    return left;
                }
            }
        }

        DoubleBinaryOperator product() {
            DoubleBinaryOperator left = unary();
            while (true) {
                skipSpaces();
                if (eat('*') || eat('·') || eat('×')) {
                    DoubleBinaryOperator a = left, b = unary();
                    left = (x, y) -> a.applyAsDouble(x, y) * b.applyAsDouble(x, y);
                } else if (eat('/')) {
                    DoubleBinaryOperator a = left, b = unary();
                    left = (x, y) -> a.applyAsDouble(x, y) / b.applyAsDouble(x, y);
                } else if (startsOperand()) {            // implicit multiplication: 2x, 3(x+1), (x-1)(x+1)
                    DoubleBinaryOperator a = left, b = power();
                    left = (x, y) -> a.applyAsDouble(x, y) * b.applyAsDouble(x, y);
                } else {
                    return left;
                }
            }
        }

        DoubleBinaryOperator unary() {
            skipSpaces();
            if (eat('-') || eat('−')) {
                DoubleBinaryOperator a = unary();
                return (x, y) -> -a.applyAsDouble(x, y);
            }
            if (eat('+')) {
                return unary();
            }
            return power();
        }

        DoubleBinaryOperator power() {
            DoubleBinaryOperator base = atom();
            skipSpaces();
            if (eat('^')) {
                DoubleBinaryOperator exponent = unary();   // right-associative: 2^3^2 = 2^9
                return (x, y) -> Math.pow(base.applyAsDouble(x, y), exponent.applyAsDouble(x, y));
            }
            if (eat('²')) {
                return (x, y) -> { double v = base.applyAsDouble(x, y); return v * v; };
            }
            if (eat('³')) {
                return (x, y) -> { double v = base.applyAsDouble(x, y); return v * v * v; };
            }
            return base;
        }

        DoubleBinaryOperator atom() {
            skipSpaces();
            int start = pos;
            if (eat('(')) {
                DoubleBinaryOperator inner = sum();
                skipSpaces();
                if (!eat(')')) {
                    throw error("missing ')' for the '(' at " + start);
                }
                return inner;
            }
            if (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.')) {
                while (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.')) {
                    pos++;
                }
                if (pos < src.length() && (src.charAt(pos) == 'E') ) {   // 1E-3 (capital only: "e" is a constant)
                    pos++;
                    if (pos < src.length() && (src.charAt(pos) == '-' || src.charAt(pos) == '+')) {
                        pos++;
                    }
                    while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                        pos++;
                    }
                }
                try {
                    double value = Double.parseDouble(src.substring(start, pos));
                    return (x, y) -> value;
                } catch (NumberFormatException ex) {
                    pos = start;
                    throw error("bad number '" + src.substring(start, Math.min(src.length(), start + 12)) + "'");
                }
            }
            if (pos < src.length() && (Character.isLetter(src.charAt(pos)) || src.charAt(pos) == 'π')) {
                if (src.charAt(pos) == 'π') {
                    pos++;
                    return (x, y) -> Math.PI;
                }
                while (pos < src.length() && Character.isLetter(src.charAt(pos))) {
                    pos++;
                }
                String name = src.substring(start, pos).toLowerCase(Locale.ROOT);
                DoubleUnaryOperator fn = FUNCTIONS.get(name);
                if (fn != null) {
                    DoubleBinaryOperator arg = power();     // sin x, sin(x), sin 2x is sin(2)*x like most calculators
                    return (x, y) -> fn.applyAsDouble(arg.applyAsDouble(x, y));
                }
                return name(name, start);
            }
            if (pos >= src.length()) {
                throw error("the expression ends too early");
            }
            throw error("unexpected '" + src.charAt(pos) + "'");
        }

        /** a run of letters that is not a function: x, pi, e, or a product of them like "xx" or "pix" */
        private DoubleBinaryOperator name(String name, int start) {
            DoubleBinaryOperator result = null;
            int i = 0;
            while (i < name.length()) {
                DoubleBinaryOperator part;
                if (name.startsWith("pi", i)) {
                    part = (x, y) -> Math.PI;
                    i += 2;
                } else if (name.charAt(i) == 'x') {
                    part = (x, y) -> x;
                    i++;
                } else if (xy && name.charAt(i) == 'y') {
                    part = (x, y) -> y;
                    i++;
                } else if (name.charAt(i) == 'e') {
                    part = (x, y) -> Math.E;
                    i++;
                } else {
                    pos = start + i;
                    throw error("unknown name '" + name.substring(i) + "' ("
                        + (xy ? "the variables are x and y" : "the variable is x") + "; constants: pi, e)");
                }
                DoubleBinaryOperator a = result, b = part;
                result = a == null ? b : (x, y) -> a.applyAsDouble(x, y) * b.applyAsDouble(x, y);
            }
            return result;
        }

        boolean startsOperand() {
            skipSpaces();
            if (pos >= src.length()) {
                return false;
            }
            char c = src.charAt(pos);
            return c == '(' || Character.isLetterOrDigit(c) || c == 'π' || c == '.';
        }

        boolean eat(char c) {
            if (pos < src.length() && src.charAt(pos) == c) {
                pos++;
                return true;
            }
            return false;
        }

        void skipSpaces() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }

        IllegalArgumentException error(String message) {
            return new IllegalArgumentException("\"" + src + "\": " + message + " at " + pos);
        }
    }
}
