package com.tracker.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * The site has no login, so any website open in the same browser could try to send forms to it.
 * Browsers say where a request comes from, and requests from other sites are rejected here.
 */
@Component
public class LocalRequestsFilter extends OncePerRequestFilter {
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String site = request.getHeader("Sec-Fetch-Site");
        boolean changesData = !request.getMethod().equals("GET") && !request.getMethod().equals("HEAD");
        boolean fromOtherSite = site != null && !site.equals("same-origin") && !site.equals("none");
        if (!LOCAL_HOSTS.contains(request.getServerName()) || (changesData && fromOtherSite)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(request, response);
    }
}
