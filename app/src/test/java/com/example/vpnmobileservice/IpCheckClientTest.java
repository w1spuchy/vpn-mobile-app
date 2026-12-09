package com.example.vpnmobileservice;

import com.example.vpnmobileservice.network.IpCheckClient;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Модульные тесты разбора JSON-ответа проверки внешнего IP.
 */
public class IpCheckClientTest {

    @Test
    public void parseIpJson_parsesIpInfoFullPayload() {
        String payload = "{\"ip\":\"185.199.108.153\",\"city\":\"Amsterdam\",\"country\":\"NL\",\"org\":\"AS54113 Fastly\"}";
        IpCheckClient.IpInfo info = IpCheckClient.parseIpJson(payload);

        assertEquals("185.199.108.153", info.getIp());
        assertEquals("Amsterdam, NL", info.getLocation());
        assertEquals("AS54113 Fastly", info.getOrg());
    }

    @Test
    public void parseIpJson_parsesIpifyFallbackPayload() {
        String payload = "{\"ip\":\"203.0.113.45\"}";
        IpCheckClient.IpInfo info = IpCheckClient.parseIpJson(payload);

        assertEquals("203.0.113.45", info.getIp());
        assertEquals("", info.getLocation());
        assertEquals("", info.getOrg());
    }
}
