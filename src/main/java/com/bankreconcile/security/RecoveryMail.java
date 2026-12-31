package com.bankreconcile.security;

import java.net.URI;
import java.util.Set;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Component;

@Component
@EnableAsync
public class RecoveryMail {
    private final JavaMailSender sender;
    private final String origin;
    private final String from;

    public RecoveryMail(ObjectProvider<JavaMailSender> mail, @Value("${app.public-url}") URI url,
                        @Value("${app.mail-from}") String from, Environment environment) {
        sender = mail.getIfAvailable();
        if (url.getHost()==null || url.getUserInfo()!=null || url.getQuery()!=null || url.getFragment()!=null ||
                !("https".equals(url.getScheme()) || (!environment.acceptsProfiles(Profiles.of("prod")) && "http".equals(url.getScheme())
                        && Set.of("localhost","127.0.0.1").contains(url.getHost())))) {
            throw new IllegalArgumentException("APP_PUBLIC_URL must use HTTPS outside localhost");
        }
        this.origin = url.toString().replaceFirst("/+$","");
        this.from = from;
    }

    public boolean available() { return sender!=null; }

    @Async
    public void send(String address, String purpose, String token) {
        String title = purpose.equals("verify") ? "Verify your recovery email" : "Reset your password";
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(address);
        message.setFrom(from);
        message.setSubject("BankReconcile | " + title);
        message.setText(title + " within 15 minutes using this one-time link.\n\n" +
                origin + "/#" + purpose + "=" + token +
                "\n\nIf you did not request this, ignore this email.");
        try {
            sender.send(message);
        } catch (RuntimeException ex) {
            LoggerFactory.getLogger(RecoveryMail.class).warn("Recovery delivery failed ({})",
                    ex.getClass().getSimpleName());
        }
    }
}
