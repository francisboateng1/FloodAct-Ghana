package gh.floodact.ghana.domain;

public record AlertRecord(long id, String title, String region, String district, String severity,
                          String message, String status, String authorisedBy, String deliveryState,
                          String recipient, String createdAt, String authorisedAt, String stateUpdatedAt) { }
