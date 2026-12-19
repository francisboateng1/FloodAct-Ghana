package gh.floodact.ghana.domain;

public record Hotspot(long id, String name, String region, String district, String community,
                      double latitude, double longitude, Integer capacity, String waterRisk,
                      String accessStatus, String verificationStatus, String source, String notes,
                      String verifiedBy, String verifiedAt, boolean demo) { }
