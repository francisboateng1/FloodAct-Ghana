package gh.floodact.ghana.integration;

import gh.floodact.ghana.core.AppConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Creates SAR low-backscatter candidate masks. These are exploratory candidates, never flood confirmation. */
public final class GdalCandidateAnalyzer {
    private final AppConfig config;
    public GdalCandidateAnalyzer(AppConfig config) { this.config = config; }

    public Path createCandidateMask(Path calibratedDbRaster, Path permanentWaterMask, Path slopeRaster,
                                    Path output, double thresholdDb, double maxSlopeDegrees,
                                    int inputBand, Duration timeout) throws Exception {
        if (!Files.isRegularFile(calibratedDbRaster)) throw new IllegalArgumentException("Calibrated dB raster does not exist.");
        if (thresholdDb < -35 || thresholdDb > 0) throw new IllegalArgumentException("Threshold must be between -35 dB and 0 dB.");
        if (maxSlopeDegrees < 0 || maxSlopeDegrees > 60) throw new IllegalArgumentException("Maximum slope must be between 0 and 60 degrees.");
        if (inputBand < 1) throw new IllegalArgumentException("Raster band must be 1 or greater.");
        if (permanentWaterMask != null && !Files.isRegularFile(permanentWaterMask)) throw new IllegalArgumentException("Permanent-water reference raster does not exist.");
        if (slopeRaster != null && !Files.isRegularFile(slopeRaster)) throw new IllegalArgumentException("Slope raster does not exist.");
        if (timeout == null || timeout.isZero() || timeout.isNegative()) throw new IllegalArgumentException("A positive GDAL timeout is required.");
        if(output==null)throw new IllegalArgumentException("Choose an output file.");
        Path destination = output.toAbsolutePath().normalize();
        if(destination.getParent()!=null)Files.createDirectories(destination.getParent());
        Path staged = destination.resolveSibling(destination.getFileName() + ".working-" + java.util.UUID.randomUUID() + ".tif");
        List<String> command = new ArrayList<>(List.of(config.gdalCalc(), "-A", calibratedDbRaster.toAbsolutePath().toString(),
                "--A_band=" + inputBand));
        String condition = "(A < " + thresholdDb + ")";
        if (permanentWaterMask != null) {
            command.addAll(List.of("-B", permanentWaterMask.toAbsolutePath().toString()));
            condition = "(" + condition + " & (B == 0))";
        }
        if (slopeRaster != null) {
            command.addAll(List.of("-C", slopeRaster.toAbsolutePath().toString()));
            condition = "(" + condition + " & (C <= " + maxSlopeDegrees + "))";
        }
        // Non-candidate pixels are NoData, not class 0, so polygonization emits only value 1 areas.
        String calc = "numpy.where(" + condition + ", 1, 255)";
        command.addAll(List.of("--outfile=" + staged, "--calc=" + calc, "--type=Byte",
                "--NoDataValue=255", "--overwrite", "--extent=fail", "--projectionCheck", "--co=COMPRESS=LZW", "--quiet"));
        try {
            run(command, timeout, destination.resolveSibling(destination.getFileName() + ".gdal.log"));
            if (!Files.isRegularFile(staged) || Files.size(staged) == 0) throw new IllegalStateException("GDAL did not create a candidate mask.");
            promote(staged, destination);
            return destination;
        } finally { Files.deleteIfExists(staged); }
    }

    public Path polygonize(Path mask, Path geopackage, Duration timeout) throws Exception {
        if (!Files.isRegularFile(mask)) throw new IllegalArgumentException("Candidate mask does not exist.");
        if (timeout == null || timeout.isZero() || timeout.isNegative()) throw new IllegalArgumentException("A positive GDAL timeout is required.");
        if(geopackage==null)throw new IllegalArgumentException("Choose a GeoPackage output file.");
        Path destination = geopackage.toAbsolutePath().normalize();
        if(destination.getParent()!=null)Files.createDirectories(destination.getParent());
        Path staged = destination.resolveSibling(destination.getFileName() + ".working-" + java.util.UUID.randomUUID() + ".gpkg");
        // Staging uses a fresh unique path, so we do not depend on GDAL 3.8+'s -overwrite option.
        List<String> command = List.of(config.gdalPolygonize(), "-8", mask.toAbsolutePath().toString(), "-f", "GPKG",
                staged.toString(), "candidate_areas", "DN");
        try {
            run(command, timeout, destination.resolveSibling(destination.getFileName() + ".gdal.log"));
            if (!Files.isRegularFile(staged) || Files.size(staged) == 0) throw new IllegalStateException("GDAL did not create a GeoPackage.");
            try (var in = Files.newInputStream(staged)) {
                byte[] header = in.readNBytes(16);
                if (!new String(header, java.nio.charset.StandardCharsets.US_ASCII).startsWith("SQLite format 3"))
                    throw new IllegalStateException("Polygon output is not a valid SQLite/GeoPackage file.");
            }
            promote(staged, destination);
            return destination;
        } finally { Files.deleteIfExists(staged); }
    }

    private static void promote(Path staged, Path destination) throws Exception {
        try { Files.move(staged, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE); }
        catch (java.nio.file.AtomicMoveNotSupportedException ex) { Files.move(staged, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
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

    private static void run(List<String> command, Duration timeout, Path log) throws Exception {
        List<String> executableCommand = new ArrayList<>(command);
        String executable = executableCommand.get(0).toLowerCase(java.util.Locale.ROOT);
        if(System.getProperty("os.name","").toLowerCase(java.util.Locale.ROOT).contains("win") && executable.endsWith(".py")){
            executableCommand.add(0, "python");
        }
        Process process = new ProcessBuilder(executableCommand).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        boolean finished;
        try{finished=process.waitFor(timeout.toMillis(),TimeUnit.MILLISECONDS);}
        catch(InterruptedException interrupted){
            stopProcess(process);
            Thread.currentThread().interrupt();
            throw interrupted;
        }
        if (!finished) {
            stopProcess(process);
            throw new IllegalStateException("GDAL operation timed out. Inspect " + log);
        }
        if (process.exitValue() != 0) throw new IllegalStateException("GDAL exited with code " + process.exitValue() + ". Inspect " + log);
    }
}
