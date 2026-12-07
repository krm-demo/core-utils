package org.krmdemo.thtool.cu;

import lombok.extern.slf4j.Slf4j;
import ognl.MemberAccess;
import ognl.OgnlContext;
import org.thymeleaf.context.IContext;

import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thymeleaf's check of every method call in an expression, with its answer remembered.
 * <p>
 * Before OGNL calls a method, Thymeleaf 3.1 asks whether the method is forbidden for the type of its target
 * ({@code ExpressionUtils.isMemberForbidden}). The answer depends only on the type (or on the class itself, for a
 * static call) and on the name of the method, but Thymeleaf works it out again for every call, listing all methods
 * of the type with {@link Class#getDeclaredMethods()}. In a template that makes thousands of calls this check takes
 * about half of the time, and even more in a native binary.
 * <p>
 * This access remembers only the calls that were <b>allowed</b>. A forbidden call is never remembered: it goes to
 * Thymeleaf every time and fails there with Thymeleaf's own message, so the rules stay exactly Thymeleaf's. Calls on
 * the context object ({@link IContext}) and everything that is not a method are always passed to Thymeleaf.
 * <p>
 * {@link #install()} puts it in front of Thymeleaf's own access. If that cannot be done (another version of Thymeleaf,
 * or a native binary without the field registered), nothing changes: templates work as before, only slower.
 */
@Slf4j
public final class CuMemberAccess implements MemberAccess {

    /** the class of Thymeleaf that keeps its access for OGNL, and the field that keeps it */
    static final String EVALUATOR = "org.thymeleaf.standard.expression.OGNLVariableExpressionEvaluator";
    static final String FIELD = "MEMBER_ACCESS";

    /** the target of a call: a type and whether the call is static (the target is that class itself) */
    private record Allowed(Class<?> type, boolean classTarget, String name) {
    }

    private final MemberAccess thymeleaf;
    private final Set<Allowed> allowed = ConcurrentHashMap.newKeySet();

    CuMemberAccess(MemberAccess thymeleaf) {
        this.thymeleaf = thymeleaf;
    }

    /**
     * Puts this access in front of Thymeleaf's own one, once per JVM (or native binary).
     *
     * @return {@code true} if it is in place (now or before), {@code false} if templates keep Thymeleaf's access as it is
     */
    static synchronized boolean install() {
        try {
            Field field = Class.forName(EVALUATOR).getDeclaredField(FIELD);
            field.setAccessible(true);
            Object current = field.get(null);
            if (current instanceof CuMemberAccess) {
                return true;
            }
            if (!(current instanceof MemberAccess thymeleaf)) {
                log.debug("{}.{} is {}: the check of calls is not cached", EVALUATOR, FIELD, current);
                return false;
            }
            field.set(null, new CuMemberAccess(thymeleaf));
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            log.debug("the check of calls is not cached: {}", ex.toString());
            return false;
        }
    }

    @Override
    public boolean isAccessible(OgnlContext context, Object target, Member member, String propertyName) {
        if (!(member instanceof Method) || target == null || target instanceof IContext) {
            return thymeleaf.isAccessible(context, target, member, propertyName);
        }
        Allowed key = target instanceof Class<?> type
            ? new Allowed(type, true, member.getName())
            : new Allowed(target.getClass(), false, member.getName());
        if (allowed.contains(key)) {
            // what Thymeleaf checks for each member besides the name: only public members
            return Modifier.isPublic(member.getModifiers());
        }
        boolean accessible = thymeleaf.isAccessible(context, target, member, propertyName); // a forbidden call fails here
        if (accessible) {
            allowed.add(key);
        }
        return accessible;
    }

    @Override
    public Object setup(OgnlContext context, Object target, Member member, String propertyName) {
        return thymeleaf.setup(context, target, member, propertyName);
    }

    @Override
    public void restore(OgnlContext context, Object target, Member member, String propertyName, Object state) {
        thymeleaf.restore(context, target, member, propertyName, state);
    }
}
