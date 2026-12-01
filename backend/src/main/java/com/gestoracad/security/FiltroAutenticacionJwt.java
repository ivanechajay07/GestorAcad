package com.gestoracad.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SecurityException;
import com.gestoracad.repository.RepositorioUsuario;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Filtro de autenticación JWT. Valida el token de cada petición, comprueba que
 * su claim {@code ver} coincida con la versión de tokens vigente de la cuenta y
 * establece el contexto de seguridad.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class FiltroAutenticacionJwt extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(FiltroAutenticacionJwt.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final ProveedorTokenJwt jwtTokenProvider;
    private final UserDetailsService userDetailsService;
    private final RepositorioUsuario userRepository;

    public FiltroAutenticacionJwt(ProveedorTokenJwt jwtTokenProvider,
                                  UserDetailsService userDetailsService,
                                  RepositorioUsuario userRepository) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.userDetailsService = userDetailsService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String jwt = getJwtFromRequest(request);

            if (StringUtils.hasText(jwt) && jwtTokenProvider.validateToken(jwt)
                    && ProveedorTokenJwt.TIPO_ACCESO.equals(jwtTokenProvider.extractTipoToken(jwt))) {
                String username = jwtTokenProvider.extractUsername(jwt);
                Integer tokenVersion = jwtTokenProvider.extractVersion(jwt);
                Optional<Integer> versionVigente = tokenVersion == null
                        ? Optional.empty()
                        : userRepository.findTokenVersionByUsername(username);

                if (tokenVersion != null && versionVigente.isPresent()
                        && tokenVersion.equals(versionVigente.get())) {
                    UserDetails userDetails = userDetailsService.loadUserByUsername(username);

                    if (userDetails != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                } else {
                    log.debug("Token JWT obsoleto para {}: versión {} no coincide con la vigente", username, tokenVersion);
                }
            }
        } catch (Exception ex) {
            log.error("No se pudo establecer la autenticación JWT para la solicitud: {}", ex.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    private String getJwtFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(BEARER_PREFIX.length());
        }
        return null;
    }
}
