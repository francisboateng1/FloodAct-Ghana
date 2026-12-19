package gh.floodact.ghana.integration;

import gh.floodact.ghana.core.AppConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Runs the user's reviewed SNAP graph and atomically promotes a verified GeoTIFF output. */
public final class SnapProcessor {
    private final AppConfig config;
    public SnapProcessor(AppConfig config) { this.config = config; }

    public Path process(Path input, Path output, Duration timeout) throws Exception {
        if (!config.snapConfigured()) throw new IllegalStateException("SNAP GPT is not configured. Set FLOODACT_SNAP_GPT and verify the graph path in floodact.properties.");
        if (input == null || !Files.isRegularFile(input)) throw new IllegalArgumentException("Input Sentinel-1 product does not exist: " + input);
        if (output == null) throw new IllegalArgumentException("Choose an output GeoTIFF path.");
        if (timeout == null || timeout.isZero() || timeout.isNegative()) throw new IllegalArgumentException("A positive SNAP timeout is required.");
        Path graph = Path.of(config.snapGraph());
        if (!Files.isRegularFile(graph)) throw new IllegalStateException("SNAP graph does not exist: " + graph);
        Path destination = output.toAbsolutePath().normalize();
        if (!destination.getFileName().toString().toLowerCase(java.util.Locale.ROOT).matches(".*\\.tiff?"))
            throw new IllegalArgumentException("SNAP output must use a .tif or .tiff extension.");
        Files.createDirectories(destination.getParent());
        validateSentinelZip(input);

        Path staged = destination.resolveSibling(destination.getFileName() + ".working-" + UUID.randomUUID() + ".tif");
        Path log = destination.resolveSibling(destination.getFileName() + ".snap.log");
        List<String> command = List.of(config.snapExecutable(), graph.toString(),
                "-Pinput=" + input.toAbsolutePath(), "-Poutput=" + staged);
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
            boolean finished;
            try { finished=process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS); }
            catch(InterruptedException interrupted){
                stopProcess(process);
                Thread.currentThread().interrupt();
                throw interrupted;
            }
            if (!finished) {
                stopProcess(process);
                throw new IllegalStateException("SNAP processing timed out after " + timeout + ". Inspect " + log);
            }
            if (process.exitValue() != 0) throw new IllegalStateException("SNAP GPT exited with code " + process.exitValue() + ". Inspect " + log);
            validateGeoTiff(staged);
            try {
                Files.move(staged, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                Files.move(staged, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return destination;
        } finally { Files.deleteIfExists(staged); }
    }

    private static void stopProcess(Process process){
        process.descendants().forEach(ProcessHandle::destroy);
        process.destroy();
        try{
            if(!process.waitFor(5,TimeUnit.SECONDS)){
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
                process.waitFor(5,TimeUnit.SECONDS);
            }
        }catch(InterruptedException interrupted){
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            Thread.currentThread().interrupt();
        }
    }

    private static void validateSentinelZip(Path input) throws Exception {
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(input.toFile())) {
            boolean manifest = zip.stream().anyMatch(entry -> !entry.isDirectory() && entry.getName().toLowerCase(java.util.Locale.ROOT).endsWith("manifest.safe"));
            if (!manifest) throw new IllegalArgumentException("The ZIP does not contain a Sentinel SAFE manifest. Select a downloaded Sentinel-1 SAFE product.");
        } catch (java.util.zip.ZipException ex) {
            throw new IllegalArgumentException("The Sentinel product ZIP is corrupt or incomplete.", ex);
        }
    }

    private static void validateGeoTiff(Path output) throws Exception {
        if (!Files.isRegularFile(output) || Files.size(output) < 8) throw new IllegalStateException("SNAP did not create the expected GeoTIFF output.");
        try (var in = Files.newInputStream(output)) {
            byte[] h = in.readNBytes(4);
            boolean little = h.length == 4 && h[0] == 'I' && h[1] == 'I' && h[2] == 42 && h[3] == 0;
            boolean big = h.length == 4 && h[0] == 'M' && h[1] == 'M' && h[2] == 0 && h[3] == 42;
            boolean bigTiffLittle = h.length == 4 && h[0] == 'I' && h[1] == 'I' && h[2] == 43 && h[3] == 0;
            boolean bigTiffBig = h.length == 4 && h[0] == 'M' && h[1] == 'M' && h[2] == 0 && h[3] == 43;
            if (!(little || big || bigTiffLittle || bigTiffBig)) throw new IllegalStateException("SNAP output is not a recognized TIFF/BigTIFF file.");
        }
    }
}
