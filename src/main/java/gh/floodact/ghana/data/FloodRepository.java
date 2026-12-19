package gh.floodact.ghana.data;

import gh.floodact.ghana.domain.AcquisitionRecord;
import gh.floodact.ghana.domain.AlertRecord;
import gh.floodact.ghana.domain.FieldReport;
import gh.floodact.ghana.domain.Hotspot;
import gh.floodact.ghana.domain.Incident;
import gh.floodact.ghana.core.GhanaCoordinates;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Typed persistence operations. User-entered mutations are audited in the same transaction. */
public final class FloodRepository {
    private final Database database;
    public FloodRepository(Database database) { this.database = database; }

    public record DashboardMetrics(long incidents, long highSeverity, long fieldReports,
                                    long candidateHotspots, long pendingAlerts, long verifiedHotspots,
                                    long demoRecords) { }

    public DashboardMetrics metrics() throws Exception {
        try (Connection c = database.connect(); Statement s = c.createStatement()) {
            return new DashboardMetrics(
                    scalar(s,"SELECT COUNT(*) FROM incidents"),
                    scalar(s,"SELECT COUNT(*) FROM incidents WHERE severity IN ('HIGH','CRITICAL') AND is_demo=0 AND status IN ('OPEN','UNDER_REVIEW')"),
                    scalar(s,"SELECT COUNT(*) FROM field_reports"),
                    scalar(s,"SELECT COUNT(*) FROM hotspots"),
                    scalar(s,"SELECT COUNT(*) FROM alerts WHERE status IN ('DRAFT','AUTHORISED')"),
                    scalar(s,"SELECT COUNT(*) FROM hotspots WHERE verification_status='VERIFIED' AND is_demo=0"),
                    scalar(s,"SELECT (SELECT COUNT(*) FROM incidents WHERE is_demo=1)+(SELECT COUNT(*) FROM field_reports WHERE is_demo=1)+(SELECT COUNT(*) FROM hotspots WHERE is_demo=1)"));
        }
    }

    private static long scalar(Statement s,String sql)throws Exception{try(ResultSet r=s.executeQuery(sql)){return r.next()?r.getLong(1):0;}}

    public List<Incident> incidents() throws Exception {
        List<Incident> out=new ArrayList<>();
        try(Connection c=database.connect();PreparedStatement p=c.prepareStatement("SELECT * FROM incidents ORDER BY occurred_at DESC,id DESC");ResultSet r=p.executeQuery()){
            while(r.next())out.add(new Incident(r.getLong("id"),r.getString("title"),r.getString("region"),r.getString("district"),r.getString("community"),nullableDouble(r,"latitude"),nullableDouble(r,"longitude"),r.getString("severity"),r.getString("status"),r.getString("source"),r.getString("description"),r.getString("occurred_at"),r.getInt("is_demo")==1));
        }return out;
    }

