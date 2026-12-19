package gh.floodact.ghana.core;

public final class GhanaCoordinates {
    private GhanaCoordinates() { }
    public static void validatePair(Double latitude, Double longitude) {
        if ((latitude == null) != (longitude == null)) {
            throw new IllegalArgumentException("Enter both latitude and longitude, or leave both empty.");
        }
        if (latitude == null) return;
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || latitude < 4.5 || latitude > 11.5 || longitude < -3.6 || longitude > 1.5) {
            throw new IllegalArgumentException("Coordinates must fall within Ghana's approximate bounding box.");
        }
    }
}
