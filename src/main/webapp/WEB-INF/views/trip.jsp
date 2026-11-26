<%@ include file="top.jspf" %>
<main class="shell">
<a class="back-link" href="${app}/?source=${trip.source_station_id}&amp;destination=${trip.destination_station_id}&amp;date=${trip.journey_date}">← Back to train search</a>
<h1><c:out value="${trip.train_name}"/></h1>
<p class="intro"><c:out value="${trip.train_number}"/> · <c:out value="${trip.origin}"/> → <c:out value="${trip.destination}"/> · <c:out value="${trip.status}"/></p>
<p>Departure <time datetime="${trip.departure_time}"><c:out value="${trip.departure_label}"/></time> · Arrival <time datetime="${trip.arrival_time}"><c:out value="${trip.arrival_label}"/></time> · ₹<c:out value="${trip.fare}"/> per passenger</p>
<details class="panel"><summary>Train route and stop times</summary>
<div class="scroll"><table><thead><tr><th>Stop</th><th>Station</th><th>Arrival</th><th>Departure</th></tr></thead><tbody><c:forEach items="${route}" var="r"><tr><td><c:out value="${r.stop_number}"/></td><td><c:out value="${r.station_name}"/></td><td><c:out value="${r.arrival_time}"/></td><td><c:out value="${r.departure_time}"/></td></tr></c:forEach></tbody></table></div>
</details>
<c:choose><c:when test="${open && trip.available > 0}">
<%@ include file="booking-progress.jspf" %>
<form class="booking-layout" id="reservation" data-fare="${trip.fare}" method="post" action="${app}/book">
<input type="hidden" name="csrf" value="${sessionScope.csrf}"><input type="hidden" name="schedule" value="${trip.schedule_id}"><input type="hidden" name="count" value="0">
<section class="panel seat-picker" data-stage="seats"><h2>Choose seats</h2>
<p>Choose one seat per passenger, up to six.</p>
<ul class="seat-legend" aria-label="Seat map legend">
  <li><span class="available-key"></span>Available</li>
  <li><span class="selected-key"></span>Selected</li>
  <li><span class="occupied-key"></span>Occupied</li>
</ul>
<div class="coach-filters" data-coach-filters role="group" aria-label="Show seats by coach" hidden></div>
<c:forEach items="${seats}" var="s"><c:if test="${s.coach_number != coach}">
<c:if test="${not empty coach}"></div></section></c:if><section class="coach-section"><h3>Coach <c:out value="${s.coach_number}"/></h3><div class="seats"><c:set var="coach" value="${s.coach_number}"/>
</c:if><button type="button" class="seat" data-seat="${s.seat_id}" data-coach="<c:out value="${s.coach_number}"/>" aria-pressed="false" ${s.available == 1 ? '' : 'disabled'}><strong><c:out value="${s.seat_number}"/></strong><small><c:out value="${fn:replace(s.berth_type, '_', ' ')}"/></small></button></c:forEach></div></section>
</section><section class="panel stack checkout-card" aria-labelledby="checkout-heading"><h2 id="checkout-heading" tabindex="-1">Booking summary</h2><p id="selection" class="selection-note" aria-live="polite">Select a seat to add a passenger.</p><ul id="chosen-seats" class="chosen-seats"></ul><div class="booking-total"><p id="fare-breakdown"></p><p class="fare">Total fare <strong id="total">₹0.00</strong></p></div><div class="stack" data-stage="passengers" hidden><h2 id="passenger-heading" tabindex="-1">Passenger details</h2>
<c:if test="${isAdmin}"><label>Passenger account<select name="customer" required><option value="">Select passenger account</option><c:forEach items="${customers}" var="r"><option value="${r.id}"><c:out value="${r.label}"/></option></c:forEach></select></label></c:if>
<div id="passengers"></div>
</div><div class="stack" data-stage="payment" hidden>
<fieldset class="payment-options"><legend>Choose a payment method</legend>
<label><input type="radio" name="payment" value="UPI" checked> UPI</label>
<label><input type="radio" name="payment" value="CARD"> Card</label>
<label><input type="radio" name="payment" value="NET_BANKING"> Net banking</label>
</fieldset><p class="notice">This payment is simulated. No money is charged and no payment details are required.</p>
</div>
<div class="actions checkout-actions"><button type="button" class="quiet" data-book-back hidden>Back</button><button type="button" data-book-next disabled>Continue to passenger details</button><button id="confirm" disabled hidden>Confirm simulated payment</button></div>
<noscript><p>Enable JavaScript to choose seats and complete your booking.</p></noscript>
</section></form>
<template id="passenger-template"><fieldset class="passenger"><legend></legend><input type="hidden" data-key="seat">
<button type="button" class="quiet remove-seat" data-remove-seat>Remove seat</button>
<label>Full name<input data-key="name" maxlength="100" required></label><div class="pair">
<label>Age<input type="number" data-key="age" min="0" max="125" required></label>
<label>Gender<select data-key="gender" required><option value="">Select</option><option value="MALE">Male</option><option value="FEMALE">Female</option><option value="OTHER">Other</option></select></label></div></fieldset></template>
</c:when><c:otherwise><p class="panel">This train has no seats open for booking.</p></c:otherwise></c:choose>
</main>
<%@ include file="bottom.jspf" %>
