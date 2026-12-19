package gh.floodact.ghana.service;

import gh.floodact.ghana.core.AppConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import gh.floodact.ghana.data.Database;
import java.util.ArrayList;
import java.util.List;

/** Readiness is descriptive and local; CONFIGURED never means the remote service has been validated. */
public final class IntegrationReadiness {
    public record Check(String name,String state,String detail) { }

    public List<Check> inspect(AppConfig config, Database database){
        List<Check> out=new ArrayList<>();
        if(database.isPostgres()) {
            out.add(new Check("Active database", "POSTGRESQL + POSTGIS", "The desktop repository is connected to the configured PostGIS database."));
            out.add(new Check("PostGIS spatial engine", testPostgis(database), "Checks the active PostgreSQL connection using PostGIS_Version()."));
            out.add(new Check("PostgreSQL backup tool", commandAvailable("pg_dump")?"AVAILABLE":"NOT FOUND", "Database backups use pg_dump in custom archive format."));
        } else {
            out.add(new Check("Active database", Files.isRegularFile(database.file())?"READY":"NOT READY", "Local SQLite database: "+database.file()));
            out.add(new Check("PostGIS database", "NOT ACTIVE", "Set FLOODACT_POSTGRES_URL, FLOODACT_POSTGRES_USER and FLOODACT_POSTGRES_PASSWORD to use PostgreSQL/PostGIS. SQLite remains the default zero-setup local mode."));
        }
        out.add(new Check("Copernicus catalogue","PUBLIC API","Catalogue search requires internet. Results are external metadata, not evidence of current flooding."));
        out.add(new Check("Copernicus downloads",config.cdseConfigured()?"CREDENTIALS SET":"NOT CONFIGURED",config.cdseConfigured()?"CDSE credentials are present; actual authentication and product entitlement still need testing.":"Set FLOODACT_CDSE_USERNAME and FLOODACT_CDSE_PASSWORD to enable product downloads."));
        String snapState = config.snapConfigured() ? "EXECUTABLE + GRAPH FOUND"
                : (config.snapExecutable().isBlank() ? "NOT CONFIGURED"
                : (!config.snapExecutableAvailable() ? "GPT EXECUTABLE NOT FOUND" : "GRAPH FILE NOT FOUND"));
        String snapDetail = "SNAP GPT is ESA's Graph Processing Tool, not a generative AI chatbot. Executable: "
                + (config.snapExecutable().isBlank() ? "not set" : config.snapExecutable())
                + ". Graph: " + (config.snapGraph().isBlank() ? "not set" : config.snapGraph())
                + ". A found executable and graph still require a successful run on a real SAFE product.";
        out.add(new Check("ESA SNAP GPT", snapState, snapDetail));
        out.add(new Check("GDAL",commandAvailable(config.gdalCalc())&&commandAvailable(config.gdalPolygonize())?"COMMANDS FOUND":"NOT VERIFIED", "Configured commands: "+config.gdalCalc()+" / "+config.gdalPolygonize()+". Confirm GDAL version and GeoTIFF/GeoPackage drivers."));
        out.add(new Check("Voice input · Whisper.cpp", config.whisperConfigured() ? "EXECUTABLE + MODEL FOUND" : "WINDOWS FALLBACK", config.whisperConfigured()
                ? "Local offline English recognizer is configured. Microphone capture and transcription still require an on-device acceptance test."
                : "Run scripts\\setup-whisper-windows.ps1 to install the local whisper-cli executable and small.en model. Until configured, FloodAct uses the older Windows System.Speech fallback."));
        out.add(new Check("Piper voice",config.piperConfigured()?"PATHS SET":"OPTIONAL / OFF",config.piperConfigured()?"Executable and model paths are set; use the test control to verify playback.":"Set FLOODACT_PIPER_EXE and FLOODACT_PIPER_MODEL. Visual alerts remain available when voice is off."));
        out.add(new Check("Twilio SMS and voice",config.twilioConfigured()?"CREDENTIALS SET":"NOT CONFIGURED",config.twilioConfigured()?"Credentials exist; sender approval, destination permissions, account balance and delivery callbacks still apply.":"Configure Twilio only after an approved and lawful alerting arrangement exists."));
        out.add(new Check("Partner webhook",config.webhookConfigured()?"ENDPOINT SET":"NOT CONFIGURED",config.webhookConfigured()?"HTTPS endpoint and HMAC secret are set; partner receipt and operations are not validated.":"Optional signed HTTPS webhook for an established radio/PA/agency partner."));
        out.add(new Check("Road route geometry","PUBLIC API","OSRM may provide road geometry and travel estimates. No live flood/closure verifier is included; results remain UNVERIFIED and are not evacuation instructions."));
        out.add(new Check("Map baselayer","INTERNET DEPENDENT","OpenStreetMap tiles and Leaflet are fetched online. The map is not available offline and public tile service is not an operations SLA."));
        return out;
    }

    private static String testPostgis(Database database){
        try(var connection=database.connect();var statement=connection.createStatement();var result=statement.executeQuery("SELECT PostGIS_Version()")){
            return result.next()?"CONNECTED · "+result.getString(1):"CONNECTED · VERSION UNAVAILABLE";
        }catch(Exception e){return "CONNECTION FAILED · "+e.getClass().getSimpleName()+": "+e.getMessage();}
    }

    private static boolean commandAvailable(String command){
        if(command==null||command.isBlank())return false;
        Path p;
        try { p=Path.of(command); } catch (java.nio.file.InvalidPathException ex) { return false; }
        if(p.isAbsolute())return Files.isRegularFile(p);
        String path=System.getenv("PATH");if(path==null)return false;
        String[] entries=path.split(java.io.File.pathSeparator);
        for(String entry:entries){Path candidate=Path.of(entry).resolve(command);if(Files.isRegularFile(candidate))return true;if(System.getProperty("os.name","").toLowerCase().contains("win")){if(Files.isRegularFile(Path.of(entry).resolve(command+".exe")))return true;if(Files.isRegularFile(Path.of(entry).resolve(command+".bat")))return true;}}
        return false;
    }
}
