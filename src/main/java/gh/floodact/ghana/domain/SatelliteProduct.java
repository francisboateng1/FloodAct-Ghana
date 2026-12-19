package gh.floodact.ghana.domain;

public record SatelliteProduct(String id, String name, String sensingStart, long contentBytes,
                               String footprint, String productType, String quicklookAssetId) {
    @Override public String toString() { return name + "  ·  " + sensingStart; }
}
