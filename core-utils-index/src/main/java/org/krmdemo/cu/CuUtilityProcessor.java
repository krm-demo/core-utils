package org.krmdemo.cu;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.NestingKind;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Writes {@value CuIndex#RESOURCE} from the classes annotated with {@link CuUtility}.
 * <p>
 * Registered in {@code META-INF/services/javax.annotation.processing.Processor}, and declared to Gradle as an
 * <i>aggregating</i> processor, so incremental compilation keeps working. The index is sorted by class name,
 * so the same sources always give the same bytes.
 */
@SupportedAnnotationTypes(CuUtilityProcessor.ANNOTATION)
public class CuUtilityProcessor extends AbstractProcessor {

    static final String ANNOTATION = "org.krmdemo.cu.CuUtility";

    private final Map<String, String> lines = new TreeMap<>();
    private final List<Element> origins = new ArrayList<>();

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        for (TypeElement annotation : annotations) {
            for (Element element : round.getElementsAnnotatedWith(annotation)) {
                index(element);
            }
        }
        if (round.processingOver() && !lines.isEmpty()) {
            write();
        }
        return true;
    }

    private void index(Element element) {
        if (element.getKind() != ElementKind.CLASS) {
            error(element, "@CuUtility is for classes with public static methods");
            return;
        }
        TypeElement type = (TypeElement) element;
        if (!type.getModifiers().contains(Modifier.PUBLIC)
            || (type.getNestingKind() == NestingKind.MEMBER && !type.getModifiers().contains(Modifier.STATIC))) {
            error(element, "a @CuUtility class must be public (and static when nested)");
            return;
        }
        CuUtility cu = type.getAnnotation(CuUtility.class);
        String className = processingEnv.getElementUtils().getBinaryName(type).toString();
        String namespace = cu.value().isEmpty() ? type.getSimpleName().toString() : cu.value();
        if (!CuIndex.isName(namespace)) {
            error(element, "'" + namespace + "' is not a valid namespace name for cu");
            return;
        }
        boolean hasStatics = type.getEnclosedElements().stream()
            .filter(e -> e instanceof ExecutableElement && e.getKind() == ElementKind.METHOD)
            .anyMatch(e -> e.getModifiers().containsAll(Set.of(Modifier.PUBLIC, Modifier.STATIC)));
        if (!hasStatics) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.WARNING,
                "@CuUtility class has no public static methods, so cu gets nothing from it", element);
        }
        lines.put(className, new CuIndex.Entry(className, namespace, cu.flat(), "").toLine());
        origins.add(element);
    }

    private void write() {
        try {
            FileObject file = processingEnv.getFiler().createResource(
                StandardLocation.CLASS_OUTPUT, "", CuIndex.RESOURCE, origins.toArray(Element[]::new));
            try (Writer out = new java.io.OutputStreamWriter(file.openOutputStream(), StandardCharsets.UTF_8)) {
                out.write("# utility classes for the template variable 'cu', written by " + getClass().getName() + "\n");
                for (String line : lines.values()) {
                    out.write(line);
                    out.write('\n');
                }
            }
        } catch (IOException ex) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                "cannot write " + CuIndex.RESOURCE + ": " + ex.getMessage());
        }
    }

    private void error(Element element, String message) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, element);
    }
}
