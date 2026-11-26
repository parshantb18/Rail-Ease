<%@ include file="top.jspf" %>
<main class="shell"><h1>RailEase e-ticket</h1>
<c:if test="${bookingConfirmed && ticket.status == 'CONFIRMED'}"><p class="success-callout" role="status">Booking confirmed. Your e-ticket is ready.</p></c:if>
<article class="panel ticket"><div class="ticket-banner"><strong>RailEase</strong><span class="status-pill ${ticket.status == 'CANCELLED' ? 'cancelled' : ''}"><c:out value="${ticket.status}"/></span><div><span>Booking reference</span><strong class="pnr"><c:out value="${ticket.booking_reference}"/></strong></div></div>
<h2><c:out value="${ticket.train_number}"/> · <c:out value="${ticket.train_name}"/></h2>
<p><c:out value="${ticket.origin}"/> → <c:out value="${ticket.destination}"/></p><p>Departure <time datetime="${ticket.departure_time}"><c:out value="${ticket.departure_label}"/></time> · Arrival <time datetime="${ticket.arrival_time}"><c:out value="${ticket.arrival_label}"/></time></p>
<p>Booked by <c:out value="${ticket.customer}"/></p>
<div class="scroll"><table><thead><tr><th>Passenger</th><th>Age</th><th>Gender</th><th>Coach</th><th>Seat</th><th>Berth</th></tr></thead><tbody><c:forEach items="${passengers}" var="r"><tr><td><c:out value="${r.passenger_name}"/></td><td><c:out value="${r.age}"/></td><td><c:out value="${r.gender}"/></td><td><c:out value="${r.coach_number}"/></td><td><c:out value="${r.seat_number}"/></td><td><c:out value="${fn:replace(r.berth_type, '_', ' ')}"/></td></tr></c:forEach></tbody></table></div>
<p>₹<c:out value="${ticket.total_amount}"/> · <c:out value="${ticket.payment_method}"/> · <c:out value="${ticket.payment_status}"/></p><p>Transaction <c:out value="${ticket.transaction_id}"/></p>
<div class="actions"><button type="button" data-print>Print / save as PDF</button>
<c:if test="${future && (ticket.status != 'CANCELLED' || isAdmin)}">
<form method="post" data-confirm="Apply this change to the booking?" action="${app}/${ticket.status == 'CANCELLED' ? 'restore' : 'cancel'}"><input type="hidden" name="csrf" value="${sessionScope.csrf}"><input type="hidden" name="pnr" value="${ticket.booking_reference}">
<button class="quiet">${ticket.status == 'CANCELLED' ? 'Restore booking' : 'Cancel booking'}</button></form>
</c:if></div></article>
<section class="audit"><h2>Booking status history</h2>
<div class="scroll"><table><thead><tr><th>When</th><th>Actor</th><th>Previous status</th><th>New status</th><th>Action</th></tr></thead><tbody><c:forEach items="${audit}" var="r"><tr><td><c:out value="${r.action_date}"/></td><td><c:out value="${r.name}"/></td><td><c:out value="${r.old_status}"/></td><td><c:out value="${r.new_status}"/></td><td><c:out value="${r.remarks}"/></td></tr></c:forEach></tbody></table></div>
</section>
</main>
<%@ include file="bottom.jspf" %>
