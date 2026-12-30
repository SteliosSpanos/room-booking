<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>My bookings</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>My bookings</h1>

<h2>Upcoming</h2>
<table>
    <tr><th>Date</th><th>Hours</th><th>Room</th><th>People</th><th>Purpose</th><th>Status</th><th></th></tr>
    <c:forEach var="b" items="${upcoming}">
        <tr>
            <td><c:out value="${b.date}"/></td>
            <td>${b.startFormatted} - ${b.endFormatted}</td>
            <td><c:out value="${b.roomCode}"/></td>
            <td>${b.people}</td>
            <td><c:out value="${b.purpose}"/></td>
            <td><c:out value="${b.status}"/></td>
            <td>
                <c:if test="${b.status == 'ACTIVE'}">
                    <form method="post" action="<c:url value='/bookings'/>">
                        <input type="hidden" name="csrf" value="${sessionScope.csrfToken}">
                        <input type="hidden" name="id" value="${b.id}">
                        <button type="submit">Cancel</button>
                    </form>
                </c:if>
            </td>
        </tr>
    </c:forEach>
</table>
<c:if test="${empty upcoming}">
    <p>No upcoming bookings.</p>
</c:if>

<h2>Past</h2>
<table>
    <tr><th>Date</th><th>Hours</th><th>Room</th><th>People</th><th>Purpose</th><th>Status</th></tr>
    <c:forEach var="b" items="${past}">
        <tr>
            <td><c:out value="${b.date}"/></td>
            <td>${b.startFormatted} - ${b.endFormatted}</td>
            <td><c:out value="${b.roomCode}"/></td>
            <td>${b.people}</td>
            <td><c:out value="${b.purpose}"/></td>
            <td><c:out value="${b.status}"/></td>
        </tr>
    </c:forEach>
</table>
<c:if test="${empty past}">
    <p>No past bookings.</p>
</c:if>
</body>
</html>
