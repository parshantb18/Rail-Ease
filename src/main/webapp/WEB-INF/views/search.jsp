<%@ include file="top.jspf" %>
<main class="shell planner">
<section class="journey-hero" aria-labelledby="journey-heading">
<div class="journey-hero-copy"><h1 id="journey-heading">${signedIn ? 'Find your train' : 'Your next journey starts here.'}</h1>
<p class="intro"><c:choose><c:when test="${signedIn}">Welcome, <c:out value="${name}"/>. Where are you heading?</c:when><c:otherwise>Find a train, pick your own seat, and keep your ticket ready to go.</c:otherwise></c:choose></p></div></section>
<form class="panel search-grid trip-search" method="get" action="${app}/" aria-label="Train search">
<c:forEach items="${['source','destination']}" var="field">
<label>${field == 'source' ? 'From' : 'To'}<select required name="${field}"><option value="">Select station</option>
<c:forEach items="${stations}" var="s"><option value="${s.station_id}" ${param[field] == s.station_id || (empty param[field] && ((field == 'source' && s.station_code == 'NDLS') || (field == 'destination' && s.station_code == 'ASR'))) ? 'selected' : ''}><c:out value="${s.station_code}"/> · <c:out value="${s.station_name}"/></option></c:forEach></select></label>
<c:if test="${field == 'source'}"><button hidden type="button" class="swap-button" data-swap aria-label="Swap departure and destination stations">⇄</button></c:if>
</c:forEach>
<label>Journey date<input type="date" name="date" required min="${today}" value="<c:out value="${empty param.date ? tomorrow : param.date}"/>"></label><button>Search trains <span aria-hidden="true">→</span></button>
</form>
<c:choose><c:when test="${searched}">
<div class="section-header"><h2>${alternateDates ? 'Next departures on this route' : 'Scheduled departures'}</h2>
<c:if test="${not empty results}"><div class="filter-bar" data-train-controls hidden><label>Sort by<select data-train-sort><option value="departure">Departure time</option><option value="fare">Lowest fare</option><option value="available">Most seats available</option></select></label><label class="inline-control"><input type="checkbox" data-train-available> Available seats only</label></div></c:if></div>
<c:if test="${alternateDates}"><p class="notice" role="status">No trains depart on the selected date. These departures are on later dates.</p></c:if>
<c:if test="${empty results}"><p class="panel">No trains match this route and date. Try changing the stations or selecting an earlier date.</p></c:if>
<p data-no-filter-results class="panel" hidden>No trains match this filter. Uncheck “Available seats only” to show all results.</p>
<c:set var="trainCards" value="${results}"/><%@ include file="train-cards.jspf" %>
</c:when><c:otherwise>
<c:if test="${not empty featured}">
<section aria-labelledby="routes-title"><h2 id="routes-title">Popular routes</h2><div class="route-links">
<c:forEach items="${popularRoutes}" var="r"><a href="${app}/?source=${r.source_station_id}&amp;destination=${r.destination_station_id}&amp;date=${r.journey_date}"><strong><c:out value="${r.city}"/></strong><span><c:out value="${r.origin}"/> → <c:out value="${r.destination}"/></span></a></c:forEach>
</div></section><section aria-labelledby="featured-title"><h2 id="featured-title">Featured departures</h2>
<c:set var="trainCards" value="${featured}"/><%@ include file="train-cards.jspf" %>
</section></c:if>
<section aria-labelledby="features-title"><h2 id="features-title">Plan your trip with RailEase</h2>
<div class="cards benefits">
<article class="panel"><h3>Choose your seats</h3><p>Check availability by coach and book up to six passengers together.</p></article>
<article class="panel"><h3>See the fare upfront</h3><p>Review the full total before choosing a simulated payment method.</p></article>
<article class="panel"><h3>Keep tickets in one place</h3><p>Find your PNR, print your ticket, or manage a booking from your dashboard.</p></article>
</div></section>
</c:otherwise></c:choose>
</main>
<%@ include file="bottom.jspf" %>
