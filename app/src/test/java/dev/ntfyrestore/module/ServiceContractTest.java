package dev.ntfyrestore.module;

import java.lang.reflect.Method;
import org.junit.Test;
import static org.junit.Assert.*;

public class ServiceContractTest {
    static class Base {}
    static class Message {}
    static class Compatible extends Base {
        public int onStartCommand(Message intent, int flags, int id) { return 1; }
    }
    static class ChangedInternals extends Base {
        private int unused;
        public int onStartCommand(Message intent, int flags, int id) { return ++unused; }
        public void onStartCommand(String unrelated) {}
    }
    static class Inherited extends Compatible {}
    static class Unrelated {
        public int onStartCommand(Message intent, int flags, int id) { return 1; }
    }
    static class ChangedArguments extends Base {
        public int onStartCommand(Message intent, long flags, int id) { return 1; }
    }
    static class ChangedReturn extends Base {
        public boolean onStartCommand(Message intent, int flags, int id) { return true; }
    }
    static class StaticMethod extends Base {
        public static int onStartCommand(Message intent, int flags, int id) { return 1; }
    }
    static class PrivateMethod extends Base {
        private int onStartCommand(Message intent, int flags, int id) { return 1; }
    }
    abstract static class AbstractService extends Base {
        public abstract int onStartCommand(Message intent, int flags, int id);
    }

    private static Method match(Class<?> type) {
        return RestorePolicy.findCommand(type, Base.class, Message.class);
    }

    @Test public void compatibleWithoutPackageMetadata() {
        assertEquals(Compatible.class, match(Compatible.class).getDeclaringClass());
    }
    @Test public void changedInternalsAndOverloads() {
        assertArrayEquals(new Class<?>[]{Message.class, int.class, int.class},
                match(ChangedInternals.class).getParameterTypes());
    }
    @Test public void skipPlatformClass() {
        assertNull(RestorePolicy.findCommand(Compatible.class, Compatible.class, Message.class));
    }
    @Test public void skipInherited() { assertNull(match(Inherited.class)); }
    @Test public void skipOtherClass() { assertNull(match(Unrelated.class)); }
    @Test public void skipChangedArguments() { assertNull(match(ChangedArguments.class)); }
    @Test public void skipChangedReturn() { assertNull(match(ChangedReturn.class)); }
    @Test public void skipStatic() { assertNull(match(StaticMethod.class)); }
    @Test public void skipPrivate() { assertNull(match(PrivateMethod.class)); }
    @Test public void skipAbstract() { assertNull(match(AbstractService.class)); }
}
