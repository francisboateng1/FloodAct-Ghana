package gh.floodact.ghana.integration;

import java.util.List;

/** Implementations must return complete coverage; missing data must fail closed. */
public interface HazardVerifier {
    Verification verify(List<double[]> longitudeLatitudeCoordinates);
    record Verification(boolean allSegmentsClear, boolean sufficientCoverage, String explanation) { }
}
