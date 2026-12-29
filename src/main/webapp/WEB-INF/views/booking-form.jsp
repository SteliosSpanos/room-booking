<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>New booking</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>New booking</h1>

<%-- On a GET the param values are empty; after a failed POST they hold what was typed --%>
<form id="booking-form" class="card" method="post" action="<c:url value='/bookings/new'/>"
      data-api="<c:url value='/api/rooms'/>">
    <input type="hidden" name="csrf" value="${csrfToken}">
    <label>Room
        <select name="roomId" required>
            <option value="">Choose a room</option>
            <c:forEach var="room" items="${rooms}">
                <option value="${room.id}" ${room.id == selectedRoomId ? 'selected' : ''}>
                    <c:out value="${room.code}"/> · <c:out value="${room.name}"/> (${room.capacity} people)
                </option>
            </c:forEach>
        </select>
    </label>
    <span class="error"><c:out value="${errors.roomId}"/></span>

    <label>Date <input type="date" name="date" value="<c:out value='${param.date}'/>" required></label>
    <span class="error"><c:out value="${errors.date}"/></span>

    <%-- Filled by js/booking.js --%>
    <p id="booked"></p>
    <div id="strip" class="strip"></div>

    <label>Start hour
        <select name="start" required>
            <option value="">Choose</option>
            <c:forEach var="hour" begin="8" end="20">
                <option value="${hour}" ${hour == selectedStart ? 'selected' : ''}>${hour}:00</option>
            </c:forEach>
        </select>
    </label>
    <span class="error"><c:out value="${errors.start}"/></span>

    <label>End hour
        <select name="end" required>
            <option value="">Choose</option>
            <c:forEach var="hour" begin="9" end="21">
                <option value="${hour}" ${hour == selectedEnd ? 'selected' : ''}>${hour}:00</option>
            </c:forEach>
        </select>
    </label>
    <span class="error"><c:out value="${errors.end}"/></span>

    <label>People <input type="number" name="people" min="1" value="<c:out value='${param.people}'/>" required></label>
    <span class="error"><c:out value="${errors.people}"/></span>

    <label>Purpose <input name="purpose" maxlength="255" value="<c:out value='${param.purpose}'/>" required></label>
    <span class="error"><c:out value="${errors.purpose}"/></span>

    <button type="submit">Book</button>
</form>
<script src="<c:url value='/js/booking.js'/>"></script>
</body>
</html>
