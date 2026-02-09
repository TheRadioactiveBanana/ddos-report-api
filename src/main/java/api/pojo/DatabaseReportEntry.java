package api.pojo;

import org.bson.codecs.pojo.annotations.BsonCreator;

import java.time.Instant;

public class DatabaseReportEntry {

    public String sourceAddress;
    public Instant timestamp;
    public PlayerEntry report;

    @BsonCreator
    @SuppressWarnings("unused")
    public DatabaseReportEntry(){

    }

    public DatabaseReportEntry(String sourceAddress, PlayerEntry report){
        this.sourceAddress = sourceAddress;
        this.timestamp = Instant.now();
        this.report = report;
    }

    public DatabaseReportEntry(String sourceAddress, Instant timestamp, PlayerEntry report){
        this.sourceAddress = sourceAddress;
        this.timestamp = timestamp;
        this.report = report;
    }
}
