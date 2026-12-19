package gh.floodact.ghana.domain;

public record AcquisitionRecord(long id, String productId, String name, String platform,
                                String productType, String sensingStart, long contentBytes,
                                String localPath, String source) { }
