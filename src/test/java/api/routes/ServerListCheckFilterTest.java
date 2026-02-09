package api.routes;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

//this is also AI generated, but LGTM
class ServerListCheckFilterTest {

    @Test
    void normalizeAddressStripsPort(){
        assertEquals("1.2.3.4", ServerListCheckFilter.normalizeAddress("1.2.3.4:6567"));
    }

    @Test
    void normalizeAddressTrimsWhitespace(){
        assertEquals("1.2.3.4", ServerListCheckFilter.normalizeAddress("  1.2.3.4  "));
    }

    @Test
    void normalizeAddressRejectsBlank(){
        assertNull(ServerListCheckFilter.normalizeAddress("   "));
    }
}
