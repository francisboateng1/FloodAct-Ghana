package gh.floodact.ghana.service;

import gh.floodact.ghana.domain.FieldReport;
import gh.floodact.ghana.domain.Incident;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/** Transparent local-record triage. Not a calibrated forecast, probability or official risk classification. */
public final class RiskAssessmentService {
    public record Assessment(String region,String level,int score,int incidents,int reports,
                             String evidence,String limitation) { }

    public Assessment assess(String region,List<Incident> incidents,List<FieldReport> reports){
        int score=0,incidentCount=0,reportCount=0,critical=0,high=0,moderate=0;
        for(Incident incident:incidents){
            if(incident.demo()||!active(incident.status())||!same(region,incident.region())||!recent(incident.occurredAt(),72))continue;
            incidentCount++;
            switch(incident.severity()){
                case "CRITICAL"->{score+=35;critical++;}
                case "HIGH"->{score+=25;high++;}
                case "MODERATE"->{score+=12;moderate++;}
                default->score+=3;
            }
        }
        int highConfidence=0,mediumConfidence=0;
        for(FieldReport report:reports){
            if(report.demo()||!same(region,report.region())||!recent(report.capturedAt(),72))continue;
            reportCount++;
            if("HIGH".equals(report.confidence())){score+=12;highConfidence++;}
            else if("MEDIUM".equals(report.confidence())){score+=6;mediumConfidence++;}
            else score+=2;
        }
        score=Math.min(100,score);
        String level=incidentCount+reportCount==0?"NO RECENT LOCAL RECORDS":score>=60?"ELEVATED TRIAGE":score>=25?"WATCH / REVIEW":"LOW RECORDED SIGNAL";
        String evidence=critical+" critical, "+high+" high and "+moderate+" moderate incidents; "+highConfidence+" high- and "+mediumConfidence+" medium-confidence field reports. Open or under-review incidents and field reports within the last 72 hours only.";
        String limitation="This score is a transparent prioritisation of local records only. It is not a hydrological model, rainfall forecast, calibrated probability, satellite flood extent, official warning level or evacuation instruction. Missing observations are not evidence of safety. DEMO records are excluded.";
        return new Assessment(region,level,score,incidentCount,reportCount,evidence,limitation);
    }

    private static boolean active(String status){return "OPEN".equals(status)||"UNDER_REVIEW".equals(status);}
    private static boolean same(String a,String b){return a!=null&&b!=null&&a.trim().toLowerCase(Locale.ROOT).equals(b.trim().toLowerCase(Locale.ROOT));}
    private static boolean recent(String time,int hours){
        if(time==null||time.isBlank())return false;
        try{Duration age=Duration.between(Instant.parse(time),Instant.now());return !age.isNegative()&&age.compareTo(Duration.ofHours(hours))<=0;}catch(Exception ignored){return false;}
    }
}
