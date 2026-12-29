<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>Find a free room</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>Find a free room</h1>

<form id="search-form" class="card" data-api="<c:url value='/api/rooms/available'/>">
    <label>Date <input type="date" name="date" required></label>

    <label>Start hour
        <select name="start" required>
            <c:forEach var="hour" begin="8" end="20">
                <option value="${hour}">${hour}:00</option>
            </c:forEach>
        </select>
    </label>

    <label>End hour
        <select name="end" required>
            <c:forEach var="hour" begin="9" end="21">
                <option value="${hour}">${hour}:00</option>
            </c:forEach>
        </select>
    </label>

    <label>People <input type="number" name="capacity" min="1"></label>

    <button type="submit">Search</button>
</form>

<%-- Filled by js/search.js --%>
<p id="message"></p>
<table id="results" hidden>
    <thead>
        <tr><th>Code</th><th>Name</th><th>Type</th><th>Capacity</th></tr>
    </thead>
    <tbody></tbody>
</table>
<script src="<c:url value='/js/search.js'/>"></script>
</body>
</html>
