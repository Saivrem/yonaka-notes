package org.dustyroom.notes.support;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Isolate the child's profile and temporary TIFFs inside this invocation's workspace. */
public final class TestJvm implements AutoCloseable {
    private final Process process;
    private final Path output;

    public TestJvm(Path profile, Class<?> main, int heap, String... arguments) throws IOException {
        output = profile.resolve(main.getSimpleName() + ".log");
        ProcessBuilder builder = new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(),
                "-Xmx" + heap + "m", "-XX:+UseG1GC", "--enable-native-access=ALL-UNNAMED", "-Djava.awt.headless=true",
                "-Duser.home=" + profile, "-Djava.io.tmpdir=" + profile, "-Djava.util.prefs.userRoot=" + profile,
                main.getName());
        builder.command().addAll(List.of(arguments));
        builder.environment().put("CLASSPATH", System.getProperty("yonaka.testClasspath", System.getProperty("java.class.path")));
        process = builder.directory(profile.toFile()).redirectErrorStream(true).redirectOutput(output.toFile()).start();
    }

    public void awaitBlocked(Path ready) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (!Files.exists(ready)) {
            if (process.waitFor(20, TimeUnit.MILLISECONDS)) {
                fail("Child exited before publication. " + Files.readString(output));
            }
            assertTrue(System.nanoTime() < deadline, "Child did not reach publication");
        }
        assertFalse(process.waitFor(500, TimeUnit.MILLISECONDS), "Writer passed the held directory lock");
    }

    public void assertSucceeded() throws IOException, InterruptedException {
        assertTrue(process.waitFor(45, TimeUnit.SECONDS), "Timed out waiting for the child JVM");
        assertEquals(0, process.exitValue(), Files.readString(output));
    }

    @Override
    public void close() throws InterruptedException {
        if (process.isAlive()) {
            process.destroyForcibly().waitFor();
        }
    }
}
