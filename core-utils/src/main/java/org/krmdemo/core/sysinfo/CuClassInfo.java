package org.krmdemo.core.sysinfo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import java.net.URL;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.Optional;

import static org.krmdemo.core.dump.DumpUtils.dumpAsJsonTxt;

@JsonPropertyOrder(alphabetic = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record CuClassInfo(
    @JsonIgnore Class<?> clazz
) {
    public CuClassInfo {
        Objects.requireNonNull(clazz);
    }
    Module module() {
        return clazz.getModule();
    }
    Optional<ClassLoader> classLoader() {
        return Optional.ofNullable(clazz.getClassLoader());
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
    public String getClassLoaderName() {
        return classLoader().map(ClassLoader::getName).orElse("<< bootstrap >>");
    }
    public String getModuleName() {
        return module().isNamed() ? module().getName() : "<< ALL-UNNAMED >>";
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
