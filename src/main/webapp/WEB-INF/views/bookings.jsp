<%@ include file="top.jspf" %>
<main class="shell ${isAdmin ? 'admin-shell' : ''}">
<c:if test="${isAdmin}"><%@ include file="admin-nav.jspf" %></c:if><div class="admin-content">
<div class="section-header"><div><h1>${isAdmin ? 'All bookings' : 'My journeys'}</h1>
<c:if test="${!isAdmin}"><p class="intro">Welcome, <c:out value="${name}"/>. View your tickets and manage upcoming trips.</p></c:if></div>
<a class="button" href="${app}/">${isAdmin ? 'Assisted booking' : 'Find a train'}</a></div>
<c:choose><c:when test="${empty bookings}"><p class="panel">You have no bookings yet.</p></c:when><c:otherwise>
<div class="filter-bar" data-filter-controls hidden><label>Search bookings<input type="search" data-record-search placeholder="Search by PNR or train"></label>
<label>Status<select data-record-status><option value="">All bookings</option><option>CONFIRMED</option><option>CANCELLED</option><option>PENDING</option></select></label><p data-record-count aria-live="polite"></p></div>
<c:forEach items="${isAdmin ? ['all'] : ['upcoming','history']}" var="bucket">
<section class="journey-collection"><h2>${bucket == 'all' ? 'Booking records' : bucket == 'upcoming' ? 'Upcoming journeys' : 'Previous and cancelled bookings'}</h2>
<div class="cards"><c:set var="hasCards" value="${false}"/><c:forEach items="${bookings}" var="r">
<c:set var="isUpcoming" value="${r.upcoming == 1 && r.status != 'CANCELLED'}"/>
<c:if test="${bucket == 'all' || (bucket == 'upcoming' && isUpcoming) || (bucket == 'history' && !isUpcoming)}">
<c:set var="hasCards" value="${true}"/><article class="panel booking-card" data-record data-status="${r.status}">
<div class="section-header"><strong><c:out value="${r.origin}"/> → <c:out value="${r.destination}"/></strong><span class="status-pill ${r.status == 'CANCELLED' ? 'cancelled' : ''}"><c:out value="${r.status}"/></span></div>
<h3><c:out value="${r.train_name}"/></h3><p><c:out value="${r.journey_date}"/> · ₹<c:out value="${r.total_amount}"/></p>
<c:if test="${isAdmin}"><p><c:out value="${r.customer}"/></p></c:if>
<p class="eyebrow">PNR <c:out value="${r.booking_reference}"/></p><a href="${app}/ticket?pnr=${r.booking_reference}">${isUpcoming ? 'View or manage ticket' : 'View ticket'} →</a>
</article></c:if></c:forEach></div>
<c:if test="${!hasCards}"><p>No journeys in this section.</p></c:if></section>
</c:forEach></c:otherwise></c:choose>
</div></main>
<%@ include file="bottom.jspf" %>
