package api;

import com.alibaba.fastjson2.*;
import okhttp3.*;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

//THESE TESTS ARE ENTIRELY AI GENERATED BUT LOOK GOOD TO ME
//I AM NOT SURE IF THEY ARE CORRECT BUT THEY LOOK GOOD TO ME
//HECK EVEN THIS COMMENT IS AI GENERATED
public class ApiLoadTest {

    private static final String BASE_URL = "http://localhost:8080";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
        .callTimeout(Duration.ofSeconds(5))
        .build();

    @Test
    void badRequestCases() throws IOException {
        assertStatus(post("/api/report", ""), 400);
        assertStatus(post("/api/report", "{}"), 400);
        assertStatus(post("/api/report", "{\"port\":0,\"players\":[]}"), 400);
        assertStatus(post("/api/report", "{\"port\":70000,\"players\":[{\"ip\":\"127.0.0.1\",\"name\":\"ok\"}]}"), 400);
        assertStatus(post("/api/report", "{\"port\":6567,\"players\":[]}"), 400);
        assertStatus(post("/api/report", "{\"port\":6567,\"players\":[{\"ip\":\"\",\"name\":\"ok\"}]}"), 400);
        assertStatus(post("/api/report", "{\"port\":6567,\"players\":[{\"ip\":\"not-an-ip\",\"name\":\"ok\"}]}"), 400);
        assertStatus(post("/api/report", "{\"port\":6567,\"players\":[{\"ip\":\"127.0.0.1\",\"name\":\"\"}]}"), 400);
    }

    @Test
    void loadTest10K() throws InterruptedException {
        var levels = List.of(100, 1000, 5000, 10000);

        for(int rps : levels){
            runLoadLevel(rps, Duration.ofSeconds(5));
        }
    }

    private void runLoadLevel(int rps, Duration duration) throws InterruptedException {
        int totalRequests = Math.toIntExact((long) rps * duration.toSeconds());
        if(totalRequests <= 0) return;

        int workers = Math.min(256, Math.max(8, rps / 100));
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        Semaphore permits = new Semaphore(0);

        long periodNanos = Math.max(1, 1_000_000_000L / rps);
        scheduler.scheduleAtFixedRate(permits::release, 0, periodNanos, TimeUnit.NANOSECONDS);

        LongAdder success = new LongAdder();
        LongAdder throttled = new LongAdder();
        LongAdder failures = new LongAdder();
        LongAdder totalLatencyNanos = new LongAdder();

        List<Future<?>> futures = new ArrayList<>(totalRequests);
        for(int i = 0; i < totalRequests; i++){
            futures.add(pool.submit(() -> {
                try{
                    permits.acquire();
                    long start = System.nanoTime();
                    Response response = post("/api/report", validBody());
                    long end = System.nanoTime();
                    totalLatencyNanos.add(end - start);

                    int code = response.code();
                    response.close();
                    if(code == 202){
                        success.increment();
                    }else if(code == 429){
                        throttled.increment();
                    }else{
                        failures.increment();
                    }
                }catch(InterruptedException e){
                    Thread.currentThread().interrupt();
                    failures.increment();
                }catch(Exception e){
                    failures.increment();
                }
            }));
        }

        for(var future : futures){
            try{
                future.get(30, TimeUnit.SECONDS);
            }catch(ExecutionException | TimeoutException e){
                failures.increment();
            }
        }

        scheduler.shutdownNow();
        pool.shutdownNow();

        long attempted = success.sum() + throttled.sum() + failures.sum();
        if(attempted < totalRequests){
            fail("Load test did not complete all requests. Completed: " + attempted + " of " + totalRequests);
        }

        if(success.sum() + throttled.sum() == 0){
            fail("No successful or throttled responses. Is the server running at " + BASE_URL + "?");
        }

        long totalLatency = totalLatencyNanos.sum();
        double avgLatencyMs = totalLatency / 1_000_000.0 / attempted;
        System.out.println("Load level " + rps + " rps: attempted=" + attempted +
            " ok=" + success.sum() + " throttled=" + throttled.sum() +
            " failures=" + failures.sum() + " avgMs=" + String.format("%.2f", avgLatencyMs));
    }

    private static Response post(String path, String body) throws IOException {
        Request request = new Request.Builder()
            .url(BASE_URL + path)
            .post(RequestBody.create(body, JSON))
            .build();
        return CLIENT.newCall(request).execute();
    }

    private static void assertStatus(Response response, int expected) throws IOException {
        try(response){
            assertEquals(expected, response.code());
        }
    }

    private static String validBody(){
        JSONObject json = new JSONObject();
        json.put("port", 6567);
        var players = new JSONArray();
        var player = new JSONObject();
        player.put("ip", "127.0.0.1");
        player.put("name", "test");
        players.add(player);
        json.put("players", players);
        return json.toJSONString();
    }
}
