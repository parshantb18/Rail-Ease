package in.railease.security;

import jakarta.mail.*;
import jakarta.mail.internet.*;
import java.io.IOException;
import java.util.Properties;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;

public final class VerificationDelivery {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public boolean demoMode() {
        return "demo".equals(System.getenv("RAILEASE_OTP_MODE"));
    }

    public void send(String email, String code) throws IOException {
        if (demoMode()) {
            appendDemoCode(Path.of(setting("RAILEASE_OTP_DEMO_FILE")), email, code);
            return;
        }
        if ("gmail".equals(System.getenv("RAILEASE_OTP_MODE"))) {
            sendGmail(email, code);
            return;
        }
        if (!"resend".equals(System.getenv("RAILEASE_OTP_MODE"))) {
            throw new IOException("Email verification delivery is not configured.");
        }
        String body = """
            {"from":%s,"to":[%s],"subject":"Your RailEase verification code",
            "text":"Your RailEase verification code is %s. It expires in 10 minutes. If you did not request it, ignore this message."}
            """.formatted(json(setting("RAILEASE_OTP_FROM")), json(email), code);
        var request = HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + setting("RAILEASE_OTP_API_KEY"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        try {
            int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status < 200 || status >= 300) throw new IOException("Email provider returned HTTP " + status);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Email delivery interrupted", e);
        }
    }

    private void sendGmail(String email, String code) throws IOException {
        String sender = setting("RAILEASE_OTP_FROM");
        String password = setting("RAILEASE_OTP_APP_PASSWORD").replaceAll("\\s+", "");
        var properties = new Properties();
        properties.setProperty("mail.smtp.host", "smtp.gmail.com");
        properties.setProperty("mail.smtp.port", "587");
        properties.setProperty("mail.smtp.auth", "true");
        properties.setProperty("mail.smtp.starttls.enable", "true");
        properties.setProperty("mail.smtp.starttls.required", "true");
        properties.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        properties.setProperty("mail.smtp.connectiontimeout", "5000");
        properties.setProperty("mail.smtp.timeout", "10000");
        properties.setProperty("mail.smtp.writetimeout", "10000");
        try {
            var recipient = new InternetAddress(email, true);
            recipient.validate();
            if (!email.equals(recipient.getAddress()) || recipient.isGroup()) {
                throw new AddressException("Expected a single recipient");
            }
            var message = new MimeMessage(Session.getInstance(properties));
            message.setFrom(new InternetAddress(sender, "RailEase", "UTF-8"));
            message.setRecipient(Message.RecipientType.TO, recipient);
            message.setSubject("Your RailEase verification code", "UTF-8");
            message.setText("Your RailEase verification code is " + code
                    + ". It expires in 10 minutes. If you did not request it, ignore this message.", "UTF-8");
            Transport.send(message, sender, password);
        } catch (MessagingException e) {
            // SMTP responses can contain email addresses. Keep them out of application logs.
            throw new IOException("Gmail SMTP failed: " + e.getClass().getSimpleName());
        }
    }

    private synchronized void appendDemoCode(Path file, String email, String code) throws IOException {
        Files.writeString(file, email + "\t" + code + System.lineSeparator(),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private String setting(String key) throws IOException {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IOException("Missing email setting: " + key);
        return value;
    }

    private String json(String value) {
        var escaped = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') escaped.append('\\').append(c);
            else if (c < 32) escaped.append(String.format("\\u%04x", (int) c));
            else escaped.append(c);
        }
        return escaped.append('"').toString();
    }
}
