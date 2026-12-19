package com.fishbowl.app.services;

import org.junit.Test;
import static org.junit.Assert.*;

public class Aria2RpcClientTest {
    @Test
    public void rejectsNonLocalRpcEndpoint() {
        try {
            new Aria2RpcClient("http://0.0.0.0:6800/jsonrpc", "01234567890123456789012345678901", 500);
            fail("Non-loopback RPC endpoint must be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("localhost"));
        }
    }

    @Test
    public void rejectsMissingSecret() {
        try {
            new Aria2RpcClient(null);
            fail("Missing RPC secret must be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("secret"));
        }
    }

    @Test
    public void acceptsLoopbackEndpointWithSecret() {
        Aria2RpcClient client = new Aria2RpcClient("http://127.0.0.1:6800/jsonrpc", "01234567890123456789012345678901", 500);
        assertNotNull(client);
    }
}
