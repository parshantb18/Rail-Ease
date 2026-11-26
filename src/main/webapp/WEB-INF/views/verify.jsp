<%@ include file="top.jspf" %>
<main class="shell welcome">
  <div class="welcome-photo" aria-hidden="true"></div>
  <section class="welcome-content" aria-labelledby="welcome-title">
    <h1 id="welcome-title">Verify your email</h1>
    <c:choose>
    <c:when test="${otpDemo}"><p class="intro">In demo mode, find the code for <strong><c:out value="${pendingEmail}"/></strong> in the local demo inbox.</p></c:when>
    <c:otherwise><p class="intro">Enter the six-digit code sent to <strong><c:out value="${pendingEmail}"/></strong>.</p></c:otherwise>
    </c:choose>
    <c:if test="${not empty verificationMessage}"><p class="notice" role="alert"><c:out value="${verificationMessage}"/></p></c:if>
    <form method="post" action="${app}/verify" class="stack auth-form">
      <input type="hidden" name="csrf" value="${sessionScope.csrf}">
      <label>Verification code
        <input class="otp-entry" name="code" type="text" inputmode="numeric" autocomplete="one-time-code" pattern="[0-9]{6}" minlength="6" maxlength="6" aria-describedby="otp-tip" required>
      </label>
      <small id="otp-tip">The code expires after 10 minutes.</small>
      <button>Verify and create account <span aria-hidden="true">→</span></button>
    </form>
    <div class="auth-alternate verify-actions">
      <form method="post" action="${app}/verify/resend">
        <input type="hidden" name="csrf" value="${sessionScope.csrf}">
        <button class="quiet">Resend code</button>
      </form>
      <a href="${app}/register">Use a different email</a>
    </div>
    <small>Resend becomes available 60 seconds after a code is issued.</small>
  </section>
</main>
<%@ include file="bottom.jspf" %>
