package api.database;

import api.pojo.DatabaseReportEntry;
import api.pojo.ReportEntry;
import org.slf4j.*;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

//AI generated, but seems working (LGTM)
public class ReportQueueWriter {

    private static final Logger log = LoggerFactory.getLogger(ReportQueueWriter.class);

    public static final int defaultQueueCapacity = 100000;
    public static final int batchSize = 100;

    private final Database database;

    private final BlockingQueue<ReportEntry> queue;
    private final ExecutorService executor;

    public ReportQueueWriter(Database database, int capacity){
        this.database = database;
        this.queue = new LinkedBlockingQueue<>(capacity);

        int workerCount = Math.min(12, Runtime.getRuntime().availableProcessors());

        this.executor = Executors.newFixedThreadPool(
            workerCount,
            Thread.ofPlatform().name("report-queue-writer-", 0).factory()
        );

        for(int i = 0; i < workerCount; i++){
            executor.execute(this::runLoop);
        }
    }

    public boolean enqueue(ReportEntry report){
        if(report == null) throw new IllegalArgumentException("Report must not be null");

        return queue.offer(report);
    }

    private void runLoop(){
        List<DatabaseReportEntry> batch = new ArrayList<>(batchSize);

        while(!Thread.currentThread().isInterrupted()){
            try{
                ReportEntry first = queue.take();
                addToBatch(batch, first);

                List<ReportEntry> drained = new ArrayList<>(batchSize - 1);
                queue.drainTo(drained, batchSize - 1);

                for(var item : drained) addToBatch(batch, item);

                database.addReports(batch);
                batch.clear();
            }catch(InterruptedException e){
                Thread.currentThread().interrupt();
            }catch(Exception e){
                log.error("Failed to write report batch: {}", e.getMessage());
                batch.clear();
            }
        }
    }

    public void stop(){
        executor.shutdown();

        try{
            if(!executor.awaitTermination(5, TimeUnit.SECONDS)) executor.shutdownNow();
        }catch(InterruptedException e){
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }

        List<DatabaseReportEntry> batch = new ArrayList<>(batchSize);

        while(true){
            List<ReportEntry> drained = new ArrayList<>(batchSize);
            queue.drainTo(drained, batchSize);

            if(drained.isEmpty()) break;

            try{
                for(var item : drained) addToBatch(batch, item);

                database.addReports(batch);
            }catch(Exception e){
                log.error("Failed to flush report batch: {}", e.getMessage());
            }finally{
                batch.clear();
            }
        }
    }

    private void addToBatch(List<DatabaseReportEntry> batch, ReportEntry report){
        if(report == null) throw new IllegalArgumentException("Report must not be null");

        var players = report.players();

        if(players == null || players.isEmpty()) throw new IllegalArgumentException("Report must contain at least one player!");

        var timestamp = Instant.now();

        for(var player : players){
            batch.add(new DatabaseReportEntry(report.sourceAddress(), timestamp, player));
        }
    }
}
