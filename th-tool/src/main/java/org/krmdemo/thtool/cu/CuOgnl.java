package org.krmdemo.thtool.cu;

import ognl.MethodAccessor;
import ognl.MethodFailedException;
import ognl.ObjectMethodAccessor;
import ognl.ObjectPropertyAccessor;
import ognl.OgnlContext;
import ognl.OgnlException;
import ognl.OgnlRuntime;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Connects {@link CuScope} to OGNL, the expression language of plain Thymeleaf (th-tool), so that
 * {@code ${cu.anyMethod(...)}} calls a registered static method and {@code ${cu.Namespace}} finds a namespace.
 * <p>
 * The methods of the scope object itself come first, then the registered utility methods; all of them go to
 * {@link OgnlRuntime#callAppropriateMethod}, so overloads, varargs and argument conversion work exactly as for
 * any other method call in a template, and Thymeleaf's access rules are applied to the {@code cu} object.
 * Every failure carries a {@link CuException} that names the wrong part of the expression.
 */
public final class CuOgnl {

    private static boolean installed;

    private CuOgnl() {
    }

    /**
     * Registers the accessors for {@link CuScope} classes in OGNL (OGNL keeps them globally, per JVM).
     * The concrete classes are registered too, because OGNL caches the accessor it found for a class.
     *
     * @param scopeClasses the classes of scope objects besides {@link CuNamespace}
     */
    @SafeVarargs
    public static synchronized void install(Class<? extends CuScope>... scopeClasses) {
        if (!installed) {
            install(CuScope.class);
            install(CuNamespace.class);
            CuMemberAccess.install();  // Thymeleaf's check of every call, remembered (see there)
            installed = true;
        }
        for (Class<? extends CuScope> scopeClass : scopeClasses) {
            install(scopeClass);
        }
    }

    private static void install(Class<?> scopeClass) {
        OgnlRuntime.setMethodAccessor(scopeClass, METHODS);
        OgnlRuntime.setPropertyAccessor(scopeClass, PROPERTIES);
    }

    private static final Methods METHODS = new Methods();
    private static final Properties PROPERTIES = new Properties();

    static final class Methods implements MethodAccessor {

        private final ObjectMethodAccessor plain = new ObjectMethodAccessor();

        @Override
        public Object callStaticMethod(OgnlContext context, Class<?> targetClass, String methodName, Object[] args)
            throws MethodFailedException {
            return plain.callStaticMethod(context, targetClass, methodName, args);
        }

        @Override
        public Object callMethod(OgnlContext context, Object target, String methodName, Object[] args)
            throws MethodFailedException {
            CuScope scope = (CuScope) target;
            List<Method> candidates = new ArrayList<>();
            List<Method> own = OgnlRuntime.getMethods(target.getClass(), methodName, false);
            if (own != null) {
                candidates.addAll(own);
            }
            candidates.addAll(scope.cuMethods(methodName));
            if (candidates.isEmpty()) {
                throw new MethodFailedException(target, methodName, CuException.unknownName(scope, methodName, true));
            }
            try {
                // a static method ignores the target, an own method of the scope gets it
                return OgnlRuntime.callAppropriateMethod(context, target, target, methodName, null, candidates, args);
            } catch (MethodFailedException ex) {
                Throwable reason = ex.getReason() == null ? ex : ex.getReason();
                if (reason instanceof NoSuchMethodException) {
                    throw new MethodFailedException(target, methodName,
                        CuException.badArguments(scope, methodName, args, candidates));
                }
                throw new MethodFailedException(target, methodName, candidates.size() == 1
                    ? CuException.failed(candidates.get(0), reason)
                    : CuException.failed(scope.cuPath() + "." + methodName + "(...)", methodName, reason));
            }
        }
    }

    static final class Properties extends ObjectPropertyAccessor {

        @Override
        public Object getPossibleProperty(OgnlContext context, Object target, String name) throws OgnlException {
            Object result = super.getPossibleProperty(context, target, name);
            if (result != OgnlRuntime.NotFound) {
                return result;
            }
            result = ((CuScope) target).cuProperty(name);
            return result == CuScope.NOT_FOUND ? OgnlRuntime.NotFound : result;
        }

        @Override
        public Object getProperty(OgnlContext context, Object target, Object name) throws OgnlException {
            Object result = getPossibleProperty(context, target, name.toString());
            if (result == OgnlRuntime.NotFound) {
                CuException ex = CuException.unknownName((CuScope) target, name.toString(), false);
                throw new OgnlException(ex.getMessage(), ex);
            }
            return result;
        }
    }
}
