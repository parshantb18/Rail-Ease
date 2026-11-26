<%@ include file="top.jspf" %>
<main class="shell admin-shell"><%@ include file="admin-nav.jspf" %><div class="admin-content"><h1>Payments and revenue</h1>
<p class="panel"><strong>₹<c:out value="${stats.revenue}"/></strong> collected after refunds</p>
<div class="scroll"><table><thead><tr><th>PNR</th><th>Customer</th><th>Transaction</th><th>Method</th><th>Amount (₹)</th><th>Status</th><th>Recorded</th></tr></thead><tbody><c:forEach items="${payments}" var="r"><tr><td><c:out value="${r.booking_reference}"/></td><td><c:out value="${r.name}"/></td><td><c:out value="${r.transaction_id}"/></td><td><c:out value="${r.payment_method}"/></td><td><c:out value="${r.amount}"/></td><td><c:out value="${r.payment_status}"/></td><td><c:out value="${r.payment_date}"/></td></tr></c:forEach></tbody></table></div>
</div></main>
<%@ include file="bottom.jspf" %>
