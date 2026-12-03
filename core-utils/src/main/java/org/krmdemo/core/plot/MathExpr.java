package org.krmdemo.core.plot;

import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

/**
 * A function of one variable {@code x}, parsed from the way people write it: {@code x^2 - 2x - 3},
 * {@code 2 sin(x) + 1}, {@code (x - 1)(x + 3)}, {@code e^(-x^2/2)}.
 * <p>
 * Supported: {@code + - * / ^} (right-associative, {@code -x^2} is {@code -(x^2)}), parentheses, implicit
 * multiplication ({@code 2x}, {@code 3(x+1)}, {@code (x-1)(x+1)}), the constants {@code pi} and {@code e}, and the
 * functions {@code sin cos tan asin acos atan sinh cosh tanh exp ln log sqrt abs floor ceil sign}.
 * A mistake is reported with its position: {@code "x^2 - 2y": unknown name 'y' at 7}.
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
        Parser parser = new Parser(source);
        DoubleUnaryOperator f = parser.sum();
        parser.skipSpaces();
        if (parser.pos < source.length()) {
            throw parser.error("unexpected '" + source.charAt(parser.pos) + "'");
        }
        return new MathExpr(source, f);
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
        private int pos;

        Parser(String src) {
            this.src = src == null ? "" : src;
        }

        DoubleUnaryOperator sum() {
            DoubleUnaryOperator left = product();
            while (true) {
                skipSpaces();
                if (eat('+')) {
                    DoubleUnaryOperator a = left, b = product();
                    left = x -> a.applyAsDouble(x) + b.applyAsDouble(x);
                } else if (eat('-') || eat('−')) {
                    DoubleUnaryOperator a = left, b = product();
                    left = x -> a.applyAsDouble(x) - b.applyAsDouble(x);
                } else {
                    return left;
                }
            }
        }

        DoubleUnaryOperator product() {
            DoubleUnaryOperator left = unary();
            while (true) {
                skipSpaces();
                if (eat('*') || eat('·') || eat('×')) {
                    DoubleUnaryOperator a = left, b = unary();
                    left = x -> a.applyAsDouble(x) * b.applyAsDouble(x);
                } else if (eat('/')) {
                    DoubleUnaryOperator a = left, b = unary();
                    left = x -> a.applyAsDouble(x) / b.applyAsDouble(x);
                } else if (startsOperand()) {            // implicit multiplication: 2x, 3(x+1), (x-1)(x+1)
                    DoubleUnaryOperator a = left, b = power();
                    left = x -> a.applyAsDouble(x) * b.applyAsDouble(x);
                } else {
                    return left;
                }
            }
        }

        DoubleUnaryOperator unary() {
            skipSpaces();
            if (eat('-') || eat('−')) {
                DoubleUnaryOperator a = unary();
                return x -> -a.applyAsDouble(x);
            }
            if (eat('+')) {
                return unary();
            }
            return power();
        }

        DoubleUnaryOperator power() {
            DoubleUnaryOperator base = atom();
            skipSpaces();
            if (eat('^')) {
                DoubleUnaryOperator exponent = unary();   // right-associative: 2^3^2 = 2^9
                return x -> Math.pow(base.applyAsDouble(x), exponent.applyAsDouble(x));
            }
            if (eat('²')) {
                return x -> { double v = base.applyAsDouble(x); return v * v; };
            }
            if (eat('³')) {
                return x -> { double v = base.applyAsDouble(x); return v * v * v; };
            }
            return base;
        }

        DoubleUnaryOperator atom() {
            skipSpaces();
            int start = pos;
            if (eat('(')) {
                DoubleUnaryOperator inner = sum();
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
                    return x -> value;
                } catch (NumberFormatException ex) {
                    pos = start;
                    throw error("bad number '" + src.substring(start, Math.min(src.length(), start + 12)) + "'");
                }
            }
            if (pos < src.length() && (Character.isLetter(src.charAt(pos)) || src.charAt(pos) == 'π')) {
                if (src.charAt(pos) == 'π') {
                    pos++;
                    return x -> Math.PI;
                }
                while (pos < src.length() && Character.isLetter(src.charAt(pos))) {
                    pos++;
                }
                String name = src.substring(start, pos).toLowerCase(Locale.ROOT);
                DoubleUnaryOperator fn = FUNCTIONS.get(name);
                if (fn != null) {
                    DoubleUnaryOperator arg = power();     // sin x, sin(x), sin 2x is sin(2)*x like most calculators
                    return x -> fn.applyAsDouble(arg.applyAsDouble(x));
                }
                return name(name, start);
            }
            if (pos >= src.length()) {
                throw error("the expression ends too early");
            }
            throw error("unexpected '" + src.charAt(pos) + "'");
        }

        /** a run of letters that is not a function: x, pi, e, or a product of them like "xx" or "pix" */
        private DoubleUnaryOperator name(String name, int start) {
            DoubleUnaryOperator result = null;
            int i = 0;
            while (i < name.length()) {
                DoubleUnaryOperator part;
                if (name.startsWith("pi", i)) {
                    part = x -> Math.PI;
                    i += 2;
                } else if (name.charAt(i) == 'x') {
                    part = x -> x;
                    i++;
                } else if (name.charAt(i) == 'e') {
                    part = x -> Math.E;
                    i++;
                } else {
                    pos = start + i;
                    throw error("unknown name '" + name.substring(i) + "' (the variable is x; constants: pi, e)");
                }
                DoubleUnaryOperator a = result, b = part;
                result = a == null ? b : x -> a.applyAsDouble(x) * b.applyAsDouble(x);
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
