package gh.floodact.ghana.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Obtains a road-route geometry only. A route is never described as safe without hazard coverage. */
public final class OsrmRouteClient {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private final ObjectMapper json = new ObjectMapper();

    public RouteAssessment route(double fromLat,double fromLon,double toLat,double toLon,HazardVerifier verifier)throws Exception{
        check(fromLat,fromLon);check(toLat,toLon);
        String url="https://router.project-osrm.org/route/v1/driving/"+fromLon+","+fromLat+";"+toLon+","+toLat+"?overview=full&geometries=geojson";
        HttpRequest request=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(45)).header("User-Agent","FloodAct-Ghana/3.0").GET().build();
        HttpResponse<String> response=http.send(request,HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=200)throw new IllegalStateException("Road routing service returned HTTP "+response.statusCode()+".");
        JsonNode root=json.readTree(response.body());if(!"Ok".equals(root.path("code").asText()))throw new IllegalStateException("No road route returned.");
        JsonNode r=root.path("routes").path(0);String geometry=r.path("geometry").toString();List<double[]> points=new ArrayList<>();
        for(JsonNode point:r.path("geometry").path("coordinates")){if(point.size()>=2)points.add(new double[]{point.get(0).asDouble(),point.get(1).asDouble()});}
        if(verifier==null)return new RouteAssessment("UNVERIFIED",r.path("distance").asDouble(),r.path("duration").asDouble(),geometry,"Road geometry only. No live flood depth, bridge status, closure or hazard-coverage verifier is configured. Do not use this result for evacuation.");
        HazardVerifier.Verification v=verifier.verify(points);
        if(v==null||!v.sufficientCoverage()||!v.allSegmentsClear())return new RouteAssessment("UNVERIFIED",r.path("distance").asDouble(),r.path("duration").asDouble(),geometry,v==null?"Hazard verification returned no result.":v.explanation());
        return new RouteAssessment("VERIFIER_CLEAR_PENDING_HUMAN_REVIEW",r.path("distance").asDouble(),r.path("duration").asDouble(),geometry,"Configured verifier reports complete coverage: "+v.explanation()+" Human review is still required.");
    }

    private static void check(double lat,double lon){
        if(!Double.isFinite(lat)||!Double.isFinite(lon)||lat<4.5||lat>11.5||lon< -3.6||lon>1.5)throw new IllegalArgumentException("Coordinates are outside the configured Ghana bounding box.");
    }
}
