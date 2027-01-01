package dev.ntfyrestore.module;

import android.app.Service;
import android.content.ComponentName;
import android.content.Intent;
import android.util.Log;
import java.lang.reflect.Method;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

/** Only modifies the arguments at the receiver of ntfy's own restart requests. */
public final class ModuleEntry extends XposedModule {
    private static final String TAG = "NtfyRestore";
    private final RestorePolicy policy = new RestorePolicy();
    private volatile String process;
    private boolean installed;

    @Override public void onModuleLoaded(XposedModuleInterface.ModuleLoadedParam p) {
        if (!p.isSystemServer()) process = p.getProcessName();
    }

    @Override public synchronized void onPackageReady(XposedModuleInterface.PackageReadyParam p) {
        if (installed || !RestorePolicy.inScope(p.getPackageName(), process, p.isFirstPackage())) return;
        try {
            Class<?> type = p.getClassLoader().loadClass(RestorePolicy.SERVICE);
            Method m = RestorePolicy.findCommand(type, Service.class, Intent.class);
            if (m == null) {
                report(Log.WARN, "code=NR01 skip=signature"); return;
            }
            hook(m).setId("ntfy_restore_command")
                    .setExceptionMode(XposedInterface.ExceptionMode.DEFAULT)
                    .intercept(this::intercept);
            installed = true;
            report(Log.INFO, "event=installed target=SubscriberService.onStartCommand");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            report(Log.WARN, "code=NR02 skip=install type=" + e.getClass().getSimpleName());
        }
    }

    private Object intercept(XposedInterface.Chain chain) throws Throwable {
        Object[] replacement = null;
        try {
            replacement = prepare(chain);
        } catch (Exception | LinkageError e) {
            report(Log.WARN, "code=NR04 fallback=original type=" + e.getClass().getSimpleName());
        }
        // Never catch or retry exceptions thrown by ntfy or the next interceptor.
        return replacement == null ? chain.proceed() : chain.proceed(replacement);
    }

    private Object[] prepare(XposedInterface.Chain chain) {
        Object target = chain.getThisObject();
        if (!(target instanceof Service) || !RestorePolicy.SERVICE.equals(target.getClass().getName())
                || chain.getArgs().size() != 3) return null;
        Service service = (Service) target;
        if (!RestorePolicy.APP.equals(service.getPackageName())) return null;
        Object arg = chain.getArg(0);
        if (arg != null && !(arg instanceof Intent)) return null;
        Intent input = (Intent) arg;
        String action = input == null ? null : input.getAction();
        boolean exact = false;
        if (input != null && action == null) {
            ComponentName c = input.getComponent();
            // The tested onTaskRemoved creates an explicit self-targeted,
            // package-restricted Intent. Never inspect extras or notification data.
            exact = c != null && RestorePolicy.isTaskRestart(c.getPackageName(), c.getClassName(),
                    input.getPackage(), input.getData() != null || input.getType() != null
                    || input.getCategories() != null || input.getSelector() != null
                    || input.getClipData() != null);
        }
        RestorePolicy.Decision decision = policy.decide(input == null, action, exact);
        if (decision == RestorePolicy.Decision.PASS) return null;
        Intent next = input == null
                ? new Intent().setClassName(RestorePolicy.APP, RestorePolicy.SERVICE)
                             .setPackage(RestorePolicy.APP)
                : new Intent(input);
        Object[] copy = chain.getArgs().toArray();
        copy[0] = next.setAction(RestorePolicy.START);
        report(Log.INFO, decision == RestorePolicy.Decision.STICKY
                ? "event=restore reason=null_intent" : "event=restore reason=missing_action");
        return copy;
    }

    private void report(int priority, String message) {
        try { log(priority, TAG, message); } catch (RuntimeException | LinkageError ignored) { }
        try { Log.println(priority, TAG, message); } catch (RuntimeException | LinkageError ignored) { }
    }
}
