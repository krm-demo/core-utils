package org.krmdemo.thtool.cu;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A mistake in a {@code cu} expression, with a message written for the template author and the
 * {@link #token() name} to point at in the template line (th-tool underlines it).
 */
public class CuException extends RuntimeException {

    private final String token;

    /**
     * @param token   the wrong name in the expression, or {@code null}
     * @param message the message for the template author
     * @param cause   the original exception, or {@code null}
     */
    public CuException(String token, String message, Throwable cause) {
        super(message, cause);
        this.token = token;
    }

    /**
     * @return the name in the expression that is wrong (to underline it in the template), or {@code null}
     */
    public String token() {
        return token;
    }

    // --------------------------------------------------------------------------------------------

    static CuException unknownName(CuScope scope, String name, boolean call) {
        List<String> similar = CuRegistry.suggest(name, scope.cuNames());
        String hint = similar.isEmpty() ? ""
            : " - did you mean " + similar.stream().map(s -> scope.cuPath() + "." + s + (call ? "(...)" : ""))
                .collect(Collectors.joining(" or ")) + "?";
        return new CuException(name, scope.cuPath() + " has no '" + name + "'" + hint
            + (hint.isEmpty() ? " (th-tool eval cu.help lists everything)" : ""), null);
    }

    static CuException badArguments(CuScope scope, String name, Object[] args, Collection<Method> candidates) {
        String given = Arrays.stream(args)
            .map(a -> a == null ? "null" : a.getClass().getSimpleName())
            .collect(Collectors.joining(", "));
        String known = candidates.stream()
            .map(m -> "      " + CuRegistry.where(m) + CuRegistry.signature(m))
            .collect(Collectors.joining("\n"));
        return new CuException(name, scope.cuPath() + "." + name + "(" + given + ") matches no method; there are:\n"
            + known, null);
    }

    static CuException failed(Method method, Throwable cause) {
        return failed(CuRegistry.where(method) + CuRegistry.signature(method), method.getName(), cause);
    }

    static CuException failed(String what, String token, Throwable cause) {
        String reason = cause.getClass().getSimpleName() + (cause.getMessage() == null ? "" : ": " + cause.getMessage());
        return new CuException(token, what + " failed with " + reason, cause);
    }
}
