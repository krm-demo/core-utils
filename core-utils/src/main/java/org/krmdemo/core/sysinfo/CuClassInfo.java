package org.krmdemo.core.sysinfo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import java.net.URL;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.Optional;

import static org.krmdemo.core.dump.DumpUtils.dumpAsJsonTxt;

/**
 * Where a class comes from: its name, the location of its {@code .class} file and the {@link JarFileInfo jar}
 * it is packed in, with the Maven projects of that jar.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@JsonPropertyOrder(alphabetic = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record CuClassInfo(
    @JsonIgnore Class<?> clazz
) {
    public CuClassInfo {
        Objects.requireNonNull(clazz);
    }
    public String getClassName() {
        return clazz.getName();
    }
    public String getSimpleName() {
        return clazz.getSimpleName();
    }
    public URL getClassLocation() {
        return clazz.getResource(getSimpleName() + ".class");
    }

    /**
     * @return the jar file this class was loaded from, or {@code null} if it was not loaded from a jar
     *     (a directory of classes, the runtime image of the JDK)
     */
    public JarFileInfo getJarFileInfo() {
        try {
            URL classLocation = clazz.getProtectionDomain().getCodeSource().getLocation();
            return JarFileInfo.read(Paths.get(classLocation.toURI()));
        } catch (Exception notFromJar) {
            return null;
        }
    }

    @Override
    public String toString() {
        return dumpAsJsonTxt(this);
    }
}
