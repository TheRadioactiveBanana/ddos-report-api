package api.routes;

import api.pojo.ServerEntry;
import com.alibaba.fastjson2.JSONArray;
import io.javalin.http.*;
import okhttp3.*;
import org.jetbrains.annotations.NotNull;
import org.slf4j.*;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

public class ServerListCheckFilter implements Handler {
    private static final int maxLogLength = 2048;
    private static final Logger log = LoggerFactory.getLogger(ServerListCheckFilter.class);
    private static final String defaultServerListUrl = """
        https://raw.githubusercontent.com/Anuken/MindustryServerList/refs/heads/main/servers_v8.json
        """.trim();


    private volatile Set<String> allowedAddresses = Set.of();
    private final Set<String> explicitAllowed;
    private final String serverListUrl;


    private final ScheduledExecutorService service = Executors.newSingleThreadScheduledExecutor(
        Thread.ofPlatform().name("server-list-refresh-", 0).factory()
    );

    private final OkHttpClient client = new OkHttpClient();

    public ServerListCheckFilter(Set<String> explicitAllowed, String serverListUrl){
        this.explicitAllowed = normalizeAddresses(explicitAllowed);
        this.serverListUrl = normalizeServerListUrl(serverListUrl);
        service.scheduleAtFixedRate(this::refreshServers, 0, 10, TimeUnit.MINUTES);
    }

    private void refreshServers(){
        Request request = new Request.Builder()
            .get()
            .url(serverListUrl)
            .build();

        try(var response = client.newCall(request).execute()){
            var body = response.body();
            var text = body.string();

            try{
                JSONArray array = JSONArray.parseArray(text);
                Set<String> nextAddresses = new HashSet<>(array.size());

                for(int i = 0; i < array.size(); i++){
                    var entry = array.getObject(i, ServerEntry.class);

                    log.info("Added entry for server {}, {} addresses", entry.name(), entry.address().size());
                    for(var address : entry.address()){
                        if(address == null || address.isBlank()) continue;
                        var normalized = normalizeAddress(address);
                        if(normalized != null) nextAddresses.add(normalized);
                    }
                }
                allowedAddresses = Collections.unmodifiableSet(nextAddresses);
            }catch(Exception e){
                log.error("Failed to parse server list JSON: {}", e.getMessage());
                log.error("Body (truncated):\n{}", truncateBody(text));
            }
        }catch(IOException e){
            log.error("Failed to refresh server list: {}", e.getMessage());
        }
    }

    @Override
    public void handle(@NotNull Context ctx){
        var srcAddress = ctx.ip();

        boolean allowed = allowedAddresses.contains(srcAddress)
            || explicitAllowed.contains(srcAddress)
            || srcAddress.startsWith("192.168.")
            || srcAddress.equals("127.0.0.1");

        if(!allowed) throw new ForbiddenResponse("Access denied");

        //ip authentic, allow
    }

    public void stop(){
        service.shutdown();
    }

    private static String truncateBody(String body){
        if(body == null) return "<null>";
        if(body.length() <= maxLogLength) return body;
        return body.substring(0, maxLogLength) + "...(truncated)";
    }

    static String normalizeAddress(String address){
        var trimmed = address.trim();
        if(trimmed.isEmpty()) return null;
        int colonIndex = trimmed.indexOf(':');
        if(colonIndex > 0){
            return trimmed.substring(0, colonIndex);
        }
        return trimmed;
    }

    private static Set<String> normalizeAddresses(Set<String> addresses){
        if(addresses == null || addresses.isEmpty()) return Set.of();
        Set<String> normalized = new HashSet<>(addresses.size());
        for(var address : addresses){
            if(address == null || address.isBlank()) continue;
            var next = normalizeAddress(address);
            if(next != null) normalized.add(next);
        }
        return Collections.unmodifiableSet(normalized);
    }

    private static String normalizeServerListUrl(String serverListUrl){
        if(serverListUrl == null) return defaultServerListUrl;
        var trimmed = serverListUrl.trim();
        if(trimmed.isEmpty()) return defaultServerListUrl;
        return trimmed;
    }
}
