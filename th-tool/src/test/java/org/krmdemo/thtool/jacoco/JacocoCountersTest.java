package org.krmdemo.thtool.jacoco;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.thtool.ThymeleafToolCtx;
import org.krmdemo.thtool.badges.BadgeProvider;
import org.krmdemo.thtool.badges.BadgeVersionProvider;
import org.krmdemo.thtool.helpers.CommitGroupMajor;
import org.krmdemo.thtool.helpers.CommitGroupMinor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * {@link JacocoCounter}, {@link JacocoCounterType}, a broken report for {@link JacocoHelper},
 * and the badge providers, without the reports of a real build.
 */
class JacocoCountersTest {

    @Test
    void counterTypes() {
        assertThat(JacocoCounterType.valueOf((Object) "LINE")).isEqualTo(JacocoCounterType.LINE);
        assertThat(JacocoCounterType.valueOf((Object) 1)).isEqualTo(JacocoCounterType.BRANCH);
        assertThatIllegalArgumentException().isThrownBy(() -> JacocoCounterType.valueOf((Object) null))
            .withMessage("typeObj is null");
        assertThatIllegalArgumentException().isThrownBy(() -> JacocoCounterType.valueOf((Object) 1.5))
            .withMessage("unsupported type - class java.lang.Double");
    }

    @Test
    void counters() {
        assertThat(JacocoCounter.fromItems(null)).isSameAs(JacocoCounter.EMPTY_COUNTER);
        assertThat(JacocoCounter.fromItems(List.of())).isSameAs(JacocoCounter.EMPTY_COUNTER);
        assertThat(JacocoCounter.EMPTY_COUNTER).hasToString(JacocoCounter.NO_VALUE_STR);
        assertThat(JacocoCounter.EMPTY_COUNTER.getBadgeValue()).isEqualTo(JacocoCounter.NO_VALUE_STR);
        assertThat(JacocoCounter.EMPTY_COUNTER.getBadgeTooltip()).isEmpty();
        assertThat(JacocoCounter.EMPTY_COUNTER.getBadgeValueRange()).isEqualTo(JacocoPercentageRange.UNKNOWN);

        JacocoCounter noLines = JacocoCounter.fromItems(List.of(Map.of("type", "BRANCH", "missed", "1", "covered", "1")));
        assertThat(noLines.getBadgeValue()).isEqualTo(JacocoCounter.NO_VALUE_STR);
        assertThat(noLines.toString()).contains("BRANCH");

        JacocoCounter.Item none = new JacocoCounter.Item(0, 0);
        assertThat(none.percentage()).isNaN();
        assertThat(none.percentageStr()).isEqualTo(JacocoCounter.NO_VALUE_STR);
        JacocoCounter lines = JacocoCounter.fromItems(List.of(Map.of("type", "LINE", "missed", 1, "covered", 3)));
        assertThat(lines.getBadgeValue()).isEqualTo(String.format("%.2f", 75.0));
        assertThat(lines.getBadgeTooltip()).startsWith("JaCoCo LINE: 100 * 3 / (3 + 1)");
        assertThat(lines.getBadgeValueRange()).isNotEqualTo(JacocoPercentageRange.UNKNOWN);
    }

    @Test
    void brokenReport(@TempDir Path dir) throws Exception {
        Path broken = Files.writeString(dir.resolve("jacoco.xml"), "<report><counter");
        ThymeleafToolCtx ttCtx = new ThymeleafToolCtx();
        JacocoHelper.register(ttCtx, broken.toString());
        JacocoHelper jacoco = JacocoHelper.fromCtx(ttCtx);
        assertThat(jacoco.getJacocoCounter()).isSameAs(JacocoCounter.EMPTY_COUNTER);
        assertThat(jacoco.getJacocoCounter()).as("loaded once").isSameAs(JacocoCounter.EMPTY_COUNTER);
        assertThat(jacoco.getBadgeValue()).isEqualTo(JacocoCounter.NO_VALUE_STR);
    }

    @Test
    void badgeProviders() {
        assertThat(BadgeProvider.EMPTY.getBadgeHtml()).isEmpty();
        assertThat(BadgeProvider.EMPTY.getBadgeMD()).isEmpty();
        assertThat(BadgeProvider.EMPTY.getTargetUrl()).isEqualTo("!!! no target URL !!!");
        assertThat(BadgeProvider.EMPTY.comments()).isEqualTo("EMPTY badge-provider");

        BadgeVersionProvider noTitle = new BadgeVersionProvider.FuncRec(
            v -> "img-" + v, v -> "url-" + v, v -> "alt-" + v, null);
        BadgeVersionProvider blankTitle = new BadgeVersionProvider.FuncRec(
            v -> "img-" + v, v -> "url-" + v, v -> "alt-" + v, v -> " ");
        BadgeVersionProvider withTitle = new BadgeVersionProvider.FuncRec(
            v -> "img-" + v, v -> "url-" + v, v -> "alt-" + v, v -> "title-" + v);
        assertThat(noTitle.badgeMD("1.2")).isEqualTo("[![alt-1.2](img-1.2)](url-1.2)");
        assertThat(blankTitle.badgeMD("1.2")).isEqualTo("[![alt-1.2](img-1.2)](url-1.2)");
        assertThat(withTitle.badgeMD("1.2")).isEqualTo("[![alt-1.2](img-1.2)](url-1.2 \"title-1.2\")");
        assertThat(noTitle.badgeHtml("1.2")).doesNotContain("title=");
        assertThat(blankTitle.badgeHtml("1.2")).doesNotContain("title=");
        assertThat(withTitle.badgeHtml("1.2")).contains(" title=\"title-1.2\"");

        CommitGroupMajor major = new CommitGroupMajor();
        CommitGroupMinor minor = new CommitGroupMinor();
        assertThat(withTitle.badgeHtml(major)).contains("url-null");
        assertThat(withTitle.badgeMD(major)).contains("url-null");
        assertThat(withTitle.badgeMD(minor)).contains("url-null");
        assertThat(BadgeProvider.of(withTitle, major).getTargetUrl()).isEqualTo("url-null");
        assertThat(BadgeProvider.of(withTitle, minor).getBadgeMD()).contains("img-null");
    }
}
