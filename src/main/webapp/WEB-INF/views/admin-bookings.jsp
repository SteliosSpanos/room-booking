<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>All bookings</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>All bookings</h1>

<%-- A filter changes nothing, so it uses GET --%>
<form method="get" action="<c:url value='/admin/bookings'/>">
    <label>Date <input type="date" name="date" value="<c:out value='${param.date}'/>"></label>
    <span class="error"><c:out value="${errors.date}"/></span>
    <label>Room
        <select name="roomId">
            <option value="">All rooms</option>
            <c:forEach var="room" items="${rooms}">
                <option value="${room.id}" ${room.id == selectedRoomId ? 'selected' : ''}><c:out value="${room.code}"/></option>
            </c:forEach>
        </select>
    </label>
    <span class="error"><c:out value="${errors.roomId}"/></span>
    <button type="submit">Filter</button>
</form>

<table>
    <tr><th>Date</th><th>Hours</th><th>Room</th><th>User</th><th>People</th><th>Purpose</th><th>Status</th><th></th></tr>
    <c:forEach var="b" items="${bookings}">
        <tr>
            <td><c:out value="${b.date}"/></td>
            <td>${b.startFormatted} - ${b.endFormatted}</td>
            <td><c:out value="${b.roomCode}"/></td>
            <td><c:out value="${b.username}"/></td>
            <td>${b.people}</td>
            <td><c:out value="${b.purpose}"/></td>
            <td><c:out value="${b.status}"/></td>
            <td>
                <c:if test="${b.status == 'ACTIVE'}">
                    <form method="post" action="<c:url value='/admin/bookings'/>">
                        <input type="hidden" name="csrf" value="${sessionScope.csrfToken}">
                        <input type="hidden" name="id" value="${b.id}">
                        <button type="submit">Cancel</button>
                    </form>
                </c:if>
            </td>
        </tr>
    </c:forEach>
</table>
<c:if test="${empty bookings}">
    <p>No bookings found.</p>
</c:if>
</body>
</html>