    public long addIncident(String title,String region,String district,String community,Double lat,Double lon,String severity,String description)throws Exception{
        GhanaCoordinates.validatePair(lat,lon);
        if(!List.of("LOW","MODERATE","HIGH","CRITICAL").contains(severity))throw new IllegalArgumentException("Choose a valid incident severity.");
        String sql="INSERT INTO incidents(title,region,district,community,latitude,longitude,severity,status,source,description,occurred_at,is_demo) VALUES(?,?,?,?,?,?,?,'OPEN','LOCAL USER',?,?,0)";
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
                p.setString(1,required(title));p.setString(2,required(region));p.setString(3,required(district));p.setString(4,required(community));setDouble(p,5,lat);setDouble(p,6,lon);p.setString(7,severity);p.setString(8,empty(description));p.setString(9,Instant.now().toString());p.executeUpdate();
                long id=generatedId(p);audit(c,"LOCAL USER","CREATE","INCIDENT",id,title);c.commit();return id;
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    public void updateIncidentStatus(long id,String status)throws Exception{
        if(!List.of("OPEN","UNDER_REVIEW","RESOLVED","DUPLICATE").contains(status))throw new IllegalArgumentException("Unknown incident status.");
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("UPDATE incidents SET status=? WHERE id=? AND is_demo=0")){
                p.setString(1,status);p.setLong(2,id);if(p.executeUpdate()!=1)throw new IllegalStateException("Incident not found or is a demo record.");
                audit(c,"LOCAL USER","STATUS_CHANGE","INCIDENT",id,"Status changed to "+status);c.commit();
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    public List<FieldReport> reports()throws Exception{
        List<FieldReport> out=new ArrayList<>();
        try(Connection c=database.connect();PreparedStatement p=c.prepareStatement("SELECT * FROM field_reports ORDER BY captured_at DESC,id DESC");ResultSet r=p.executeQuery()){
            while(r.next())out.add(new FieldReport(r.getLong("id"),r.getString("reporter"),r.getString("contact"),r.getString("region"),r.getString("district"),r.getString("community"),nullableDouble(r,"latitude"),nullableDouble(r,"longitude"),r.getString("report_type"),r.getString("description"),r.getString("confidence"),r.getString("captured_at"),r.getString("sync_status"),r.getInt("is_demo")==1));
        }return out;
    }

    public long addReport(String reporter,String contact,String region,String district,String community,Double lat,Double lon,String type,String description,String confidence)throws Exception{
        GhanaCoordinates.validatePair(lat,lon);
        if(!List.of("WATERLOGGING","RIVER_LEVEL","DRAINAGE_BLOCKAGE","ROAD_CLOSURE","RAINFALL","INFRASTRUCTURE_DAMAGE","OTHER").contains(type))throw new IllegalArgumentException("Choose a valid field report type.");
        if(!List.of("LOW","MEDIUM","HIGH").contains(confidence))throw new IllegalArgumentException("Choose a valid reporter confidence level.");
        String sql="INSERT INTO field_reports(reporter,contact,region,district,community,latitude,longitude,report_type,description,confidence,captured_at,sync_status,is_demo) VALUES(?,?,?,?,?,?,?,?,?,?,?,'LOCAL',0)";
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
                p.setString(1,required(reporter));p.setString(2,empty(contact));p.setString(3,required(region));p.setString(4,required(district));p.setString(5,required(community));setDouble(p,6,lat);setDouble(p,7,lon);p.setString(8,type);p.setString(9,required(description));p.setString(10,confidence);p.setString(11,Instant.now().toString());p.executeUpdate();long id=generatedId(p);
                audit(c,"LOCAL USER","CREATE","FIELD_REPORT",id,type+" / "+community);c.commit();return id;
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    public List<Hotspot> hotspots()throws Exception{
        List<Hotspot> out=new ArrayList<>();
        try(Connection c=database.connect();PreparedStatement p=c.prepareStatement("SELECT * FROM hotspots ORDER BY verification_status,region,name");ResultSet r=p.executeQuery()){
            while(r.next())out.add(new Hotspot(r.getLong("id"),r.getString("name"),r.getString("region"),r.getString("district"),r.getString("community"),r.getDouble("latitude"),r.getDouble("longitude"),nullableInt(r,"capacity"),r.getString("water_risk"),r.getString("access_status"),r.getString("verification_status"),r.getString("source"),r.getString("notes"),r.getString("verified_by"),r.getString("verified_at"),r.getInt("is_demo")==1));
        }return out;
    }

    public long addHotspot(String name,String region,String district,String community,double lat,double lon,Integer capacity,String notes)throws Exception{
        GhanaCoordinates.validatePair(lat,lon);
        if(capacity!=null&&capacity<1)throw new IllegalArgumentException("Capacity must be a positive whole number.");
        String sql="INSERT INTO hotspots(name,region,district,community,latitude,longitude,capacity,water_risk,access_status,verification_status,source,notes,is_demo) VALUES(?,?,?,?,?,?,?,'UNKNOWN','UNKNOWN','UNVERIFIED','LOCAL USER',?,0)";
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
                p.setString(1,required(name));p.setString(2,required(region));p.setString(3,required(district));p.setString(4,required(community));p.setDouble(5,lat);p.setDouble(6,lon);if(capacity==null)p.setNull(7,java.sql.Types.INTEGER);else p.setInt(7,capacity);p.setString(8,empty(notes));p.executeUpdate();long id=generatedId(p);
                audit(c,"LOCAL USER","CREATE","HOTSPOT",id,name+" added as UNVERIFIED candidate");c.commit();return id;
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    public void reviewHotspot(long id,String status,String reviewer,String notes)throws Exception{
        if(!List.of("UNDER_REVIEW","VERIFIED","REJECTED").contains(status))throw new IllegalArgumentException("Choose a valid verification decision.");
        if(reviewer==null||reviewer.isBlank())throw new IllegalArgumentException("Reviewer name is required.");
        if(notes==null||notes.isBlank())throw new IllegalArgumentException("Document the assessment evidence and limitations.");
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("UPDATE hotspots SET verification_status=?,verified_by=?,verified_at=?,notes=? WHERE id=? AND is_demo=0")){
                p.setString(1,status);p.setString(2,reviewer.trim());p.setString(3,Instant.now().toString());p.setString(4,notes.trim());p.setLong(5,id);
                if(p.executeUpdate()!=1)throw new IllegalStateException("Candidate not found or is a demo record.");
                audit(c,reviewer.trim(),"HOTSPOT_"+status,"HOTSPOT",id,notes);c.commit();
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    public List<AlertRecord> alerts()throws Exception{
        List<AlertRecord> out=new ArrayList<>();
        try(Connection c=database.connect();PreparedStatement p=c.prepareStatement("SELECT * FROM alerts ORDER BY created_at DESC,id DESC");ResultSet r=p.executeQuery()){
            while(r.next())out.add(new AlertRecord(r.getLong("id"),r.getString("title"),r.getString("region"),r.getString("district"),r.getString("severity"),r.getString("message"),r.getString("status"),r.getString("authorised_by"),r.getString("delivery_state"),r.getString("recipient"),r.getString("created_at"),r.getString("authorised_at"),r.getString("state_updated_at")));
        }return out;
    }

    public long createAlert(String title,String region,String district,String severity,String message)throws Exception{
        if(!List.of("LOW","MODERATE","HIGH","CRITICAL").contains(severity))throw new IllegalArgumentException("Choose a valid alert severity.");
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("INSERT INTO alerts(title,region,district,severity,message) VALUES(?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){
                p.setString(1,required(title));p.setString(2,required(region));p.setString(3,required(district));p.setString(4,severity);p.setString(5,required(message));p.executeUpdate();long id=generatedId(p);
                audit(c,"LOCAL USER","CREATE","ALERT",id,title+" (DRAFT; no message sent)");c.commit();return id;
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    public void authoriseAlert(long id,String authoriser,String recipient)throws Exception{
        if(authoriser==null||authoriser.isBlank())throw new IllegalArgumentException("An authorising person's name is required.");
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("UPDATE alerts SET status='AUTHORISED',authorised_by=?,recipient=?,authorised_at=? WHERE id=? AND status='DRAFT'")){
                p.setString(1,authoriser.trim());p.setString(2,empty(recipient));p.setString(3,Instant.now().toString());p.setLong(4,id);if(p.executeUpdate()!=1)throw new IllegalStateException("Only a draft alert can be authorised.");
                audit(c,authoriser.trim(),"AUTHORISE","ALERT",id,"Human authorisation recorded. No delivery is implied.");c.commit();
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    public void cancelAlert(long id)throws Exception{
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("UPDATE alerts SET status='CANCELLED' WHERE id=? AND status='DRAFT'")){
                p.setLong(1,id);if(p.executeUpdate()!=1)throw new IllegalStateException("Only a draft alert can be cancelled.");audit(c,"LOCAL USER","CANCEL","ALERT",id,"Draft cancelled before authorisation.");c.commit();
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    /** Claims the one permitted submission attempt before any external network request. */
    public void claimAlertSubmission(long id,String channel)throws Exception{
        if(!List.of("SMS","VOICE","WEBHOOK").contains(channel))throw new IllegalArgumentException("Unknown alert channel.");
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("UPDATE alerts SET delivery_state='SUBMISSION_IN_PROGRESS' WHERE id=? AND status='AUTHORISED' AND delivery_state='NOT_SENT'")){
                p.setLong(1,id);
                if(p.executeUpdate()!=1)throw new IllegalStateException("This alert is not authorised, or a submission has already been attempted. Check provider status before taking further action.");
                audit(c,"SYSTEM","SUBMISSION_ATTEMPT_CLAIMED","ALERT",id,"Channel="+channel+"; one-time submission lock recorded before external request.");
                c.commit();
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    /** Records provider acceptance, not recipient delivery. The alert cannot be submitted a second time. */
    public void markAlertSubmitted(long id,String providerReceipt)throws Exception{
        updateSubmissionState(id,"SUBMITTED_TO_PROVIDER","PROVIDER_SUBMISSION",providerReceipt+" Recipient delivery is not confirmed.");
    }

    /** A timeout/failure can be ambiguous after the provider received the request; do not auto-retry. */
    public void markAlertSubmissionUnconfirmed(long id,String details)throws Exception{
        updateSubmissionState(id,"SUBMISSION_UNCONFIRMED","SUBMISSION_UNCONFIRMED",details+" Check the provider console or delivery callback before any manual recovery.");
    }

    private void updateSubmissionState(long id,String state,String action,String details)throws Exception{
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("UPDATE alerts SET delivery_state=?,state_updated_at=? WHERE id=? AND status='AUTHORISED' AND delivery_state='SUBMISSION_IN_PROGRESS'")){
                p.setString(1,state);p.setString(2,Instant.now().toString());p.setLong(3,id);
                if(p.executeUpdate()!=1)throw new IllegalStateException("Alert submission is not in progress or its state has changed.");
                audit(c,"SYSTEM",action,"ALERT",id,empty(details));c.commit();
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    public void saveAcquisition(String id,String name,String platform,String type,String sensingStart,long bytes,String path)throws Exception{
        if(id==null||id.isBlank()||name==null||name.isBlank()||sensingStart==null||sensingStart.isBlank())throw new IllegalArgumentException("Catalogue product identity and sensing date are required.");
        if(bytes<0)throw new IllegalArgumentException("Product size cannot be negative.");
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("INSERT INTO acquisitions(product_id,name,platform,product_type,sensing_start,content_bytes,local_path) VALUES(?,?,?,?,?,?,?) ON CONFLICT(product_id) DO UPDATE SET name=excluded.name,platform=excluded.platform,product_type=excluded.product_type,sensing_start=excluded.sensing_start,content_bytes=excluded.content_bytes,local_path=excluded.local_path")){
                p.setString(1,id.trim());p.setString(2,name.trim());p.setString(3,empty(platform));p.setString(4,empty(type));p.setString(5,sensingStart.trim());p.setLong(6,bytes);p.setString(7,empty(path));p.executeUpdate();
                audit(c,"SYSTEM","SAVE","ACQUISITION",id,id+" downloaded product saved to "+path);c.commit();
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    public List<AcquisitionRecord> acquisitions()throws Exception{
        List<AcquisitionRecord> out=new ArrayList<>();
        try(Connection c=database.connect();PreparedStatement p=c.prepareStatement("SELECT * FROM acquisitions ORDER BY sensing_start DESC");ResultSet r=p.executeQuery()){
            while(r.next())out.add(new AcquisitionRecord(r.getLong("id"),r.getString("product_id"),r.getString("name"),r.getString("platform"),r.getString("product_type"),r.getString("sensing_start"),r.getLong("content_bytes"),r.getString("local_path"),r.getString("source")));
        }return out;
    }

    public String setting(String key,String fallback)throws Exception{
        try(Connection c=database.connect();PreparedStatement p=c.prepareStatement("SELECT setting_value FROM app_settings WHERE setting_key=?")){
            p.setString(1,required(key));try(ResultSet r=p.executeQuery()){return r.next()?r.getString(1):fallback;}
        }
    }

    public void saveSetting(String key,String value)throws Exception{
        try(Connection c=database.connect();PreparedStatement p=c.prepareStatement("INSERT INTO app_settings(setting_key,setting_value) VALUES(?,?) ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value,updated_at=CURRENT_TIMESTAMP")){
            p.setString(1,required(key));p.setString(2,value==null?"":value);p.executeUpdate();
        }
    }

    public void audit(String actor,String action,String entity,String entityId,String details)throws Exception{
        try(Connection c=database.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("INSERT INTO audit_log(actor,action,entity_type,entity_id,details) VALUES(?,?,?,?,?)")){
                p.setString(1,required(actor));p.setString(2,required(action));p.setString(3,required(entity));p.setString(4,empty(entityId));p.setString(5,empty(details));p.executeUpdate();c.commit();
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }

    public List<String[]> recentAudit(int limit)throws Exception{
        List<String[]> out=new ArrayList<>();
        try(Connection c=database.connect();PreparedStatement p=c.prepareStatement("SELECT created_at,actor,action,entity_type,entity_id,details FROM audit_log ORDER BY id DESC LIMIT ?")){
            p.setInt(1,Math.max(1,Math.min(limit,2000)));try(ResultSet r=p.executeQuery()){while(r.next())out.add(new String[]{r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6)});}
        }return out;
    }

    public List<String> regions()throws Exception{
        List<String> out=new ArrayList<>();
        try(Connection c=database.connect();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT region FROM (SELECT region FROM incidents WHERE is_demo=0 UNION SELECT region FROM field_reports WHERE is_demo=0) AS combined_regions ORDER BY lower(region)")){
            while(r.next())out.add(r.getString(1));
        }return out;
    }

    private static void audit(Connection c,String actor,String action,String entity,long id,String details)throws Exception{
        audit(c,actor,action,entity,Long.toString(id),details);
    }
    private static void audit(Connection c,String actor,String action,String entity,String id,String details)throws Exception{
        try(PreparedStatement p=c.prepareStatement("INSERT INTO audit_log(actor,action,entity_type,entity_id,details) VALUES(?,?,?,?,?)")){
            p.setString(1,actor);p.setString(2,action);p.setString(3,entity);p.setString(4,empty(id));p.setString(5,empty(details));p.executeUpdate();
        }
    }
    private static long generatedId(PreparedStatement p)throws Exception{try(ResultSet r=p.getGeneratedKeys()){return r.next()?r.getLong(1):-1;}}
    private static String required(String value){if(value==null||value.isBlank())throw new IllegalArgumentException("A required field is empty.");return value.trim();}
    private static String empty(String value){return value==null?"":value.trim();}
    private static Double nullableDouble(ResultSet r,String col)throws Exception{double v=r.getDouble(col);return r.wasNull()?null:v;}
    private static Integer nullableInt(ResultSet r,String col)throws Exception{int v=r.getInt(col);return r.wasNull()?null:v;}
    private static void setDouble(PreparedStatement p,int index,Double value)throws Exception{if(value==null)p.setNull(index,java.sql.Types.REAL);else p.setDouble(index,value);}
}
