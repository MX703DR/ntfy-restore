package dev.ntfyrestore.module;

import static org.junit.Assert.*;
import static dev.ntfyrestore.module.RestorePolicy.*;
import static dev.ntfyrestore.module.RestorePolicy.Decision.*;
import org.junit.Test;

public class RestorePolicyTest {
    private final RestorePolicy p = new RestorePolicy();
    @Test public void correctApp() { assertTrue(inScope(APP,APP,true)); }
    @Test public void otherApp() { assertFalse(inScope("android",APP,true)); }
    @Test public void secondaryProcess() { assertFalse(inScope(APP,APP+":other",true)); }
    @Test public void secondaryPackage() { assertFalse(inScope(APP,APP,false)); }
    @Test public void unknownProcess() { assertFalse(inScope(APP,null,true)); }
    @Test public void sticky() { assertEquals(STICKY,p.decide(true,null,false)); }
    @Test public void taskRemoval() {
        assertTrue(isTaskRestart(APP,SERVICE,APP,false));
        assertEquals(TASK,p.decide(false,null,true));
    }
    @Test public void unrelatedComponent() { assertFalse(isTaskRestart(APP,"other",APP,false)); }
    @Test public void otherPackage() { assertFalse(isTaskRestart("other",SERVICE,APP,false)); }
    @Test public void packageMissing() { assertFalse(isTaskRestart(APP,SERVICE,null,false)); }
    @Test public void intentWithData() { assertFalse(isTaskRestart(APP,SERVICE,APP,true)); }
    @Test public void implicit() { assertEquals(PASS,p.decide(false,null,false)); }
    @Test public void start() { assertEquals(PASS,p.decide(false,START,true)); }
    @Test public void unknownAction() { assertEquals(PASS,p.decide(false,"FUTURE",true)); }
    @Test public void emptyAction() { assertEquals(PASS,p.decide(false,"",true)); }
    @Test public void stop() {
        assertEquals(PASS,p.decide(false,STOP,true));
        assertEquals(PASS,p.decide(false,null,true));
        assertEquals(PASS,p.decide(true,null,false));
    }
    @Test public void explicitStartResetsStop() {
        p.decide(false,STOP,true); p.decide(false,START,false);
        assertEquals(TASK,p.decide(false,null,true));
    }
}
