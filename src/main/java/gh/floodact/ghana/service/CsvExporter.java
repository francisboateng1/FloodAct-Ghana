package gh.floodact.ghana.service;

import gh.floodact.ghana.domain.AlertRecord;
import gh.floodact.ghana.domain.FieldReport;
import gh.floodact.ghana.domain.Hotspot;
import gh.floodact.ghana.domain.Incident;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** CSV exports use UTF-8 and RFC-4180-compatible quoting for spreadsheet import. */
public final class CsvExporter {
    public Path incidents(List<Incident> rows,Path file)throws Exception{
        StringBuilder b=new StringBuilder("id,title,region,district,community,latitude,longitude,severity,status,source,description,occurred_at,is_demo\r\n");
        for(Incident x:rows)b.append(x.id()).append(',').append(q(x.title())).append(',').append(q(x.region())).append(',').append(q(x.district())).append(',').append(q(x.community())).append(',').append(v(x.latitude())).append(',').append(v(x.longitude())).append(',').append(q(x.severity())).append(',').append(q(x.status())).append(',').append(q(x.source())).append(',').append(q(x.description())).append(',').append(q(x.occurredAt())).append(',').append(x.demo()).append("\r\n");
        return write(file,b);
    }
    public Path reports(List<FieldReport> rows,Path file)throws Exception{
        StringBuilder b=new StringBuilder("id,reporter,contact,region,district,community,latitude,longitude,report_type,description,confidence,captured_at,sync_status,is_demo\r\n");
        for(FieldReport x:rows)b.append(x.id()).append(',').append(q(x.reporter())).append(',').append(q(x.contact())).append(',').append(q(x.region())).append(',').append(q(x.district())).append(',').append(q(x.community())).append(',').append(v(x.latitude())).append(',').append(v(x.longitude())).append(',').append(q(x.reportType())).append(',').append(q(x.description())).append(',').append(q(x.confidence())).append(',').append(q(x.capturedAt())).append(',').append(q(x.syncStatus())).append(',').append(x.demo()).append("\r\n");
        return write(file,b);
    }
    public Path hotspots(List<Hotspot> rows,Path file)throws Exception{
        StringBuilder b=new StringBuilder("id,name,region,district,community,latitude,longitude,capacity,water_risk,access_status,verification_status,source,notes,verified_by,verified_at,is_demo\r\n");
        for(Hotspot x:rows)b.append(x.id()).append(',').append(q(x.name())).append(',').append(q(x.region())).append(',').append(q(x.district())).append(',').append(q(x.community())).append(',').append(x.latitude()).append(',').append(x.longitude()).append(',').append(x.capacity()==null?"":x.capacity()).append(',').append(q(x.waterRisk())).append(',').append(q(x.accessStatus())).append(',').append(q(x.verificationStatus())).append(',').append(q(x.source())).append(',').append(q(x.notes())).append(',').append(q(x.verifiedBy())).append(',').append(q(x.verifiedAt())).append(',').append(x.demo()).append("\r\n");
        return write(file,b);
    }
    public Path alerts(List<AlertRecord> rows,Path file)throws Exception{
        StringBuilder b=new StringBuilder("id,title,region,district,severity,message,status,authorised_by,delivery_state,recipient,created_at,authorised_at,state_updated_at\r\n");
        for(AlertRecord x:rows)b.append(x.id()).append(',').append(q(x.title())).append(',').append(q(x.region())).append(',').append(q(x.district())).append(',').append(q(x.severity())).append(',').append(q(x.message())).append(',').append(q(x.status())).append(',').append(q(x.authorisedBy())).append(',').append(q(x.deliveryState())).append(',').append(q(x.recipient())).append(',').append(q(x.createdAt())).append(',').append(q(x.authorisedAt())).append(',').append(q(x.stateUpdatedAt())).append("\r\n");
        return write(file,b);
    }
    public Path audit(List<String[]> rows,Path file)throws Exception{
        StringBuilder b=new StringBuilder("created_at,actor,action,entity_type,entity_id,details\r\n");
        for(String[] row:rows){for(int i=0;i<row.length;i++){if(i>0)b.append(',');b.append(q(row[i]));}b.append("\r\n");}
        return write(file,b);
    }
    private static Path write(Path file,StringBuilder data)throws Exception{
        if(file==null)throw new IllegalArgumentException("Choose an export location.");
        Path parent=file.toAbsolutePath().getParent();if(parent!=null)Files.createDirectories(parent);
        Files.writeString(file,data,StandardCharsets.UTF_8);return file;
    }
    private static String q(String s){
        if(s==null)return "\"\"";
        String clean=s.replace("\r", " ").replace("\n"," ");
        int first=0;
        while(first<clean.length() && (Character.isWhitespace(clean.charAt(first)) || Character.isISOControl(clean.charAt(first)))) first++;
        if(first<clean.length() && "=+-@".indexOf(clean.charAt(first))>=0) clean="'"+clean;
        return "\""+clean.replace("\"","\"\"")+"\"";
    }
    private static String v(Double d){return d==null?"":d.toString();}
}
