import in.railease.security.RegistrationVerification;
import java.time.Instant;

class RegistrationVerificationTest {
    public static void main(String[] args) {
        var verification = new RegistrationVerification();
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        var pending = new RegistrationVerification.Pending("Demo Rider", "demo@example.test", "hash");
        String first = "012345";
        pending.issue(first, now);
        require(pending.check(first, now) == null, "Correct code rejected");
        require(!pending.canResend(now.plusSeconds(59)), "Resend available before cooldown");
        require(pending.canResend(now.plusSeconds(60)), "Resend unavailable after cooldown");
        require(pending.check(first, now.plusSeconds(600)) != null, "Expired code accepted");
        pending.issue("678901", now.plusSeconds(60));
        for (int i = 0; i < 5; i++) {
            require(pending.check(first, now.plusSeconds(61)) != null, "Superseded code accepted");
        }
        require(pending.check("678901", now.plusSeconds(61)) != null, "Code accepted after attempt limit");
        for (int i = 0; i < 5; i++) {
            require(verification.allowSend("127.0.0.1", "demo@example.test", now), "Send blocked too early");
        }
        require(!verification.allowSend("127.0.0.2", "demo@example.test", now), "Recipient limit bypassed");
        require(verification.allowSend("127.0.0.2", "demo@example.test", now.plusSeconds(600)), "Send limit did not reset");
        System.out.println("PASS: OTP expiry, resend cooldown, replacement, attempt limit and recipient limit.");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
