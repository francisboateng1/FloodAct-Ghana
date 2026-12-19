package gh.floodact.ghana.domain;

public record FieldReport(long id, String reporter, String contact, String region, String district, String community,
                          Double latitude, Double longitude, String reportType, String description,
                          String confidence, String capturedAt, String syncStatus, boolean demo) { }
