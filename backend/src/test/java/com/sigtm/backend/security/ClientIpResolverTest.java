package com.sigtm.backend.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientIpResolverTest {

    @Test
    void usaXRealIpCuandoLaConexionDirectaEsUnProxyPrivado() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("172.18.0.3");
        request.addHeader("X-Real-IP", "203.0.113.7");

        assertEquals("203.0.113.7", ClientIpResolver.resolver(request));
    }

    @Test
    void usaElUltimoValorDeXForwardedForSiNoHayXRealIp() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("X-Forwarded-For", "198.51.100.9, 203.0.113.8");

        assertEquals("203.0.113.8", ClientIpResolver.resolver(request));
    }

    @Test
    void ignoraLasCabecerasSiLaConexionDirectaEsPublica() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.4");
        request.addHeader("X-Real-IP", "203.0.113.7");
        request.addHeader("X-Forwarded-For", "203.0.113.7");

        assertEquals("198.51.100.4", ClientIpResolver.resolver(request));
    }

    @Test
    void usaLaDireccionRemotaComoUltimoRecurso() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");

        assertEquals("127.0.0.1", ClientIpResolver.resolver(request));
    }
}
