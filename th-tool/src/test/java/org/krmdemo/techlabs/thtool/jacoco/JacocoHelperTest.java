package org.krmdemo.techlabs.thtool.jacoco;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.krmdemo.techlabs.thtool.ThymeleafToolCtx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.techlabs.thtool.ThymeleafToolCtx.DEFAULT_VARS_DIR__AS_FILE;

/**
 * A unit-test for <b>{@code th-tool}</b>-helper {@link JacocoHelper}.
 */
@Slf4j
@Tag("integration-test")
public class JacocoHelperTest {

    private static final ThymeleafToolCtx ttCtx = new ThymeleafToolCtx();

    @BeforeAll
    static void beforeAll() {
        ttCtx.processDirectory(DEFAULT_VARS_DIR__AS_FILE);
    }

    @Test
    void testBadgeHtml() {
        JacocoHelper jacoco = JacocoHelper.fromCtxLazy(ttCtx);
        assertThat(jacoco.getBp().getRoot().getBadgeHtml()).contains("jacoco-reports");
    }

    @Test
    void testBadgeMarkdown() {
        JacocoHelper jacoco = JacocoHelper.fromCtxLazy(ttCtx);
        assertThat(jacoco.getBp().getRoot().getBadgeMD()).contains("[JaCoCo report]");
    }

    @Test
    void testBadgeValue() {
        JacocoHelper jacoco = JacocoHelper.fromCtxLazy(ttCtx);
        log.info("" + jacoco);
        if (jacoco.getJacocoCounter().isEmpty()) {
            assertThat(jacoco.getBadgeValue()).isEqualTo(JacocoCounter.NO_VALUE_STR);
            assertThat(jacoco.getBadgeTooltip()).isEmpty();
        } else {
            assertThat(jacoco.getBadgeValue()).matches("\\d?\\d?\\d.\\d\\d");
            assertThat(jacoco.getBadgeTooltip()).startsWith("JaCoCo LINE:");
        }
    }
}
