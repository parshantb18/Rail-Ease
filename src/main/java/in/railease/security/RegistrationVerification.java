package in.railease.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class RegistrationVerification {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final Duration RESEND_DELAY = Duration.ofSeconds(60);
    private final Map<String, SendWindow> sends = new HashMap<>();

    private record SendWindow(Instant expiry, int count) { }

    public static final class Pending {
        private final String name;
        private final String email;
        private final String passwordHash;
        private String code;
        private Instant issued;
        private int attempts;

        public Pending(String name, String email, String passwordHash) {
            this.name = name;
            this.email = email;
            this.passwordHash = passwordHash;
        }

        public String name() { return name; }
        public String email() { return email; }
        public String passwordHash() { return passwordHash; }

        public boolean canResend(Instant now) {
            return issued == null || !now.isBefore(issued.plus(RESEND_DELAY));
        }

        public void issue(String code, Instant now) {
            this.code = code;
            this.issued = now;
            this.attempts = 5;
        }

        public String check(String supplied, Instant now) {
            if (issued == null || !now.isBefore(issued.plus(WINDOW))) {
                return "This code expired. Request a new code.";
            }
            if (attempts == 0) return "Too many incorrect attempts. Request a new code.";
            if (supplied == null || !supplied.matches("[0-9]{6}") || !MessageDigest.isEqual(
                    supplied.getBytes(StandardCharsets.US_ASCII), code.getBytes(StandardCharsets.US_ASCII))) {
                attempts--;
                return attempts == 0 ? "Too many incorrect attempts. Request a new code."
                        : "Enter the six-digit code from your verification message.";
            }
            return null;
        }
    }

    public String newCode() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    public synchronized boolean allowSend(String ip, String email, Instant now) {
        sends.values().removeIf(window -> !now.isBefore(window.expiry()));
        String ipKey = "ip:" + ip;
        String emailKey = "email:" + email;
        if (sends.size() >= 10_000 || count(ipKey) >= 15 || count(emailKey) >= 5) return false;
        recordSend(ipKey, now);
        recordSend(emailKey, now);
        return true;
    }

    private int count(String key) {
        var window = sends.get(key);
        return window == null ? 0 : window.count();
    }

    private void recordSend(String key, Instant now) {
        var window = sends.get(key);
        sends.put(key, window == null ? new SendWindow(now.plus(WINDOW), 1)
                : new SendWindow(window.expiry(), window.count() + 1));
    }
}
