package gh.floodact.ghana.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GhanaCoordinatesTest {
    @Test void acceptsCoordinateInsideApproximateGhanaBounds(){assertDoesNotThrow(()->GhanaCoordinates.validatePair(5.6037,-0.1870));}
    @Test void requiresCoordinatePair(){assertThrows(IllegalArgumentException.class,()->GhanaCoordinates.validatePair(5.6,null));}
    @Test void rejectsCoordinatesOutsideGhanaBounds(){assertThrows(IllegalArgumentException.class,()->GhanaCoordinates.validatePair(40.7,-74.0));}
}
