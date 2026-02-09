package api;

import api.database.Database;
import api.database.ReportQueueWriter;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static api.database.ReportQueueWriter.*;

public class Main {

    private static WebAPI api;
    private static Database database;
    private static ReportQueueWriter writer;

    static void main(String[] args) {
        var configFile = new File(args.length > 0 ? args[0] : "config.yml");

        if(!configFile.exists()) throw new IllegalArgumentException("Config file does not exist: " + configFile.getAbsolutePath());

        ConfigurationNode config;

        try{
            var loader = YamlConfigurationLoader.builder()
                .path(configFile.toPath())
                .build();

            config = loader.load();
        }catch(Exception e){
            throw new RuntimeException("Failed to load config file: " + configFile.getAbsolutePath(), e);
        }

        var connectionString = config.node("mongo", "url").getString();
        var databaseName = config.node("mongo", "database").getString();
        var host = config.node("host").getString();
        var port = config.node("port").getInt();
        var serverListUrl = config.node("serverlist").getString();

        List<String> explicitAllowedList;

        try{
            explicitAllowedList = config.node("allowlist").getList(String.class);
        }catch(SerializationException e){
            throw new IllegalArgumentException("Failed to load allowlist from config", e);
        }

        //this is really pedantic and added by AI but its good, so I'll keep it
        if(connectionString == null || connectionString.isBlank()){
            throw new IllegalArgumentException("Missing config value: mongo.url");
        }

        if(databaseName == null || databaseName.isBlank()){
            throw new IllegalArgumentException("Missing config value: mongo.database");
        }

        if(host == null || host.isBlank()){
            throw new IllegalArgumentException("Missing config value: host");
        }

        if(port < 1 || port > 65535){
            throw new IllegalArgumentException("Invalid config value: port");
        }

        database = new Database(connectionString, databaseName);

        writer = new ReportQueueWriter(
            database,
            defaultQueueCapacity
        );

        Set<String> explicitAllowed = new HashSet<>();

        if(explicitAllowedList != null){
            for(var ip : explicitAllowedList){
                if(ip != null && !ip.isBlank()) explicitAllowed.add(ip.trim());
            }
        }

        api = new WebAPI(host, port, writer, explicitAllowed, serverListUrl);
        api.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            api.stop();
            writer.stop();
            database.stop();
        }, "shutdown-hook"));
    }
}
