package gh.floodact.ghana.integration;

public record RouteAssessment(String status, double distanceMetres, double durationSeconds,
                              String geoJson, String explanation) { }
