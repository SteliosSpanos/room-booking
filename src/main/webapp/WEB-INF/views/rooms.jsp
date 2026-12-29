<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>Rooms</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>Rooms</h1>

<%-- A filter changes nothing, so it uses GET --%>
<form method="get" action="<c:url value='/rooms'/>">
    <label>Type
        <select name="type">
            <option value="">All types</option>
            <c:forEach var="t" items="${types}">
                <option value="${t}" ${t == selectedType ? 'selected' : ''}>${t}</option>
            </c:forEach>
        </select>
    </label>
    <span class="error"><c:out value="${errors.type}"/></span>
    <label>Minimum capacity
        <input type="number" name="minCapacity" min="0" value="<c:out value='${param.minCapacity}'/>">
    </label>
    <span class="error"><c:out value="${errors.minCapacity}"/></span>
    <button type="submit">Filter</button>
</form>

<table>
    <tr><th>Code</th><th>Name</th><th>Type</th><th>Capacity</th></tr>
    <c:forEach var="room" items="${rooms}">
        <tr>
            <td><c:out value="${room.code}"/></td>
            <td><c:out value="${room.name}"/></td>
            <td><c:out value="${room.type}"/></td>
            <td><c:out value="${room.capacity}"/></td>
        </tr>
    </c:forEach>
</table>
<c:if test="${empty rooms}">
    <p>No rooms found.</p>
</c:if>
</body>
</html>
