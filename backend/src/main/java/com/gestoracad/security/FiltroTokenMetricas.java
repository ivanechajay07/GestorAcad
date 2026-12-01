package com.gestoracad.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Autentica el scraping de métricas mediante un token de servicio.
 * Solo aplica a los endpoints de Actuator de métricas y únicamente acepta el
 * token por la cabecera {@code X-Metrics-Token}; nunca por query param. Si la
 * propiedad está vacía el filtro no concede ningún acceso.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class FiltroTokenMetricas extends OncePerRequestFilter {

    /** Cabecera exclusiva para el token de servicio de métricas. */
    public static final String CABECERA_TOKEN = "X-Metrics-Token";

    private static final String RUTA_PROMETHEUS = "/actuator/prometheus";
    private static final String RUTA_METRICAS = "/actuator/metrics";

    @Value("${application.monitoring.metrics-token:}")
    private String metricsToken = "";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (esRutaMetricas(request.getRequestURI())
                && StringUtils.hasText(metricsToken)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String candidato = request.getHeader(CABECERA_TOKEN);
            if (StringUtils.hasText(candidato) && coincidenEnTiempoConstante(candidato, metricsToken)) {
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                "metrics-scraper",
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_UNIVERSIDAD")));
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean esRutaMetricas(String path) {
        return RUTA_PROMETHEUS.equals(path)
                || RUTA_METRICAS.equals(path)
                || path.startsWith(RUTA_METRICAS + "/");
    }

    private boolean coincidenEnTiempoConstante(String candidato, String esperado) {
        return MessageDigest.isEqual(
                candidato.getBytes(StandardCharsets.UTF_8),
                esperado.getBytes(StandardCharsets.UTF_8));
    }
}
