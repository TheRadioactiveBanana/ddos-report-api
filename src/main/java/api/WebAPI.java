package api;

import api.database.ReportQueueWriter;
import api.routes.*;
import io.javalin.Javalin;
import io.javalin.apibuilder.EndpointGroup;
import io.javalin.config.JavalinConfig;
import io.javalin.http.*;
import org.jetbrains.annotations.NotNull;
import org.slf4j.*;

import java.util.Set;
import java.util.function.Consumer;

import static io.javalin.apibuilder.ApiBuilder.*;

public class WebAPI implements Consumer<JavalinConfig>, RequestLogger, EndpointGroup {

    private static final Logger log = LoggerFactory.getLogger(WebAPI.class);
    public final String host;
    public final int port;

    private final Javalin javalin;
    private final ReportQueueWriter writer;
    private final Set<String> explicitAllowed;
    private final String serverListUrl;

    private ServerListCheckFilter filter;

    public WebAPI(String host, int port, ReportQueueWriter writer, Set<String> explicitAllowed, String serverListUrl){
        this.host = host;
        this.port = port;
        this.writer = writer;
        this.explicitAllowed = explicitAllowed;
        this.serverListUrl = serverListUrl;
        this.javalin = Javalin.create(this);
    }

    @Override
    public void accept(JavalinConfig config){
        config.jetty.defaultHost = host;
        config.jetty.defaultPort = port;
        config.useVirtualThreads = true;
        config.showJavalinBanner = false;

        config.requestLogger.http(this);
        config.router.apiBuilder(this);
    }

    @Override
    public void addEndpoints(){
        before(filter = new ServerListCheckFilter(explicitAllowed, serverListUrl));

        post("/api/report", new ReportRoute(writer));
    }

    @Override
    public void handle(@NotNull Context ctx, @NotNull Float executionTimeMs){
        log.debug("Request {} completed in {} ms", ctx.fullUrl(), executionTimeMs);
    }

    public void stop(){
        filter.stop();
        javalin.stop();
    }

    public void start(){
        javalin.start(host, port);
    }
}
