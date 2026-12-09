package org.krmdemo.core.io;

import org.krmdemo.cu.CU;
import org.apache.commons.io.IOUtils;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Utility-class to load the classpath-resources and copy them to the local file system,
 * that invokes standard JDK utilities, but wraps {@link java.io.IOException}
 * into {@link IllegalStateException} and creates missing parent directories.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public class CuResources {

    /**
     * Loading the content of classpath-resource by path {@code file} as {@link String}
     * (it's allowed to use for text-resources only) and throws {@link IllegalStateException}
     * if the resource could not be located or its content could not be loaded for any reason.
     *
     * @param resourcePath the absolute path of classpath-resource (without leading {@code '/'}-slash)
     * @return the content of classpath-resource by path {@code resourcePath} as {@link String}
     */
    public static String resourceAsText(String resourcePath) {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        URL resourceUrl = classLoader.getResource(resourcePath);
        if (resourceUrl == null) {
            throw new IllegalArgumentException(String.format(
                "could not locate the resource by path '%s'", resourcePath));
        }
        try (InputStream resourceStream = resourceUrl.openStream()) {
            return IOUtils.toString(resourceStream, Charset.defaultCharset());
        } catch (IOException ioEx) {
            throw new IllegalArgumentException(
                String.format("could not load the resource by path '%s' (resource URL is '%s')",
                    resourcePath, resourceUrl), ioEx);
        }
    }

    /**
     * Loading the content of classpath-resource by path {@code file} as {@code Optional<String>},
     * and the returned value is {@link Optional#empty()} if the resource could not be loaded for any reason.
     *
     * @param resourcePath the absolute path of classpath-resource (without leading {@code '/'}-slash)
     * @return the content of classpath-resource by path {@code resourcePath} or {@link Optional#empty()}
     */
    public static Optional<String> resourceAsTextOpt(String resourcePath) {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        URL resourceUrl = classLoader.getResource(resourcePath);
        if (resourceUrl == null) {
            return Optional.empty();
        }
        try (InputStream resourceStream = resourceUrl.openStream()) {
            return Optional.of(IOUtils.toString(resourceStream, Charset.defaultCharset()));
        } catch (IOException ignored) {
            return Optional.empty();
        }
    }

    private CuResources() {
        // prohibit the creation of utility-class instance
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
