package com.proyectoUltimo.Proyecto.service;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;

/**
 * Custom authentication success handler that restores safe same-origin saved
 * requests first and otherwise routes authenticated users by authority.
 */
@Service
public class CustomSuccessHandler implements AuthenticationSuccessHandler {

    private final RequestCache requestCache = new HttpSessionRequestCache();

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {

        SavedRequest savedRequest = requestCache.getRequest(request, response);
        if (savedRequest != null) {
            requestCache.removeRequest(request, response);
            String safeTarget = resolveSafeSameOriginRedirect(request, savedRequest.getRedirectUrl());
            if (safeTarget != null) {
                response.sendRedirect(safeTarget);
                return;
            }
        }

        boolean isAdmin = authentication != null
                && authentication.getAuthorities() != null
                && authentication.getAuthorities().stream()
                        .anyMatch(authority -> "ADMIN".equals(authority.getAuthority()));

        String contextPath = request.getContextPath() == null ? "" : request.getContextPath();
        response.sendRedirect(contextPath + (isAdmin ? "/admin" : "/user"));
    }

    private String resolveSafeSameOriginRedirect(HttpServletRequest request, String redirectUrl) {
        if (redirectUrl == null || redirectUrl.isBlank()) {
            return null;
        }
        String candidate = redirectUrl.trim();
        if (candidate.contains("\r") || candidate.contains("\n") || candidate.contains("\\")) {
            return null;
        }

        URI uri;
        try {
            uri = URI.create(candidate);
        } catch (IllegalArgumentException ex) {
            return null;
        }

        String contextPath = request.getContextPath() == null ? "" : request.getContextPath();
        String rawPath;

        if (!uri.isAbsolute()) {
            if (uri.getHost() != null || uri.getScheme() != null) {
                return null;
            }
            if (!candidate.startsWith("/") || candidate.startsWith("//")) {
                return null;
            }
            rawPath = uri.getRawPath();
        } else {
            String scheme = uri.getScheme();
            if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
                return null;
            }
            if (!scheme.equalsIgnoreCase(request.getScheme())) {
                return null;
            }
            if (uri.getHost() == null || !uri.getHost().equalsIgnoreCase(request.getServerName())) {
                return null;
            }
            int uriPort = effectivePort(scheme, uri.getPort());
            int requestPort = effectivePort(request.getScheme(), request.getServerPort());
            if (uriPort != requestPort) {
                return null;
            }
            rawPath = uri.getRawPath();
        }

        if (rawPath == null || !rawPath.startsWith("/") || rawPath.startsWith("//")) {
            return null;
        }

        String appRelativePath = rawPath;
        if (!contextPath.isEmpty()) {
            if (rawPath.equals(contextPath)) {
                appRelativePath = "/";
            } else if (rawPath.startsWith(contextPath + "/")) {
                appRelativePath = rawPath.substring(contextPath.length());
            } else {
                return null;
            }
        }

        if (isExcludedRedirectPath(appRelativePath)) {
            return null;
        }

        String rawQuery = uri.getRawQuery();
        return rawQuery == null ? rawPath : rawPath + "?" + rawQuery;
    }

    private boolean isExcludedRedirectPath(String path) {
        return "/login".equals(path)
                || path.startsWith("/login/")
                || "/error".equals(path)
                || path.startsWith("/error/");
    }

    private int effectivePort(String scheme, int port) {
        if (port > 0) {
            return port;
        }
        return "https".equalsIgnoreCase(scheme) ? 443 : 80;
    }
}
