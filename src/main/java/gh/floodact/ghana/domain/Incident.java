package gh.floodact.ghana.domain;

public record Incident(long id, String title, String region, String district, String community,
                       Double latitude, Double longitude, String severity, String status, String source,
                       String description, String occurredAt, boolean demo) { }
