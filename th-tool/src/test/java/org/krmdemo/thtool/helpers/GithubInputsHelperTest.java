package org.krmdemo.thtool.helpers;

import org.junit.jupiter.api.Test;
import org.krmdemo.thtool.ThymeleafToolCtx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.core.collect.CuStreams.linkedMap;
import static org.krmdemo.core.collect.CuStreams.nameValue;
import static org.krmdemo.thtool.helpers.GithubInputsHelper.VAR_NAME__GITHUB_INPUTS;
import static org.krmdemo.thtool.helpers.GithubInputsHelper.VAR_PROP_NAME__RELEASE_PHASE;
import static org.krmdemo.thtool.helpers.GithubInputsHelper.VAR_PROP_NAME__RELEASE_TYPE;
import static org.krmdemo.thtool.helpers.GithubInputsHelper.VAR_PROP_VALUE__PHASE_MAIN;
import static org.krmdemo.thtool.helpers.GithubInputsHelper.VAR_PROP_VALUE__PHASE_NEXT;
import static org.krmdemo.thtool.helpers.GithubInputsHelper.VAR_PROP_VALUE__RELEASE_TYPE_INTERNAL;
import static org.krmdemo.thtool.helpers.GithubInputsHelper.VAR_PROP_VALUE__RELEASE_TYPE_PUBLIC;

/**
 * A unit-test for <b>{@code th-tool}</b>-helper {@link GithubInputsHelper}.
 */
public class GithubInputsHelperTest {

}
