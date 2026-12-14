package com.yanes.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.firebase.auth.FirebaseAuthException;
import com.yanes.service.UsuarioService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AcessoConfig {

    @Bean
    WebMvcConfigurer acesso(VerificadorToken tokens, UsuarioService usuarios,
            ObjectMapper json, @Value("${yanes.admin.uid:}") String adminInicial,
            @Value("${yanes.cors.origens:}") String origensWeb) {
        HandlerInterceptor acesso = new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
                    throws IOException {
                String caminho = String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
                boolean consulta = request.getMethod().equals("GET") || request.getMethod().equals("HEAD");
                boolean perfil = caminho.equals("/api/usuarios/me");
                boolean portal = caminho.startsWith("/api/portal-professor/");
                boolean admin = (!consulta || !perfil) && !portal;
                if (request.getMethod().equals("OPTIONS") || (consulta && (caminho.equals("/api/beacons/{identificadorBLE}")
                        || caminho.equals("/api/beacons/{identificadorBLE}/sala")))) {
                    return true;
                }

                String autorizacao = request.getHeader("Authorization");
                if (autorizacao == null || !autorizacao.startsWith("Bearer ") || autorizacao.length() <= 7) {
                    erro(response, 401, "Entre no painel para acessar esta operação.");
                    return false;
                }
                try {
                    var identidade = tokens.verificar(autorizacao.substring(7));
                    var usuario = usuarios.autorizar(identidade, adminInicial);
                    if (usuario.isEmpty()) {
                        erro(response, 403, "Esta conta não tem um perfil ativo no Sala certa! Solicite a liberação à coordenação.");
                        return false;
                    }
                    if ((admin && !UsuarioService.podeAdministrar(usuario.get()))
                            || (portal && !usuario.get().equals("PROFESSOR"))) {
                        erro(response, 403, portal ? "Este portal exige um perfil de professor vinculado."
                                : "Esta área exige acesso administrativo.");
                        return false;
                    }
                    request.setAttribute(Autor.ATRIBUTO, identidade.uid());
                } catch (FirebaseAuthException erro) {
                    String codigo = erro.getAuthErrorCode() == null ? "" : erro.getAuthErrorCode().name();
                    switch (codigo) {
                        case "INVALID_ID_TOKEN", "EXPIRED_ID_TOKEN", "REVOKED_ID_TOKEN", "USER_DISABLED", "USER_NOT_FOUND" ->
                            erro(response, 401, "Token Firebase inválido, expirado ou revogado.");
                        default -> erro(response, 503, "A autenticação está temporariamente indisponível.");
                    }
                    return false;
                } catch (IllegalArgumentException erro) {
                    erro(response, 401, "Token Firebase inválido.");
                    return false;
                } catch (ExecutionException erro) {
                    erro(response, 503, "A autenticação está temporariamente indisponível.");
                    return false;
                } catch (InterruptedException erro) {
                    Thread.currentThread().interrupt();
                    erro(response, 503, "A autenticação foi interrompida.");
                    return false;
                }
                return true;
            }

            private boolean privada(String caminho, String prefixo) {
                return caminho.equals(prefixo) || caminho.startsWith(prefixo + "/");
            }

            private void erro(HttpServletResponse response, int status, String detalhe) throws IOException {
                response.setStatus(status);
                if (status == 401) {
                    response.setHeader("WWW-Authenticate", "Bearer");
                }
                response.setContentType("application/problem+json");
                response.setCharacterEncoding("UTF-8");
                json.writeValue(response.getOutputStream(), Map.of("status", status, "detail", detalhe));
            }
        };
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(acesso).addPathPatterns("/api/**");
            }

            @Override
            public void addCorsMappings(CorsRegistry registry) {
                String[] origens = java.util.Arrays.stream(origensWeb.split(",")).map(String::strip)
                        .filter(origem -> !origem.isEmpty() && !origem.contains("*")).toArray(String[]::new);
                if (origens.length > 0) {
                    registry.addMapping("/api/**").allowedOrigins(origens)
                            .allowedMethods("GET", "HEAD", "POST", "PUT", "PATCH", "OPTIONS")
                            .allowedHeaders("Authorization", "Content-Type");
                    registry.addMapping("/auth/config").allowedOrigins(origens)
                            .allowedMethods("GET").allowedHeaders("Content-Type");
                }
            }
        };
    }
}


