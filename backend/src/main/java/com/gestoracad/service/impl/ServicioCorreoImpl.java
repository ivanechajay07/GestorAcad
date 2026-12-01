package com.gestoracad.service.impl;

import com.gestoracad.service.ServicioCorreo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Envío de correos mediante el JavaMailSender autoconfigurado por Spring Boot.
 * La integración permanece desactivada salvo que se configure SMTP y
 * {@code application.notifications.email.enabled=true}.
 */
@Service
public class ServicioCorreoImpl implements ServicioCorreo {

    private static final Logger log = LoggerFactory.getLogger(ServicioCorreoImpl.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final boolean enabled;
    private final String from;
    private final String baseUrl;

    public ServicioCorreoImpl(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${application.notifications.email.enabled:false}") boolean enabled,
            @Value("${spring.mail.username:no-reply@gestoracad.local}") String from,
            @Value("${application.portal.base-url:http://localhost:3010}") String baseUrl) {
        this.mailSenderProvider = mailSenderProvider;
        this.enabled = enabled;
        this.from = from;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Override
    public boolean estaHabilitado() {
        return enabled && mailSenderProvider.getIfAvailable() != null;
    }

    @Override
    public boolean enviar(String destinatario, String asunto, String mensaje, String enlace) {
        if (!enabled || destinatario == null || destinatario.isBlank()) {
            return false;
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            log.debug("Correo no enviado: no hay JavaMailSender configurado");
            return false;
        }

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(from);
        mail.setTo(destinatario);
        mail.setSubject("[Gestor Académico] " + safe(asunto));
        String body = safe(mensaje);
        if (enlace != null && !enlace.isBlank()) {
            String destino = enlace.startsWith("http://") || enlace.startsWith("https://")
                    ? enlace
                    : baseUrl + enlace;
            body += "\n\nAbrir en el portal: " + destino;
        }
        body += "\n\nEste mensaje se generó automáticamente. No respondas a este correo.";
        mail.setText(body);
        try {
            sender.send(mail);
            return true;
        } catch (MailException ex) {
            log.warn("No se pudo enviar el correo a {}: {}", destinatario, ex.getMessage());
            return false;
        }
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
