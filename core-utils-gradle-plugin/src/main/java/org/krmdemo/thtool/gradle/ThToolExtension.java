package org.krmdemo.thtool.gradle;

import org.gradle.api.provider.Property;

/**
 * The extension {@code thTool} of {@link ThToolPlugin}:
 * <pre>
 * thTool {
 *     version = "21.30"   // th-tool of another version than the plugin
 * }
 * </pre>
 */
public abstract class ThToolExtension {

    /** @return the version of {@code io.github.krm-demo:th-tool} to run (default: the version of the plugin) */
    public abstract Property<String> getVersion();
}
