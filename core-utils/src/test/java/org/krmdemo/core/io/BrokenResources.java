package org.krmdemo.core.io;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.util.function.Supplier;

/**
 * Test helper: a resource that is found on the classpath but cannot be read,
 * to check how the code reports an {@link IOException} while reading a resource.
 */
final class BrokenResources {

    /** The resource path that the class loader of {@link #withBrokenResource(Supplier)} cannot read. */
    static final String BROKEN = "broken/resource.txt";

    /**
     * @return a URL whose connection always fails with {@link IOException}
     */
    static URL brokenUrl() {
        try {
            return URL.of(URI.create("broken:/" + BROKEN), new URLStreamHandler() {
                @Override
                protected URLConnection openConnection(URL url) throws IOException {
                    throw new IOException("cannot open " + url);
                }
            });
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * Runs {@code action} with a context class loader that finds {@link #BROKEN} but cannot read it.
     */
    static <T> T withBrokenResource(Supplier<T> action) {
        Thread thread = Thread.currentThread();
        ClassLoader original = thread.getContextClassLoader();
        thread.setContextClassLoader(new ClassLoader(original) {
            @Override
            public URL getResource(String name) {
                return BROKEN.equals(name) ? brokenUrl() : super.getResource(name);
            }
        });
        try {
            return action.get();
        } finally {
            thread.setContextClassLoader(original);
        }
    }

    private BrokenResources() {
    }
}
