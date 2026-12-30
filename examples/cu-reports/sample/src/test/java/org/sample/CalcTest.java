package org.sample;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalcTest {

    @Test
    void adds() {
        assertEquals(5, Calc.add(2, 3));
    }

    @Test
    void dividesAndRefusesZero() {
        assertEquals(3, Calc.divide(7, 2));
        assertThrows(ArithmeticException.class, () -> Calc.divide(1, 0));
    }

    @Test
    void factorial() {
        assertEquals(120, Calc.factorial(5));
    }

    @Test
    @Disabled("gcd has no tests yet")
    void gcd() {
    }

    /** fails on purpose when SAMPLE_FAIL=true: the recording of a failed build */
    @Test
    @EnabledIfEnvironmentVariable(named = "SAMPLE_FAIL", matches = "true")
    void factorialOfTwenty() {
        assertEquals(2_432_902_008_176_640_001L, Calc.factorial(20), "20!");
    }
}
