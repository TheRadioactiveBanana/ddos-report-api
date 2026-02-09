package api.routes;

import api.database.ReportQueueWriter;
import api.pojo.PlayerEntry;
import api.pojo.ReportEntry;
import com.alibaba.fastjson2.*;
import io.javalin.http.*;
import org.jetbrains.annotations.NotNull;
import org.slf4j.*;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.regex.Pattern;

public class ReportRoute implements Handler {

    private static final Logger log = LoggerFactory.getLogger(ReportRoute.class);
    private final ReportQueueWriter writer;
    private static final int MAX_LOG_BODY_BYTES = 2048;
    private static final Pattern IPV4_PATTERN = Pattern.compile(
        "^(25[0-5]|2[0-4]\\d|[01]?\\d?\\d)(\\.(25[0-5]|2[0-4]\\d|[01]?\\d?\\d)){3}$"
    );
    private static final Pattern IPV6_CHARS_PATTERN = Pattern.compile("^[0-9a-fA-F:]+$");

    public ReportRoute(ReportQueueWriter writer){
        this.writer = writer;
    }

    @Override
    public void handle(@NotNull Context ctx){
        var body = ctx.body();

        try{
            JSONObject json = JSONObject.parseObject(body);

            int port = json.getIntValue("port");
            var players = json.getList("players", PlayerEntry.class);

            if(port < 1 || port > 65535) throw new BadRequestResponse("Invalid server port");

            String sourceAddress = ctx.ip() + ":" + port;
            ReportEntry entry = new ReportEntry(sourceAddress, port, players);

            if(entry.players() == null || entry.players().isEmpty()){
                throw new BadRequestResponse("Report must contain at least one player!");
            }

            for(var player : entry.players()){
                var name = player.name();

                if(name == null || name.isBlank()) throw new BadRequestResponse("Player name empty");

                if(name.length() > 150) throw new BadRequestResponse("Player name too long");

                var ip = player.ip();
                if(!isValidIp(ip)) throw new BadRequestResponse("Invalid player IP");
            }

            if(!writer.enqueue(entry)) throw new TooManyRequestsResponse("Queue full");

            ctx.status(202);
            ctx.result("OK");
        }catch(JSONException | NullPointerException e){
            log.error("Failed to parse report entry from JSON: {}", e.getMessage());
            log.error("Body (truncated):\n{}", truncateBody(body));
            throw new BadRequestResponse("Invalid report entry format");
        }
    }

    private static boolean isValidIp(String ip){
        if(ip == null || ip.isBlank()) return false;
        if(IPV4_PATTERN.matcher(ip).matches()) return true;
        if(!IPV6_CHARS_PATTERN.matcher(ip).matches()) return false;
        try{
            InetAddress address = InetAddress.getByName(ip);
            return address instanceof Inet6Address;
        }catch(Exception e){
            return false;
        }
    }

    private static String truncateBody(String body){
        if(body == null) return "<null>";
        if(body.length() <= MAX_LOG_BODY_BYTES) return body;
        return body.substring(0, MAX_LOG_BODY_BYTES) + "...(truncated)";
    }
}
