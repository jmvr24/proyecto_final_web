package com.proyectoUltimo.Proyecto.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CustomSuccessHandlerTest {

    private final CustomSuccessHandler handler = new CustomSuccessHandler();
    private final HttpSessionRequestCache requestCache = new HttpSessionRequestCache();

    @Test
    void redirectsToSameOriginSavedRequestAndRemovesItFromCache() throws Exception {
        MockHttpSession session = new MockHttpSession();

        MockHttpServletRequest originalRequest = new MockHttpServletRequest("GET", "/pago");
        originalRequest.setSession(session);
        requestCache.saveRequest(originalRequest, new MockHttpServletResponse());

        MockHttpServletRequest loginRequest = new MockHttpServletRequest("POST", "/login");
        loginRequest.setSession(session);
        MockHttpServletResponse loginResponse = new MockHttpServletResponse();

        Authentication auth = new UsernamePasswordAuthenticationToken(
                "cliente@test.com",
                "N/A",
                List.of(new SimpleGrantedAuthority("USER"))
        );

        handler.onAuthenticationSuccess(loginRequest, loginResponse, auth);

        assertEquals("/pago?continue", loginResponse.getRedirectedUrl());
        assertNull(requestCache.getRequest(loginRequest, loginResponse));
    }

    @Test
    void redirectsToAdminWhenAdminAuthorityIsNotFirst() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login");
        MockHttpServletResponse response = new MockHttpServletResponse();

        Authentication auth = new UsernamePasswordAuthenticationToken(
                "admin@test.com",
                "N/A",
                List.of(
                        new SimpleGrantedAuthority("USER"),
                        new SimpleGrantedAuthority("ADMIN")
                )
        );

        handler.onAuthenticationSuccess(request, response, auth);

        assertEquals("/admin", response.getRedirectedUrl());
    }

    @Test
    void redirectsToUserWhenOnlyUserAuthorityPresent() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login");
        MockHttpServletResponse response = new MockHttpServletResponse();

        Authentication auth = new UsernamePasswordAuthenticationToken(
                "cliente@test.com",
                "N/A",
                List.of(new SimpleGrantedAuthority("USER"))
        );

        handler.onAuthenticationSuccess(request, response, auth);

        assertEquals("/user", response.getRedirectedUrl());
    }

    @Test
    void prefixesNonEmptyContextPathOnRoleRedirects() throws Exception {
        MockHttpServletRequest adminRequest = new MockHttpServletRequest("POST", "/app/login");
        adminRequest.setContextPath("/app");
        MockHttpServletResponse adminResponse = new MockHttpServletResponse();

        Authentication adminAuth = new UsernamePasswordAuthenticationToken(
                "admin@test.com",
                "N/A",
                List.of(new SimpleGrantedAuthority("ADMIN"))
        );
        handler.onAuthenticationSuccess(adminRequest, adminResponse, adminAuth);
        assertEquals("/app/admin", adminResponse.getRedirectedUrl());

        MockHttpServletRequest userRequest = new MockHttpServletRequest("POST", "/app/login");
        userRequest.setContextPath("/app");
        MockHttpServletResponse userResponse = new MockHttpServletResponse();

        Authentication userAuth = new UsernamePasswordAuthenticationToken(
                "cliente@test.com",
                "N/A",
                List.of(new SimpleGrantedAuthority("USER"))
        );
        handler.onAuthenticationSuccess(userRequest, userResponse, userAuth);
        assertEquals("/app/user", userResponse.getRedirectedUrl());
    }

    @Test
    void ignoresCrossOriginAndExcludedSavedRequests() throws Exception {
        MockHttpSession externalSession = new MockHttpSession();
        MockHttpServletRequest externalOriginal = new MockHttpServletRequest("GET", "/pago");
        externalOriginal.setServerName("evil.example");
        externalOriginal.setSession(externalSession);
        requestCache.saveRequest(externalOriginal, new MockHttpServletResponse());

        MockHttpServletRequest loginRequest = new MockHttpServletRequest("POST", "/login");
        loginRequest.setServerName("localhost");
        loginRequest.setSession(externalSession);
        MockHttpServletResponse loginResponse = new MockHttpServletResponse();

        Authentication userAuth = new UsernamePasswordAuthenticationToken(
                "cliente@test.com",
                "N/A",
                List.of(new SimpleGrantedAuthority("USER"))
        );

        handler.onAuthenticationSuccess(loginRequest, loginResponse, userAuth);
        assertEquals("/user", loginResponse.getRedirectedUrl());

        MockHttpSession errorSession = new MockHttpSession();
        MockHttpServletRequest errorOriginal = new MockHttpServletRequest("GET", "/error");
        errorOriginal.setSession(errorSession);
        requestCache.saveRequest(errorOriginal, new MockHttpServletResponse());

        MockHttpServletRequest loginRequest2 = new MockHttpServletRequest("POST", "/login");
        loginRequest2.setSession(errorSession);
        MockHttpServletResponse loginResponse2 = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(loginRequest2, loginResponse2, userAuth);
        assertEquals("/user", loginResponse2.getRedirectedUrl());
    }
}
