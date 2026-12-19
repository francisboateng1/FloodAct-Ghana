package gh.floodact.ghana.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import gh.floodact.ghana.core.AppConfig;
import gh.floodact.ghana.domain.SatelliteProduct;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Copernicus Data Space OData catalogue and authenticated Sentinel product downloader. */
public final class CopernicusClient {
    private static final String TOKEN_URL = "https://identity.dataspace.copernicus.eu/auth/realms/CDSE/protocol/openid-connect/token";
    private static final String ODATA_URL = "https://catalogue.dataspace.copernicus.eu/odata/v1";
    private static final String CATALOGUE_URL = ODATA_URL + "/Products";
    private static final String DOWNLOAD_URL = "https://download.dataspace.copernicus.eu/odata/v1/Products";
    private static final String GHANA_POLYGON = "POLYGON((-3.6 4.5,1.5 4.5,1.5 11.5,-3.6 11.5,-3.6 4.5))";
    private final AppConfig config;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(25))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private final ObjectMapper json = new ObjectMapper();
    private volatile String accessToken;
    private volatile long tokenExpiresAt;

    public CopernicusClient(AppConfig config) { this.config = config; }

    /** Public catalogue search scoped to Ghana's approximate bounding box. */
    public List<SatelliteProduct> searchSentinel1(LocalDate from, LocalDate to) throws Exception {
        if (from == null || to == null || to.isBefore(from)) throw new IllegalArgumentException("Choose a valid date range.");
        String spatial = "OData.CSC.Intersects(area=geography'SRID=4326;" + GHANA_POLYGON + "')";
        String filter = "Collection/Name eq 'SENTINEL-1' and ContentDate/Start ge " + from
                + "T00:00:00.000Z and ContentDate/Start le " + to + "T23:59:59.999Z and " + spatial;
        String url = CATALOGUE_URL + "?$filter=" + encode(filter) + "&$orderby="
                + encode("ContentDate/Start desc") + "&$top=100&$expand=Assets";
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(90))
                .header("Accept", "application/json").header("User-Agent", "FloodAct-Ghana/3.1.9")
                .GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("Copernicus catalogue returned HTTP "
                + response.statusCode() + ": " + truncate(response.body()));
        JsonNode values = json.readTree(response.body()).path("value");
        List<SatelliteProduct> products = new ArrayList<>();
        if (!values.isArray()) return products;
        for (JsonNode node : values) {
            String id = text(node, "Id"), name = text(node, "Name");
            if (!id.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}") || name.isBlank()) continue;
            String date = node.path("ContentDate").path("Start").asText("");
            long bytes = node.path("ContentLength").asLong(0);
            products.add(new SatelliteProduct(id, name, date, bytes, node.path("GeoFootprint").toString(),
                    productType(node), quicklookAssetId(node.path("Assets"))));
        }
        return products;
    }

    /** Downloads a provider-supplied quicklook when the catalogue exposes one for this product. */
    public Path downloadQuicklook(SatelliteProduct product, Path directory) throws Exception {
        if (product == null) throw new IllegalArgumentException("Select a satellite product first.");
        String assetId = product.quicklookAssetId();
        if (assetId == null || !assetId.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
            throw new IllegalStateException("The Copernicus catalogue did not provide a quicklook asset for this product. Quicklooks are not available for every acquisition.");
        Files.createDirectories(directory);
        String safe = product.name().replaceAll("[^A-Za-z0-9._-]", "_");
        Path target = directory.resolve(safe + "-quicklook.jpg");
        Path partial = target.resolveSibling(target.getFileName() + ".part");
        URI uri = URI.create(ODATA_URL + "/Assets(" + assetId + ")/$value");
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(90))
                .header("Accept", "image/jpeg,image/png,image/*")
                .header("User-Agent", "FloodAct-Ghana/3.1.9").GET().build();
        HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) {
            try (InputStream in = response.body()) {
                throw new IllegalStateException("Copernicus quicklook returned HTTP " + response.statusCode()
                        + ": " + truncate(new String(in.readNBytes(1500), StandardCharsets.UTF_8)));
            }
        }
        try (InputStream in = response.body()) {
            Files.copy(in, partial, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ex) {
            Files.deleteIfExists(partial);
            throw ex;
        }
        long size = Files.size(partial);
        if (size < 8 || size > 30L * 1024 * 1024) {
            Files.deleteIfExists(partial);
            throw new IllegalStateException("The quicklook response is empty or exceeds the 30 MB safety limit.");
        }
        byte[] header;
        try (InputStream in = Files.newInputStream(partial)) { header = in.readNBytes(8); }
        boolean jpeg = header.length >= 3 && (header[0] & 0xff) == 0xff && (header[1] & 0xff) == 0xd8 && (header[2] & 0xff) == 0xff;
        boolean png = header.length == 8 && (header[0] & 0xff) == 0x89 && header[1] == 0x50
                && header[2] == 0x4e && header[3] == 0x47 && header[4] == 0x0d
                && header[5] == 0x0a && header[6] == 0x1a && header[7] == 0x0a;
        if (!jpeg && !png) {
            Files.deleteIfExists(partial);
            throw new IllegalStateException("Copernicus returned a non-image response instead of a quicklook.");
        }
        if (png) target = directory.resolve(safe + "-quicklook.png");
        try {
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return target;
    }

    static String quicklookAssetId(JsonNode assets) {
        if (!assets.isArray()) return null;
        for (JsonNode asset : assets) {
            String name = asset.path("Name").asText("").toLowerCase(java.util.Locale.ROOT);
            String type = asset.path("ContentType").asText("").toLowerCase(java.util.Locale.ROOT);
            String id = asset.path("Id").asText("");
            if ((name.contains("quicklook") || name.contains("quick-look") || type.startsWith("image/"))
                    && id.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) return id;
        }
        return null;
    }

    public Path download(SatelliteProduct product, Path directory) throws Exception {
        if (product == null) throw new IllegalArgumentException("Select a Sentinel-1 catalogue product first.");
        String token = token();
        Files.createDirectories(directory);
        String safe = product.name().replaceAll("[^A-Za-z0-9._-]", "_");
        if (!safe.toLowerCase().endsWith(".zip")) safe += ".zip";
        Path target = directory.resolve(safe);
        if (Files.isRegularFile(target) && Files.size(target) > 4
                && (product.contentBytes() <= 0 || Files.size(target) == product.contentBytes())) {
            try { validateSafeZip(target); return target; }
            catch (Exception invalid) { Files.deleteIfExists(target); }
        }
        Path partial = target.resolveSibling(target.getFileName() + ".part");
        URI uri = URI.create(DOWNLOAD_URL + "(" + product.id() + ")/$value");
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofHours(3))
                .header("Authorization", "Bearer " + token).header("User-Agent", "FloodAct-Ghana/3.1.9")
                .GET().build();
        HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) {
            try (InputStream in = response.body()) {
                throw new IllegalStateException("Product download returned HTTP " + response.statusCode()
                        + ": " + truncate(new String(in.readNBytes(2500), StandardCharsets.UTF_8)));
            }
        }
        try (InputStream in = response.body()) {
            Files.copy(in, partial, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ex) {
            Files.deleteIfExists(partial);
            throw ex;
        }
        if (Files.size(partial) < 4) {
            Files.deleteIfExists(partial);
            throw new IllegalStateException("The downloaded product is empty or incomplete.");
        }
        try { validateSafeZip(partial); }
        catch (Exception invalid) {
            Files.deleteIfExists(partial);
            throw new IllegalStateException("The download is not a complete Sentinel SAFE ZIP product.", invalid);
        }
        if (product.contentBytes() > 0 && Files.size(partial) != product.contentBytes()) {
            Files.deleteIfExists(partial);
            throw new IllegalStateException("Downloaded size differs from catalogue metadata; the partial file was discarded.");
        }
        try {
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return target;
    }


    /** Verifies archive structure and forces a complete read of the SAFE manifest to catch truncation/CRC errors. */
    private static void validateSafeZip(Path file) throws Exception {
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(file.toFile())) {
            var manifest = zip.stream().filter(e -> !e.isDirectory() && e.getName().toLowerCase(java.util.Locale.ROOT).endsWith("manifest.safe"))
                    .findFirst().orElseThrow(() -> new IllegalArgumentException("Sentinel SAFE manifest is missing."));
            try (InputStream in = zip.getInputStream(manifest)) {
                long read = in.transferTo(java.io.OutputStream.nullOutputStream());
                if (read == 0) throw new IllegalArgumentException("Sentinel SAFE manifest is empty.");
            }
        }
    }

    private synchronized String token() throws Exception {
        if (!config.cdseConfigured()) throw new IllegalStateException("CDSE credentials are not configured. Set FLOODACT_CDSE_USERNAME and FLOODACT_CDSE_PASSWORD.");
        if (accessToken != null && System.currentTimeMillis() < tokenExpiresAt - 60_000) return accessToken;
        String form = "client_id=cdse-public&grant_type=password&username=" + encode(config.cdseUsername())
                + "&password=" + encode(config.cdsePassword());
        HttpRequest request = HttpRequest.newBuilder(URI.create(TOKEN_URL)).timeout(Duration.ofSeconds(45))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("CDSE authentication failed (HTTP " + response.statusCode() + "). Check credentials and account access.");
        JsonNode root = json.readTree(response.body());
        accessToken = root.path("access_token").asText("");
        long expires = root.path("expires_in").asLong(300);
        if (accessToken.isBlank()) throw new IllegalStateException("CDSE did not return an access token.");
        tokenExpiresAt = System.currentTimeMillis() + expires * 1000;
        return accessToken;
    }

    private static String productType(JsonNode node) {
        JsonNode attrs = node.path("Attributes");
        if (attrs.isArray()) for (JsonNode attribute : attrs) {
            if ("productType".equalsIgnoreCase(attribute.path("Name").asText())) return attribute.path("Value").asText("");
        }
        return "Sentinel-1 catalogue product";
    }
    private static String text(JsonNode n, String key) { return n.path(key).asText(""); }
    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20"); }
    private static String truncate(String value) { return value == null ? "" : value.substring(0, Math.min(value.length(), 500)); }
}
