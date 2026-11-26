<%@ include file="top.jspf" %>
<main class="shell admin-shell"><%@ include file="admin-nav.jspf" %><div class="admin-content">
<h1>Operations dashboard</h1>
<div class="metrics">
<c:forEach items="${['users','passengers','trains','schedules','confirmed','cancelled','revenue']}" var="key"><article class="panel"><span>${key == 'users' ? 'Registered users' : key == 'passengers' ? 'Booked passengers' : key == 'revenue' ? 'Successful payment revenue' : key}</span><strong>${key == 'revenue' ? '₹' : ''}<c:out value="${stats[key]}"/></strong></article></c:forEach>
</div>
<div class="admin-charts">
<section class="panel chart"><h2>Booking outcomes</h2>
<label>Confirmed (<c:out value="${stats.confirmed}"/>)<meter min="0" max="${stats.bookings == 0 ? 1 : stats.bookings}" value="${stats.confirmed}"></meter></label>
<label>Cancelled (<c:out value="${stats.cancelled}"/>)<meter min="0" max="${stats.bookings == 0 ? 1 : stats.bookings}" value="${stats.cancelled}"></meter></label></section>
<section class="panel chart"><h2>Bookings in the last 7 days</h2>
<c:set var="peak" value="1"/><c:forEach items="${trends}" var="r"><c:if test="${r.total > peak}"><c:set var="peak" value="${r.total}"/></c:if></c:forEach>
<c:forEach items="${trends}" var="r"><label class="trend-row"><span><c:out value="${r.label}"/></span><meter min="0" max="${peak}" value="${r.total}"></meter><span><c:out value="${r.total}"/></span></label></c:forEach></section>
</div>
<section class="panel chart"><h2>Upcoming train occupancy</h2>
<c:if test="${empty occupancy}"><p>No upcoming schedules.</p></c:if>
<c:forEach items="${occupancy}" var="r"><label><span><c:out value="${r.train_name}"/> · <c:out value="${r.journey_date}"/> (<c:out value="${r.occupied}"/> / <c:out value="${r.capacity}"/>)</span><meter min="0" max="${r.capacity == 0 ? 1 : r.capacity}" value="${r.occupied}"></meter></label></c:forEach></section>
<section class="panel"><h2>Recent bookings</h2><c:if test="${empty recentBookings}"><p>No bookings yet.</p></c:if>
<ul class="recent-list"><c:forEach items="${recentBookings}" var="r"><li><span><strong><c:out value="${r.train_name}"/></strong> · <c:out value="${r.customer}"/> · <c:out value="${r.status}"/></span><a href="${app}/ticket?pnr=${r.booking_reference}"><c:out value="${r.booking_reference}"/></a></li></c:forEach></ul></section>
</div></main>
<%@ include file="bottom.jspf" %>
