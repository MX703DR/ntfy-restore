package dev.ntfyrestore.module;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** State is scoped to one ntfy process. Nothing is persisted outside the process. */
final class RestorePolicy {
    static final String APP = "io.heckel.ntfy";
    static final String SERVICE = APP + ".service.SubscriberService";
    static final String START = "START";
    static final String STOP = "STOP";
    enum Decision { PASS, STICKY, TASK }
    private boolean explicitlyStopped;

    static boolean inScope(String pkg, String process, boolean first) {
        return first && APP.equals(pkg) && APP.equals(process);
    }

    // Match the actual service method. Never hook an inherited platform method.
    static Method findCommand(Class<?> service, Class<?> base, Class<?> intent) {
        if (service == base || !base.isAssignableFrom(service)
                || Modifier.isAbstract(service.getModifiers())) return null;
        try {
            Method method = service.getDeclaredMethod("onStartCommand", intent, int.class, int.class);
            int flags = method.getModifiers();
            return method.getReturnType() == int.class && Modifier.isPublic(flags)
                    && !Modifier.isStatic(flags) && !Modifier.isAbstract(flags)
                    ? method : null;
        } catch (NoSuchMethodException missing) {
            return null;
        }
    }

    static boolean isTaskRestart(String componentPackage, String componentName,
                                 String restrictedPackage, boolean hasPayload) {
        return APP.equals(componentPackage) && SERVICE.equals(componentName)
                && APP.equals(restrictedPackage) && !hasPayload;
    }

    // The system calls onStartCommand on the main thread. A delayed PendingIntent
    // must not undo a recent STOP in this process. A real START resets that guard.
    synchronized Decision decide(boolean nullIntent, String action, boolean exactRestart) {
        if (action != null) {
            if (STOP.equals(action)) explicitlyStopped = true;
            if (START.equals(action)) explicitlyStopped = false;
            return Decision.PASS;
        }
        if (explicitlyStopped) return Decision.PASS;
        if (nullIntent) return Decision.STICKY;
        return exactRestart ? Decision.TASK : Decision.PASS;
    }
}
