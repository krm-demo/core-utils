package org.krmdemo.core.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.core.lang.ObjectProps;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * A unit-test to verify the utility-class {@link CuResources}
 */
public class CuResourcesTest {

    @Test
    void testResourceAsText() {
        assertThatExceptionOfType(NullPointerException.class).isThrownBy(
            () -> CuResources.resourceAsText(null));
        assertThatIllegalArgumentException().isThrownBy(
            () -> CuResources.resourceAsText("some-unknown-resource")
        ).withMessageContaining("could not locate the resource by path 'some-unknown-resource'");
        assertThat(CuResources.resourceAsText("vars/var-aaa.json")).isEqualToIgnoringWhitespace("""
            {
              "a": "the value of property 'a'",
              "b": "the value of property 'b'",
              "c": {
                "d": "the value of property 'c.d'",
                "e": "the value of property 'c.e'"
              },
              "seq" : ["1", "2", "3"]
            }""");
    }

    @Test
    void testResourceAsTextOpt() {
        assertThatExceptionOfType(NullPointerException.class).isThrownBy(
            () -> CuResources.resourceAsText(null));
        assertThat(CuResources.resourceAsTextOpt("some-unknown-resource")).isEmpty();
        Optional<String> textOpt = CuResources.resourceAsTextOpt("vars/var-bbb.json");
        assertThat(textOpt.orElseThrow()).isEqualToIgnoringWhitespace("""
            [
              {
                "a": "the value of property '[0].a'",
                "b": "the value of property '[0].b'"
              },
              "the value of element '[1]'",
              "the value of element '[2]'",
              [
                "the value of element '[3][0]'",
                "the value of element '[3][1]'"
              ]
            ]""");
    }

    @Test
    void testCreationIsProhibited() {
        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> ObjectProps.newInstance(CuResources.class))
            .withMessage("Cannot instantiate utility-class org.krmdemo.core.io.CuResources");
    }
}
