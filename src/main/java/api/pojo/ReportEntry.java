package api.pojo;

import java.util.List;

public record ReportEntry(String sourceAddress, int port, List<PlayerEntry> players) {
}
