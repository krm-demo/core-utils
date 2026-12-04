package org.krmdemo.cu;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.NestingKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Writes {@value CuIndex#RESOURCE} from the {@link CU @CU} annotations of the sources being compiled.
 * <p>
 * Registered in {@code META-INF/services/javax.annotation.processing.Processor}, and declared to Gradle as an
 * <i>aggregating</i> processor, so incremental compilation keeps working. Annotated classes come first in the
 * index, then the {@link CU#include() included} ones; each part is sorted by class name, so the same sources
 * always give the same bytes. Every mistake is a compile error at the annotation, not a surprise in a template.
 */
@SupportedAnnotationTypes(CuProcessor.ANNOTATION)
public class CuProcessor extends AbstractProcessor {

    static final String ANNOTATION = "org.krmdemo.cu.CU";

    private final Map<String, String> annotated = new TreeMap<>();
    private final Map<String, String> included = new TreeMap<>();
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
        if (round.processingOver() && !(annotated.isEmpty() && included.isEmpty())) {
            write();
        }
        return true;
    }

    private void index(Element element) {
        CU cu = element.getAnnotation(CU.class);
        List<TypeElement> includes = includes(element);
        origins.add(element);
        for (TypeElement type : includes) {
            String className = binaryName(type);
            included.putIfAbsent(className, new CuIndex.Entry(className, CuIndex.namespaceOf(className), false, "").toLine());
        }
        if (element.getKind() == ElementKind.PACKAGE) {
            if (includes.isEmpty()) {
                error(element, "@CU on a package registers nothing: list the classes in @CU(include = {...})");
            }
            return;
        }
        if (element.getKind() != ElementKind.CLASS) {
            error(element, "@CU is for classes with public static methods (or a package with @CU(include = ...))");
            return;
        }
        TypeElement type = (TypeElement) element;
        boolean hasStatics = type.getEnclosedElements().stream()
            .filter(e -> e instanceof ExecutableElement && e.getKind() == ElementKind.METHOD)
            .anyMatch(e -> e.getModifiers().containsAll(Set.of(Modifier.PUBLIC, Modifier.STATIC)));
        if (!hasStatics && !includes.isEmpty() && cu.value().isEmpty()) {
            return; // a holder of @CU(include = ...) only
        }
        if (!type.getModifiers().contains(Modifier.PUBLIC)
            || (type.getNestingKind() == NestingKind.MEMBER && !type.getModifiers().contains(Modifier.STATIC))) {
            error(element, "a @CU class must be public (and static when nested), otherwise templates cannot call it");
            return;
        }
        String namespace = cu.value().isEmpty() ? CuIndex.namespaceOf(binaryName(type)) : cu.value();
        if (!CuIndex.isName(namespace)) {
            error(element, "@CU(\"" + namespace + "\"): a namespace must be a Java identifier, like \"text\" or \"TextUtils\"");
            return;
        }
        if (!hasStatics) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.WARNING,
                "@CU class has no public static methods, so cu gets nothing from it", element);
        }
        String className = binaryName(type);
        annotated.put(className, new CuIndex.Entry(className, namespace, cu.flat(), "").toLine());
    }

    private List<TypeElement> includes(Element element) {
        List<TypeElement> types = new ArrayList<>();
        for (AnnotationMirror mirror : element.getAnnotationMirrors()) {
            if (!((TypeElement) mirror.getAnnotationType().asElement()).getQualifiedName().contentEquals(ANNOTATION)) {
                continue;
            }
            mirror.getElementValues().forEach((key, value) -> {
                if (key.getSimpleName().contentEquals("include")) {
                    for (Object item : (List<?>) value.getValue()) {
                        TypeMirror mirrorType = (TypeMirror) ((AnnotationValue) item).getValue();
                        types.add((TypeElement) ((DeclaredType) mirrorType).asElement());
                    }
                }
            });
        }
        return types;
    }

    private String binaryName(TypeElement type) {
        return processingEnv.getElementUtils().getBinaryName(type).toString();
    }

    private void write() {
        try {
            FileObject file = processingEnv.getFiler().createResource(
                StandardLocation.CLASS_OUTPUT, "", CuIndex.RESOURCE, origins.toArray(Element[]::new));
            try (Writer out = new OutputStreamWriter(file.openOutputStream(), StandardCharsets.UTF_8)) {
                out.write("# utility classes for the template variable 'cu', written by " + getClass().getName() + "\n");
                for (String line : annotated.values()) {
                    out.write(line + "\n");
                }
                for (Map.Entry<String, String> entry : included.entrySet()) {
                    if (!annotated.containsKey(entry.getKey())) {
                        out.write(entry.getValue() + "\n");
                    }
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
