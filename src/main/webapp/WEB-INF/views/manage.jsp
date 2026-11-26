<%@ include file="top.jspf" %>
<main class="shell admin-shell"><%@ include file="admin-nav.jspf" %><div class="admin-content"><h1>Manage <c:out value="${entity.key}"/></h1>
<p><a href="${app}/admin">Back to operations</a></p>
<c:if test="${entity.key != 'users'}"><details class="panel"><summary>Add record</summary><form class="manage-grid" method="post" action="${app}/admin/manage">
<input type="hidden" name="csrf" value="${sessionScope.csrf}"><input type="hidden" name="entity" value="${entity.key}"><input type="hidden" name="id" value="">
<c:forEach items="${entity.fields}" var="f"><label>${f.label}
<c:set var="v" value="${row[f.key]}"/>
<c:choose>
<c:when test="${f.type == 'choice'}"><select name="${f.key}" required><c:forEach items="${f.choices}" var="choice"><option value="${choice}" ${v == choice ? 'selected' : ''}><c:out value="${choice}"/></option></c:forEach></select></c:when>
<c:when test="${f.type == 'trains' || f.type == 'stations'}"><select name="${f.key}" required><option value="">Select ${f.label}</option>
<c:forEach items="${f.type == 'trains' ? trains : stations}" var="option"><option value="${option.id}" ${v == option.id ? 'selected' : ''}><c:out value="${option.label}"/></option></c:forEach></select></c:when>
<c:otherwise><input type="${f.type == 'decimal' ? 'number' : f.type}" name="${f.key}" value="<c:out value="${v}"/>" maxlength="100" ${f.required ? 'required' : ''} ${f.type == 'decimal' ? 'step=0.01 min=0' : ''}></c:otherwise>
</c:choose></label></c:forEach>
<div class="actions"><button>Add record</button></div></form></details></c:if>
<div class="filter-bar" data-filter-controls hidden><label>Search records<input type="search" data-record-search placeholder="Search by name, number or role"></label><p data-record-count aria-live="polite"></p></div>
<c:forEach items="${rows}" var="row"><details class="panel" data-record><summary>#${row.id} · <c:out value="${row[entity.fields[0].key]}"/> · <c:out value="${row[entity.fields[1].key]}"/> <c:if test="${entity.key == 'users'}">· <c:out value="${row.role}"/></c:if></summary>
<c:choose><c:when test="${entity.key == 'users' && row.role == 'ADMIN'}"><p>Administrator account</p></c:when><c:otherwise><form class="manage-grid" method="post" action="${app}/admin/manage">
<input type="hidden" name="csrf" value="${sessionScope.csrf}"><input type="hidden" name="entity" value="${entity.key}"><input type="hidden" name="id" value="${row.id}">
<c:forEach items="${entity.fields}" var="f"><label>${f.label}
<c:set var="v" value="${row[f.key]}"/>
<c:choose>
<c:when test="${f.type == 'choice'}"><select name="${f.key}" required><c:forEach items="${f.choices}" var="choice"><option value="${choice}" ${v == choice ? 'selected' : ''}><c:out value="${choice}"/></option></c:forEach></select></c:when>
<c:when test="${f.type == 'trains' || f.type == 'stations'}"><select name="${f.key}" required><option value="">Select ${f.label}</option>
<c:forEach items="${f.type == 'trains' ? trains : stations}" var="option"><option value="${option.id}" ${v == option.id ? 'selected' : ''}><c:out value="${option.label}"/></option></c:forEach></select></c:when>
<c:otherwise><input type="${f.type == 'decimal' ? 'number' : f.type}" name="${f.key}" value="<c:out value="${v}"/>" maxlength="100" ${f.required ? 'required' : ''} ${f.type == 'decimal' ? 'step=0.01 min=0' : ''}></c:otherwise>
</c:choose></label></c:forEach>
<div class="actions"><button>Save changes</button><c:if test="${entity.key != 'users'}"><button type="submit" name="action" value="delete" class="quiet" formnovalidate data-delete>Remove</button></c:if></div></form></c:otherwise></c:choose>
</details></c:forEach>
</div></main>
<%@ include file="bottom.jspf" %>
