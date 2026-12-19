package gh.floodact.ghana.service;

import gh.floodact.ghana.domain.FieldReport;
import gh.floodact.ghana.domain.Incident;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RiskAssessmentServiceTest {
    private final RiskAssessmentService service = new RiskAssessmentService();

    @Test void excludesSyntheticDemoRecords(){
        Incident demo = new Incident(1,"Sample","Greater Accra","Accra","Korle",5.5,-0.2,"CRITICAL","OPEN","DEMO","synthetic",Instant.now().toString(),true);
        FieldReport report = new FieldReport(1,"Demo","","Greater Accra","Accra","Korle",5.5,-0.2,"WATERLOGGING","synthetic","HIGH",Instant.now().toString(),"DEMO",true);
        var assessment = service.assess("Greater Accra",List.of(demo),List.of(report));
        assertEquals(0,assessment.score());
        assertEquals("NO RECENT LOCAL RECORDS",assessment.level());
    }

    @Test void weightsRecentNonDemoEvidence(){
        String recent=Instant.now().minusSeconds(3600).toString();
        Incident critical=new Incident(2,"Verified report","Ashanti","Kumasi","Aboabo",6.7,-1.6,"CRITICAL","OPEN","FIELD","reviewed",recent,false);
        FieldReport high=new FieldReport(2,"Field officer","","Ashanti","Kumasi","Aboabo",6.7,-1.6,"RIVER_LEVEL","rising","HIGH",recent,"LOCAL",false);
        var assessment=service.assess("Ashanti",List.of(critical),List.of(high));
        assertEquals(47,assessment.score());
        assertEquals("WATCH / REVIEW",assessment.level());
        assertEquals(1,assessment.incidents());
        assertEquals(1,assessment.reports());
    }

    @Test void capsLargeEvidenceScoresAtOneHundred(){
        String recent=Instant.now().minusSeconds(600).toString();
        List<Incident> incidents=java.util.stream.IntStream.range(0,4).mapToObj(i ->
                new Incident(10+i,"Critical "+i,"Ashanti","Kumasi","Aboabo",6.7,-1.6,"CRITICAL","OPEN","FIELD","reviewed",recent,false)).toList();
        var assessment=service.assess("Ashanti",incidents,List.of());
        assertEquals(100,assessment.score());
        assertEquals("ELEVATED TRIAGE",assessment.level());
    }

    @Test void resolvedAndDuplicateIncidentsDoNotIncreaseCurrentTriage(){
        String recent=Instant.now().minusSeconds(600).toString();
        Incident resolved=new Incident(20,"Resolved","Ashanti","Kumasi","Aboabo",6.7,-1.6,"CRITICAL","RESOLVED","FIELD","closed",recent,false);
        Incident duplicate=new Incident(21,"Duplicate","Ashanti","Kumasi","Aboabo",6.7,-1.6,"CRITICAL","DUPLICATE","FIELD","duplicate",recent,false);
        var assessment=service.assess("Ashanti",List.of(resolved,duplicate),List.of());
        assertEquals(0,assessment.score());
        assertEquals(0,assessment.incidents());
        assertEquals("NO RECENT LOCAL RECORDS",assessment.level());
    }

    @Test void excludesRecordsOlderThan72Hours(){
        String old=Instant.now().minusSeconds(80*3600L).toString();
        Incident stale=new Incident(3,"Old","Central","Cape Coast","Abura",5.1,-1.2,"CRITICAL","OPEN","FIELD","old",old,false);
        var assessment=service.assess("Central",List.of(stale),List.of());
        assertEquals(0,assessment.score());
    }
    @Test void excludesRecordJustBeyondThe72HourBoundary(){
        String beyond=Instant.now().minusSeconds(72*3600L+2).toString();
        Incident stale=new Incident(4,"Boundary","Central","Cape Coast","Abura",5.1,-1.2,"CRITICAL","OPEN","FIELD","outside window",beyond,false);
        var assessment=service.assess("Central",List.of(stale),List.of());
        assertEquals(0,assessment.score());
        assertEquals(0,assessment.incidents());
    }

}
