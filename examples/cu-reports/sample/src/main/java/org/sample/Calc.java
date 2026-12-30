package org.sample;

/** Arithmetic with checks: the tests cover most of it, not all. */
public final class Calc {

    private Calc() {
    }

    public static int add(int a, int b) {
        return Math.addExact(a, b);
    }

    public static int divide(int a, int b) {
        if (b == 0) {
            throw new ArithmeticException("division by zero");
        }
        return a / b;
    }

    public static long factorial(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("negative: " + n);
        }
        long result = 1;
        for (int i = 2; i <= n; i++) {
            result = Math.multiplyExact(result, i);
        }
        return result;
    }

    /** not tested at all */
    public static int gcd(int a, int b) {
        while (b != 0) {
            int t = a % b;
            a = b;
            b = t;
        }
        return Math.abs(a);
    }
}
