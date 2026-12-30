package org.krmdemo.thtool;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link SvgSource}: the names of URLs and the errors of URLs that cannot be read (no network needed: a port of
 * this machine that nobody listens on).
 */
class SvgSourceTest {

    @Test
    void theNameOfAUrl() {
        assertThat(SvgSource.nameOfUrl("https://example.org/img/logo.svg?v=2")).isEqualTo("logo.svg");
        assertThat(SvgSource.nameOfUrl("https://example.org/")).isEqualTo("picture.svg");
        assertThat(SvgSource.nameOfUrl("https://example.org")).isEqualTo("picture.svg");
        assertThat(SvgSource.nameOfUrl("https://exa mple.org/x.svg")).as("not a URI").isEqualTo("picture.svg");
    }

    @Test
    void aUrlThatIsNotOne() {
        assertThatThrownBy(() -> SvgSource.load(List.of("https://exa mple.org/x.svg")))
            .isInstanceOf(ThToolException.class).hasMessage("not a valid URL: https://exa mple.org/x.svg")
            .satisfies(ex -> assertThat(((ThToolException) ex).getExitCode()).isEqualTo(ThToolException.EXIT_USAGE));
    }

    @Test
    void aUrlThatCannotBeRead() {
        assertThatThrownBy(() -> SvgSource.load(List.of("http://127.0.0.1:1/logo.svg")))
            .isInstanceOf(ThToolException.class).hasMessageStartingWith("cannot read http://127.0.0.1:1/logo.svg: ")
            .satisfies(ex -> assertThat(((ThToolException) ex).getHint()).contains("-Dhttps.proxyHost"));
    }
}
