<%@ include file="top.jspf" %>
<main class="shell welcome">
  <div class="welcome-photo" aria-hidden="true"></div>
  <section class="welcome-content" aria-labelledby="welcome-title">
    <h1 id="welcome-title">${registration ? 'Create your account' : adminLogin ? 'Admin sign in' : 'Welcome to RailEase'}</h1>
    <p class="intro">
      ${registration ? 'Create a passenger account to choose seats and keep your tickets together.' : adminLogin ? 'Sign in to manage railway operations.' : 'Find your train, choose your seats, and keep your tickets ready for the journey.'}
    </p>
    <form method="post" action="${app}${formPath}" class="stack auth-form">
      <input type="hidden" name="csrf" value="${sessionScope.csrf}"><c:if test="${not empty onwardSchedule}"><input type="hidden" name="schedule" value="${onwardSchedule}"></c:if>
      <c:if test="${registration}"><label>Full name<input name="name" autocomplete="name" maxlength="100" required></label></c:if>
      <label>Email address<input type="email" name="email" autocomplete="username" maxlength="100" placeholder="you@example.com" required></label>
      <div class="password-field"><label>Password<input type="password" name="password" autocomplete="${registration ? 'new-password' : 'current-password'}" maxlength="128" minlength="${registration ? 12 : 1}" required ${registration ? 'aria-describedby=password-tip' : ''}></label><button type="button" class="quiet" data-password-toggle aria-label="Show password" aria-pressed="false" hidden><svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M2 12s3.6-6 10-6 10 6 10 6-3.6 6-10 6S2 12 2 12Z"/><circle cx="12" cy="12" r="2.5"/><path class="eye-slash" d="m4 4 16 16"/></svg></button></div>
      <c:if test="${registration}"><small id="password-tip">Use at least 12 characters. You’ll verify your email next.</small></c:if>
      <button>${registration ? 'Send verification code' : 'Sign in'} <span aria-hidden="true">→</span></button>
    </form>
    <c:choose>
      <c:when test="${registration}"><p class="auth-alternate">Already travelling with RailEase? <a href="${app}/login">Sign in</a></p></c:when>
      <c:when test="${!adminLogin}"><p class="auth-alternate">New to RailEase? <a href="${app}/register">Create an account</a></p></c:when>
      <c:otherwise><p class="auth-alternate"><a href="${app}/login">Back to passenger sign in</a></p></c:otherwise>
    </c:choose>
  </section>
</main>
<%@ include file="bottom.jspf" %>
