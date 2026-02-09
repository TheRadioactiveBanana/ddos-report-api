package api.database;

import api.pojo.DatabaseReportEntry;
import com.mongodb.*;
import com.mongodb.client.*;
import com.mongodb.client.model.*;
import org.bson.codecs.pojo.PojoCodecProvider;

import java.util.*;

import static com.mongodb.MongoClientSettings.getDefaultCodecRegistry;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.bson.codecs.configuration.CodecRegistries.*;

public class Database {

    private final MongoClient client;
    private final MongoCollection<DatabaseReportEntry> collection;

    public Database(String connection, String databaseName){
        MongoClientSettings settings = MongoClientSettings.builder()
            .applyConnectionString(new ConnectionString(connection))
            .timeout(10, SECONDS)
            .build();

        this.client = MongoClients.create(settings);

        var codec = fromRegistries(
            getDefaultCodecRegistry(),
            fromProviders(
                PojoCodecProvider.builder().automatic(true).build()
            )
        );

        MongoDatabase database = client.getDatabase(databaseName).withCodecRegistry(codec);
        this.collection = database.getCollection("reports", DatabaseReportEntry.class);
    }

    @SuppressWarnings("BusyWait")
    public void addReports(List<DatabaseReportEntry> entryList){
        List<WriteModel<DatabaseReportEntry>> writes = new ArrayList<>(entryList.size());

        for(var entry : entryList) writes.add(new InsertOneModel<>(entry));

        int attempts = 0;
        while(true){
            try{
                collection.bulkWrite(writes, new BulkWriteOptions().ordered(false));
                return;
            }catch(MongoException e){
                attempts++;

                if(attempts >= 3) throw e;

                try{
                    Thread.sleep(100L * attempts); //dunno about that one
                }catch(InterruptedException interrupted){
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    public void stop(){
        client.close();
    }
}
