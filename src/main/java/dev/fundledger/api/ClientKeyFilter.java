package dev.fundledger.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class ClientKeyFilter extends OncePerRequestFilter {
    private final ClientRegistry registry;
    private final ObjectMapper mapper;

    public ClientKeyFilter(ClientRegistry registry, ObjectMapper mapper) {
        this.registry = registry;
        this.mapper = mapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getServletPath().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        response.setHeader("Cache-Control", "no-store");
        if ("POST".equals(request.getMethod()) && ClientController.PATH.equals(request.getServletPath())) {
            chain.doFilter(request, response);
            return;
        }
        var client = registry.authenticate(request.getHeader("X-API-Key"));
        if (client.isEmpty()) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.setHeader("WWW-Authenticate", "ApiKey realm=\"fund-ledger\"");
            mapper.writeValue(response.getOutputStream(), ProblemDetail.forStatusAndDetail(
                    HttpStatus.UNAUTHORIZED, "Supply a valid X-API-Key."));
            return;
        }
        request.setAttribute("client", client.get());
        request.setAttribute("clientId", client.get().id());
        chain.doFilter(request, response);
    }
}
