package gh.floodact.ghana.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CopernicusQuicklookTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test void selectsProviderQuicklookAssetByNameAndUuid() throws Exception {
        var assets = json.readTree("["
                + "{\"Id\":\"00000000-0000-0000-0000-000000000001\",\"Name\":\"QUICKLOOK\",\"ContentType\":\"image/png\"},"
                + "{\"Id\":\"00000000-0000-0000-0000-000000000002\",\"Name\":\"PRODUCT\",\"ContentType\":\"application/octet-stream\"}]" );
        assertEquals("00000000-0000-0000-0000-000000000001", CopernicusClient.quicklookAssetId(assets));
    }

    @Test void returnsNoQuicklookWhenCatalogueHasNoImageAsset() throws Exception {
        var assets = json.readTree("[{\"Id\":\"00000000-0000-0000-0000-000000000002\",\"Name\":\"PRODUCT\",\"ContentType\":\"application/octet-stream\"}]");
        assertNull(CopernicusClient.quicklookAssetId(assets));
    }
}
